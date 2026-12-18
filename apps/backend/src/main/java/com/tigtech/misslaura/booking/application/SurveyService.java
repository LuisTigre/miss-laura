package com.tigtech.misslaura.booking.application;

import com.tigtech.misslaura.booking.domain.StoredAnswer;
import com.tigtech.misslaura.booking.domain.SurveyDateMode;
import com.tigtech.misslaura.booking.domain.SurveyDefinitionRules;
import com.tigtech.misslaura.booking.domain.SurveyPosition;
import com.tigtech.misslaura.booking.domain.SurveyQuestionType;
import com.tigtech.misslaura.booking.domain.SurveyQuestionView;
import com.tigtech.misslaura.booking.domain.SurveyView;
import com.tigtech.misslaura.booking.infrastructure.AppointmentRepository;
import com.tigtech.misslaura.booking.infrastructure.ClientRepository;
import com.tigtech.misslaura.booking.infrastructure.SurveyEntity;
import com.tigtech.misslaura.booking.infrastructure.SurveyQuestionEntity;
import com.tigtech.misslaura.booking.infrastructure.SurveyQuestionRepository;
import com.tigtech.misslaura.booking.infrastructure.SurveyRepository;
import com.tigtech.misslaura.catalog.application.BookingLinkService;
import com.tigtech.misslaura.catalog.application.ClientGroupService;
import com.tigtech.misslaura.scheduling.application.BusinessSettingsService;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The surveys the owner builds. Editing a survey never touches answers already given (they carry their own copy of the
 * label), and a question that has answers is only deactivated when it is removed.
 */
@Service
public class SurveyService {

    private final SurveyRepository surveys;
    private final SurveyQuestionRepository questions;
    private final AppointmentRepository appointments;
    private final ClientRepository clients;
    private final ClientGroupService groups;
    private final BookingLinkService links;
    private final BusinessSettingsService settings;

    public SurveyService(SurveyRepository surveys, SurveyQuestionRepository questions, AppointmentRepository appointments,
                         ClientRepository clients, ClientGroupService groups, BookingLinkService links, BusinessSettingsService settings) {
        this.surveys = surveys;
        this.questions = questions;
        this.appointments = appointments;
        this.clients = clients;
        this.groups = groups;
        this.links = links;
        this.settings = settings;
    }

    /** Where a survey is in use, for the list screen and to refuse deleting one that is. */
    public record Usage(List<String> groups, List<String> links, int clients, boolean business) {

        public boolean any() {
            return business || clients > 0 || !groups.isEmpty() || !links.isEmpty();
        }
    }

    @Transactional(readOnly = true)
    public List<SurveyView> list() {
        List<SurveyEntity> all = surveys.findAllByOrderByNameAsc();
        Map<UUID, List<SurveyQuestionView>> byId = questions
                .findBySurveyIdInOrderBySortOrderAscIdAsc(all.stream().map(SurveyEntity::getId).toList()).stream()
                .collect(Collectors.groupingBy(SurveyQuestionEntity::getSurveyId, LinkedHashMap::new,
                        Collectors.mapping(SurveyQuestionEntity::toView, Collectors.toList())));
        return all.stream().map(s -> view(s, byId.getOrDefault(s.getId(), List.of()))).toList();
    }

    @Transactional(readOnly = true)
    public Optional<SurveyView> find(UUID id) {
        if (id == null) {
            return Optional.empty();
        }
        return surveys.findById(id).map(s -> view(s, questions.findBySurveyIdOrderBySortOrderAscIdAsc(id).stream()
                .map(SurveyQuestionEntity::toView).toList()));
    }

    @Transactional(readOnly = true)
    public SurveyView get(UUID id) {
        return find(id).orElseThrow(() -> ApplicationException.notFound("Survey not found."));
    }

    /** The survey the client sees: only if it is active, with its active questions. Null when nothing applies. */
    @Transactional(readOnly = true)
    public SurveyView forClient(UUID id) {
        return find(id).filter(SurveyView::active).map(s -> new SurveyView(s.id(), s.name(), s.intro(), s.position(), s.active(),
                s.createdAt(), s.activeQuestions())).orElse(null);
    }

