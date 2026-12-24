package com.tigtech.misslaura.booking.api;

import com.tigtech.misslaura.booking.application.SurveyCommand;
import com.tigtech.misslaura.booking.application.SurveyService;
import com.tigtech.misslaura.booking.domain.SurveyPosition;
import com.tigtech.misslaura.booking.domain.SurveyDateMode;
import com.tigtech.misslaura.booking.domain.SurveyQuestionType;
import com.tigtech.misslaura.booking.domain.SurveyView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/owner/surveys")
@Tag(name = "Owner: surveys")
public class OwnerSurveyController {

    private final SurveyService surveys;

    public OwnerSurveyController(SurveyService surveys) {
        this.surveys = surveys;
    }

    public record QuestionBody(
            @Schema(description = "An existing question's id to update it; any other id (a temporary one) creates a new question")
            UUID id,
            @NotBlank @Size(max = 200) String label,
            @Size(max = 400) String helpText,
            @NotNull SurveyQuestionType type,
            List<@Size(max = 120) String> options,
            boolean required,
            @Schema(description = "false hides the question from new bookings; its past answers stay") Boolean active,
            @Schema(description = "Show only when this earlier question has the answer showIfAnswer (may be a temporary id)")
            UUID showIfQuestionId,
            @Size(max = 300) String showIfAnswer,
            @Schema(description = "Number questions only: the smallest answer allowed (optional)") BigDecimal numberMin,
            @Schema(description = "Number questions only: the largest answer allowed (optional)") BigDecimal numberMax,
            @Schema(description = "Date questions only: DATE, TIME or DATE_TIME (default DATE)") SurveyDateMode dateMode
    ) {
    }

    public record SurveyRequest(
            @NotBlank @Size(max = 120) String name,
            @Size(max = 1000) String intro,
            SurveyPosition position,
            Boolean active,
            @Valid List<QuestionBody> questions
    ) {

        SurveyCommand toCommand() {
            List<SurveyCommand.QuestionCommand> questions = (this.questions == null ? List.<QuestionBody>of() : this.questions).stream()
                    .map(q -> new SurveyCommand.QuestionCommand(q.id(), q.label(), q.helpText(), q.type(), q.options(), q.required(),
                            q.active() == null || q.active(), q.showIfQuestionId(), q.showIfAnswer(),
                            q.numberMin(), q.numberMax(), q.dateMode()))
                    .toList();
            return new SurveyCommand(name, intro, position, active == null || active, questions);
        }
    }

    public record UsageBody(List<String> groups, List<String> links, int clients, boolean business) {
    }

    public record QuestionResponse(UUID id, String label, String helpText, SurveyQuestionType type, List<String> options,
                                   boolean required, boolean active, UUID showIfQuestionId, String showIfAnswer,
                                   BigDecimal numberMin, BigDecimal numberMax, SurveyDateMode dateMode) {
    }

    public record SurveyResponse(UUID id, String name, String intro, SurveyPosition position, boolean active,
                                 List<QuestionResponse> questions, UsageBody usedBy) {

        static SurveyResponse of(SurveyView s, SurveyService.Usage usage) {
            return new SurveyResponse(s.id(), s.name(), s.intro(), s.position(), s.active(),
                    s.questions().stream().map(q -> new QuestionResponse(q.id(), q.label(), q.helpText(), q.type(), q.options(),
                            q.required(), q.active(), q.showIfQuestionId(), q.showIfAnswer(),
                            q.numberMin(), q.numberMax(), q.dateMode())).toList(),
                    new UsageBody(usage.groups(), usage.links(), usage.clients(), usage.business()));
        }
    }

    @GetMapping
    @Operation(summary = "All surveys, with where each one is used")
    public List<SurveyResponse> list() {
        return surveys.list().stream().map(this::respond).toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "One survey with its questions")
    public SurveyResponse get(@PathVariable UUID id) {
        return respond(surveys.get(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a survey")
    public SurveyResponse create(@Valid @RequestBody SurveyRequest request) {
        return respond(surveys.create(request.toCommand()));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Replace a survey's header and questions",
            description = "Past answers keep the label they were given under. A question left out of the request that already has "
                    + "answers is deactivated instead of deleted.")
    public SurveyResponse update(@PathVariable UUID id, @Valid @RequestBody SurveyRequest request) {
        return respond(surveys.update(id, request.toCommand()));
    }

    @PostMapping("/{id}/duplicate")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Copy a survey with its questions")
    public SurveyResponse duplicate(@PathVariable UUID id) {
        return respond(surveys.duplicate(id));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a survey", description = "409 while a group, link, client or the business settings still uses it.")
    public void delete(@PathVariable UUID id) {
        surveys.delete(id);
    }

    private SurveyResponse respond(SurveyView survey) {
        return SurveyResponse.of(survey, surveys.usageOf(survey.id()));
    }
}
