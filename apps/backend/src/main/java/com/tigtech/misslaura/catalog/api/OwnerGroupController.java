package com.tigtech.misslaura.catalog.api;

import com.tigtech.misslaura.catalog.application.ClientGroupService;
import com.tigtech.misslaura.catalog.application.GroupCommand;
import com.tigtech.misslaura.catalog.domain.DisplayStyle;
import com.tigtech.misslaura.catalog.application.GroupServiceCommand;
import com.tigtech.misslaura.catalog.application.RulesResolver;
import com.tigtech.misslaura.catalog.domain.ClientGroupView;
import com.tigtech.misslaura.catalog.domain.GroupServiceView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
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

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/owner/groups")
@Tag(name = "Owner: groups")
public class OwnerGroupController {

    private final ClientGroupService groups;
    private final RulesResolver rules;

    public OwnerGroupController(ClientGroupService groups, RulesResolver rules) {
        this.groups = groups;
        this.rules = rules;
    }

    public record GroupRequest(
            @NotBlank @Size(max = 120) String name,
            @Size(max = 80) String slug,
            @Size(max = 7) String color,
            String description,
            int priority,
            boolean active,
            UUID calendarId,
            @Valid RuleBody rules,
            @io.swagger.v3.oas.annotations.media.Schema(description = "LIST or CATALOG; leave out to keep the current one")
            DisplayStyle displayStyle
    ) {
        GroupCommand toCommand() {
            return new GroupCommand(name, slug, color, description, priority, active, calendarId,
                    rules == null ? null : rules.toRuleSet(), displayStyle);
        }
    }

    public record GroupServiceBody(@NotNull UUID serviceId, @Min(0) Integer priceCents, @Min(0) Integer depositCents) {
    }

    public record GroupServicesRequest(@NotNull List<@Valid GroupServiceBody> services) {
    }

    public record GroupResponse(
            UUID id,
            String name,
            String slug,
            String color,
            String description,
            int priority,
            boolean active,
            int sortOrder,
            UUID calendarId,
            RuleBody rules,
            RuleBody inherited,
            List<GroupServiceBody> services,
            Instant createdAt,
            @io.swagger.v3.oas.annotations.media.Schema(description = "The group whose time slots every other group follows")
            boolean defaultGroup,
            DisplayStyle displayStyle
    ) {
    }

    private GroupResponse respond(ClientGroupView g) {
        List<GroupServiceBody> services = groups.servicesOf(g.id()).stream().map(OwnerGroupController::body).toList();
        return new GroupResponse(g.id(), g.name(), g.slug(), g.color(), g.description(), g.priority(), g.active(), g.sortOrder(),
                g.calendarId(), RuleBody.of(g.rules()), RuleBody.of(rules.inheritedByGroup()), services, g.createdAt(), g.defaultGroup(), g.displayStyle());
    }

    private static GroupServiceBody body(GroupServiceView s) {
        return new GroupServiceBody(s.serviceId(), s.priceCents(), s.depositCents());
    }

    @GetMapping
    @Operation(summary = "All groups in display order, with their rules and the services they offer")
    public List<GroupResponse> list() {
        return groups.list().stream().map(this::respond).toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "One group")
    public GroupResponse get(@PathVariable UUID id) {
        return respond(groups.get(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a group", description = "A blank slug is made from the name; a missing calendar means the default one.")
    public GroupResponse create(@Valid @RequestBody GroupRequest request) {
        return respond(groups.create(request.toCommand()));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Edit a group, its calendar and its rules",
            description = "Rule fields set to null inherit from the business settings. To move a group to another calendar, "
                    + "check /api/owner/groups/{id}/calendar-move-check first.")
    public GroupResponse update(@PathVariable UUID id, @Valid @RequestBody GroupRequest request) {
        return respond(groups.update(id, request.toCommand()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a group with its links, services and time slots",
            description = "Booked appointments stay. Clients of the group are left without a group. The Default group cannot be deleted.")
    public void delete(@PathVariable UUID id) {
        groups.delete(id);
    }

    @PostMapping("/{id}/duplicate")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Duplicate a group with its rules, services, fixed slots and open windows")
    public GroupResponse duplicate(@PathVariable UUID id) {
        return respond(groups.duplicate(id));
    }

    @PutMapping("/{id}/services")
    @Operation(summary = "Replace the services of a group",
            description = "Each service may carry its own price and deposit; null means the catalog value.")
    public GroupResponse replaceServices(@PathVariable UUID id, @Valid @RequestBody GroupServicesRequest request) {
        groups.replaceServices(id, request.services().stream()
                .map(s -> new GroupServiceCommand(s.serviceId(), s.priceCents(), s.depositCents())).toList());
        return respond(groups.get(id));
    }
}