    @Transactional
    public SurveyView create(SurveyCommand command) {
        SurveyEntity entity = new SurveyEntity();
        applyHeader(entity, command);
        SurveyEntity saved = surveys.save(entity);
        saveQuestions(saved.getId(), command, List.of());
        return get(saved.getId());
    }

    @Transactional
    public SurveyView update(UUID id, SurveyCommand command) {
        SurveyEntity entity = surveys.findById(id).orElseThrow(() -> ApplicationException.notFound("Survey not found."));
        applyHeader(entity, command);
        surveys.save(entity);
        saveQuestions(id, command, questions.findBySurveyIdOrderBySortOrderAscIdAsc(id));
        return get(id);
    }

    @Transactional
    public SurveyView duplicate(UUID id) {
        SurveyView source = get(id);
        SurveyEntity copy = new SurveyEntity();
        copy.setName(source.name() + " (copy)");
        copy.setIntro(source.intro());
        copy.setPosition(source.position());
        copy.setActive(source.active());
        SurveyEntity saved = surveys.save(copy);
        Map<UUID, UUID> ids = new HashMap<>();
        source.activeQuestions().forEach(q -> ids.put(q.id(), UUID.randomUUID()));
        int order = 0;
        for (SurveyQuestionView q : source.activeQuestions()) {
            SurveyQuestionEntity e = new SurveyQuestionEntity();
            e.setId(ids.get(q.id()));
            e.setSurveyId(saved.getId());
            copyFields(e, q.label(), q.helpText(), q, q.required(), true, ids.get(q.showIfQuestionId()), q.showIfAnswer());
            e.setSortOrder(order++);
            questions.save(e);
        }
        return get(saved.getId());
    }

    @Transactional
    public void delete(UUID id) {
        SurveyEntity entity = surveys.findById(id).orElseThrow(() -> ApplicationException.notFound("Survey not found."));
        Usage usage = usageOf(id);
        if (usage.any()) {
            throw ApplicationException.conflict("This survey is still used by a group, link, client or the business settings. Switch them to another survey first.");
        }
        questions.deleteBySurvey(id);
        surveys.delete(entity);
    }

    @Transactional(readOnly = true)
    public Usage usageOf(UUID id) {
        List<String> groupNames = groups.list().stream().filter(g -> id.equals(g.rules().surveyId())).map(g -> g.name()).toList();
        List<String> linkNames = links.list(null, true).stream().filter(l -> id.equals(l.rules().surveyId())).map(l -> l.name()).toList();
        int clientCount = (int) clients.findAll().stream().filter(c -> id.equals(c.getSurveyId())).count();
        boolean business = id.equals(settings.get().surveyId());
        return new Usage(groupNames, linkNames, clientCount, business);
    }

    // ---- internals -----------------------------------------------------------------------------------------

    private void applyHeader(SurveyEntity entity, SurveyCommand command) {
        String name = command.name() == null ? "" : command.name().trim();
        if (name.isEmpty()) {
            throw ApplicationException.badRequest("Survey name is required.");
        }
        entity.setName(name);
        entity.setIntro(blankToNull(command.intro()));
        entity.setPosition(command.position() == null ? SurveyPosition.AFTER_TIME : command.position());
        entity.setActive(command.active());
    }

