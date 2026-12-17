package com.tigtech.misslaura.booking.application;

import com.tigtech.misslaura.booking.domain.AppointmentView;
import com.tigtech.misslaura.booking.domain.ClientView;
import com.tigtech.misslaura.booking.domain.ConsentSource;
import com.tigtech.misslaura.booking.domain.ContactDetails;
import com.tigtech.misslaura.booking.infrastructure.AppointmentEntity;
import com.tigtech.misslaura.booking.infrastructure.AppointmentRepository;
import com.tigtech.misslaura.booking.infrastructure.ClientEntity;
import com.tigtech.misslaura.booking.infrastructure.ClientRepository;
import com.tigtech.misslaura.catalog.application.BookingLinkService;
import com.tigtech.misslaura.catalog.application.ClientGroupService;
import com.tigtech.misslaura.catalog.application.RuleValidation;
import com.tigtech.misslaura.catalog.application.RulesResolver;
import com.tigtech.misslaura.catalog.domain.ClientGroupView;
import com.tigtech.misslaura.catalog.domain.EffectiveBookingRules;
import com.tigtech.misslaura.catalog.domain.RuleSet;
import com.tigtech.misslaura.catalog.domain.SurveyDirectory;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class ClientService {

    private static final int MAX_RESULTS = 200;

    private final ClientRepository clients;
    private final AppointmentRepository appointments;

    private final ClientGroupService groups;
    private final BookingLinkService links;
    private final RulesResolver rules;
    private final SurveyDirectory surveys;
    private final Clock clock;

    public ClientService(ClientRepository clients, AppointmentRepository appointments, ClientGroupService groups,
                         BookingLinkService links, RulesResolver rules, SurveyDirectory surveys, Clock clock) {
        this.clock = clock;
        this.surveys = surveys;
        this.rules = rules;
        this.clients = clients;
        this.appointments = appointments;
        this.groups = groups;
        this.links = links;
    }

    public record ClientDetail(ClientView client, List<AppointmentView> appointments) {
    }

    public record ClientUpdate(String fullName, String phone, String email, String instagram, String notes) {
    }

    /**
     * A new booking belongs to the client who already has this phone number or email; otherwise a client is created.
     * Details the existing client was missing are filled in, but nothing already stored is overwritten.
     */
    @Transactional
    ClientEntity findOrCreate(String fullName, String phone, String email, String instagram) {
        return findOrCreate(fullName, phone, email, instagram, null);
    }

    /** As above; a client with no group yet joins {@code groupId} (the group she booked through). */
    @Transactional
    ClientEntity findOrCreate(String fullName, String phone, String email, String instagram, UUID groupId) {
        Optional<ClientEntity> existing = match(phone, email);
        ClientEntity client = existing.orElseGet(ClientEntity::new);
        if (client.getId() == null) {
            client.setFullName(fullName);
        }
        if (client.getPhone() == null) {
            client.setPhone(phone);
        }
        if (client.getEmail() == null) {
            client.setEmail(email);
        }
        if (client.getInstagram() == null) {
            client.setInstagram(instagram);
        }
        if (client.getGroupId() == null) {
            client.setGroupId(groupId);
        }
        return clients.save(client);
    }

    /** A client reached through her personal link: details she was missing are filled in, nothing stored is overwritten. */
    @Transactional
    ClientEntity complete(ClientEntity client, String phone, String email, UUID groupId) {
        if (client.getPhone() == null) {
            client.setPhone(phone);
        }
        if (client.getEmail() == null) {
            client.setEmail(email);
        }
        if (client.getGroupId() == null) {
            client.setGroupId(groupId);
        }
        return clients.save(client);
    }

    /** The existing client with this phone number or, failing that, this email. */
    Optional<ClientEntity> match(String phone, String email) {
        Optional<ClientEntity> existing = Optional.empty();
        if (phone != null) {
            existing = clients.findFirstByPhoneOrderByCreatedAtAsc(phone);
        }
        if (existing.isEmpty() && email != null) {
            existing = clients.findFirstByEmailIgnoreCaseOrderByCreatedAtAsc(email);
        }
        return existing;
    }

    Optional<ClientEntity> byId(UUID id) {
        return id == null ? Optional.empty() : clients.findById(id);
    }

    /** True when any client record with this phone or email may not book online. Checked on every public booking. */
    @Transactional(readOnly = true)
    public boolean isBlocked(String phone, String email) {
        return (phone != null && clients.existsByBookingBlockedTrueAndPhone(phone))
                || (email != null && clients.existsByBookingBlockedTrueAndEmailIgnoreCase(email));
    }

    @Transactional
    public ClientView assignGroup(UUID id, UUID groupId) {
        ClientEntity client = clients.findById(id).orElseThrow(() -> ApplicationException.notFound("Client not found."));
        if (groupId != null) {
            groups.get(groupId);
        }
        client.setGroupId(groupId);
        return clients.save(client).toView();
    }

    /** Blocking also revokes every personal link of the client, so nothing already sent keeps working. */
    @Transactional
    public ClientView setBookingBlocked(UUID id, boolean blocked) {
        ClientEntity client = clients.findById(id).orElseThrow(() -> ApplicationException.notFound("Client not found."));
        client.setBookingBlocked(blocked);
        if (blocked) {
            links.revokePersonalLinksOf(id);
        }
        return clients.save(client).toView();
    }

    /** The client ticked the box on the booking form. A later booking without the tick never withdraws it. */
    @Transactional
    void grantConsent(ClientEntity client, ConsentSource source) {
        client.grantMarketingConsent(source, clock.instant());
        clients.save(client);
    }

    /** The owner records that the client agreed (or no longer agrees) to hear from her, for example in person. */
    @Transactional
    public ClientView setMarketingConsent(UUID id, boolean consent) {
        ClientEntity client = clients.findById(id).orElseThrow(() -> ApplicationException.notFound("Client not found."));
        if (consent) {
            client.grantMarketingConsent(ConsentSource.IN_PERSON, clock.instant());
        } else {
            client.withdrawMarketingConsent();
        }
        return clients.save(client).toView();
    }

    @Transactional
    public ClientView updateRules(UUID id, RuleSet rules) {
        ClientEntity client = clients.findById(id).orElseThrow(() -> ApplicationException.notFound("Client not found."));
        RuleValidation.validate(rules, surveys);
        client.applyRules(rules);
        return clients.save(client).toView();
    }

    /** What the client inherits where she has no rule of her own: her group's rules over the business defaults. */
    @Transactional(readOnly = true)
    public EffectiveBookingRules inheritedRules(ClientView client) {
        ClientGroupView group = client.groupId() == null ? null : groups.find(client.groupId()).orElse(null);
        return group == null ? rules.inheritedByGroup() : rules.inheritedByClient(group, null);
    }

    @Transactional(readOnly = true)
    public List<ClientView> search(String query) {
        String q = query == null ? "" : query.trim();
        List<ClientEntity> found = q.isEmpty() ? clients.findAllByOrderByFullNameAsc() : clients.search(q);
        return found.stream().limit(MAX_RESULTS).map(ClientEntity::toView).toList();
    }

    @Transactional(readOnly = true)
    public ClientDetail get(UUID id) {
        ClientEntity client = clients.findById(id).orElseThrow(() -> ApplicationException.notFound("Client not found."));
        List<AppointmentView> history = appointments.findByClient(id).stream().map(AppointmentEntity::toView).toList();
        return new ClientDetail(client.toView(), history);
    }

    @Transactional
    public ClientView update(UUID id, ClientUpdate update) {
        ClientEntity client = clients.findById(id).orElseThrow(() -> ApplicationException.notFound("Client not found."));
        String name = update.fullName() == null ? "" : update.fullName().trim();
        String phone = ContactDetails.normalizePhone(update.phone());
        String email = ContactDetails.normalizeEmail(update.email());
        if (name.isEmpty()) {
            throw ApplicationException.badRequest("Name is required.");
        }
        if (phone != null && !ContactDetails.isValidPhone(phone)) {
            throw ApplicationException.badRequest("Please enter a valid phone number.");
        }
        if (email != null && !ContactDetails.isValidEmail(email)) {
            throw ApplicationException.badRequest("Please enter a valid email address.");
        }
        client.setFullName(name);
        client.setPhone(phone);
        client.setEmail(email);
        client.setInstagram(update.instagram() == null || update.instagram().isBlank() ? null : update.instagram().trim());
        client.setNotes(update.notes() == null || update.notes().isBlank() ? null : update.notes().trim());
        return clients.save(client).toView();
    }
}