    private void saveQuestions(UUID surveyId, SurveyCommand command, List<SurveyQuestionEntity> existing) {
        List<SurveyCommand.QuestionCommand> sent = command.questions() == null ? List.of() : command.questions();
        Map<UUID, SurveyQuestionEntity> byId = existing.stream().collect(Collectors.toMap(SurveyQuestionEntity::getId, q -> q));
        Map<UUID, UUID> idMap = new HashMap<>();
        for (SurveyCommand.QuestionCommand q : sent) {
            UUID real = q.id() != null && byId.containsKey(q.id()) ? q.id() : UUID.randomUUID();
            if (q.id() != null && idMap.put(q.id(), real) != null) {
                throw ApplicationException.badRequest("A question appears twice.");
            }
        }
        List<SurveyQuestionView> views = new ArrayList<>();
        int order = 0;
        for (SurveyCommand.QuestionCommand q : sent) {
            UUID id = q.id() != null ? idMap.get(q.id()) : UUID.randomUUID();
            UUID showIf = q.showIfQuestionId() == null ? null : idMap.get(q.showIfQuestionId());
            if (q.showIfQuestionId() != null && showIf == null) {
                throw ApplicationException.badRequest("A condition points at a question that is not in this survey.");
            }
            // A range belongs to a Number question and a date mode to a Date question; switching type drops them.
            boolean number = q.type() == SurveyQuestionType.NUMBER;
            boolean date = q.type() == SurveyQuestionType.DATE;
            views.add(new SurveyQuestionView(id, trim(q.label()), blankToNull(q.helpText()), q.type(), cleanOptions(q.options()),
                    q.required(), order++, q.active(), showIf, blankToNull(q.showIfAnswer()),
                    number ? q.numberMin() : null, number ? q.numberMax() : null,
                    date ? (q.dateMode() == null ? SurveyDateMode.DATE : q.dateMode()) : null));
        }
        SurveyDefinitionRules.validate(command.name(), views);

        Set<UUID> keptIds = views.stream().map(SurveyQuestionView::id).collect(Collectors.toSet());
        Set<UUID> answered = answeredQuestionIds();
        for (SurveyQuestionEntity old : existing) {
            if (keptIds.contains(old.getId())) {
                continue;
            }
            if (answered.contains(old.getId())) {
                old.setActive(false);
                old.setRequired(false);
                old.setShowIfQuestionId(null);
                old.setSortOrder(order++);
                questions.save(old);
            } else {
                questions.delete(old);
            }
        }
        questions.flush();
        Set<UUID> conditionLater = new HashSet<>();
        for (SurveyQuestionView v : views) {
            SurveyQuestionEntity e = byId.getOrDefault(v.id(), new SurveyQuestionEntity());
            e.setId(v.id());
            e.setSurveyId(surveyId);
            e.setLabel(v.label());
            e.setHelpText(v.helpText());
            e.setType(v.type());
            e.setOptions(new ArrayList<>(v.options()));
            e.setRequired(v.required());
            e.setActive(v.active());
            e.setSortOrder(v.sortOrder());
            e.setShowIfAnswer(v.showIfAnswer());
            e.setNumberMin(v.numberMin());
            e.setNumberMax(v.numberMax());
            e.setDateMode(v.dateMode());
            e.setShowIfQuestionId(null);
            questions.save(e);
            if (v.showIfQuestionId() != null) {
                conditionLater.add(v.id());
            }
        }
        questions.flush();
        for (SurveyQuestionView v : views) {
            if (conditionLater.contains(v.id())) {
                SurveyQuestionEntity e = questions.findById(v.id()).orElseThrow();
                e.setShowIfQuestionId(v.showIfQuestionId());
                questions.save(e);
            }
        }
    }

    /** Question ids that appear in the answers of any appointment. */
    private Set<UUID> answeredQuestionIds() {
        Set<UUID> ids = new HashSet<>();
        for (Map<String, StoredAnswer> answers : appointments.findAllAnswers()) {
            for (String key : answers.keySet()) {
                try {
                    ids.add(UUID.fromString(key));
                } catch (IllegalArgumentException ignored) {
                    // not a question id
                }
            }
        }
        return ids;
    }

    private static void copyFields(SurveyQuestionEntity e, String label, String help, SurveyQuestionView q, boolean required,
                                   boolean active, UUID showIf, String showIfAnswer) {
        e.setLabel(label);
        e.setHelpText(help);
        e.setType(q.type());
        e.setOptions(new ArrayList<>(q.options()));
        e.setRequired(required);
        e.setActive(active);
        e.setShowIfQuestionId(showIf);
        e.setShowIfAnswer(showIfAnswer);
        e.setNumberMin(q.numberMin());
        e.setNumberMax(q.numberMax());
        e.setDateMode(q.dateMode());
    }

    private static SurveyView view(SurveyEntity s, List<SurveyQuestionView> questions) {
        return new SurveyView(s.getId(), s.getName(), s.getIntro(), s.getPosition(), s.isActive(), s.getCreatedAt(), questions);
    }

    private static List<String> cleanOptions(List<String> options) {
        return options == null ? List.of() : options.stream().map(o -> o == null ? "" : o.trim()).toList();
    }

    private static String trim(String s) {
        return s == null ? null : s.trim();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
