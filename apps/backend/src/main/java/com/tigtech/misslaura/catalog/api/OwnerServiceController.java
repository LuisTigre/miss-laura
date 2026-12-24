package com.tigtech.misslaura.catalog.api;

import com.tigtech.misslaura.catalog.application.CatalogService;
import com.tigtech.misslaura.catalog.application.ClientGroupService;
import com.tigtech.misslaura.catalog.domain.ClientGroupView;
import com.tigtech.misslaura.catalog.domain.ServiceView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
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

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.UUID;

@RestController
@RequestMapping("/api/owner/services")
@Tag(name = "Owner: services")
public class OwnerServiceController {

    private final CatalogService catalog;
    private final ClientGroupService groups;

    public OwnerServiceController(CatalogService catalog, ClientGroupService groups) {
        this.catalog = catalog;
        this.groups = groups;
    }

    private List<OwnerServiceResponse> respond(List<ServiceView> services) {
        Map<UUID, String> names = groups.list().stream().collect(Collectors.toMap(ClientGroupView::id, ClientGroupView::name));
        Map<UUID, List<com.tigtech.misslaura.catalog.domain.GroupServiceView>> offerings = groups.offeringsByService();
        return services.stream().map(s -> OwnerServiceResponse.from(s, offerings.getOrDefault(s.id(), List.of()).stream()
                .map(row -> OwnerServiceResponse.usage(row, names.getOrDefault(row.groupId(), "Group"), s)).toList())).toList();
    }

    private OwnerServiceResponse respond(ServiceView service) {
        return respond(List.of(service)).get(0);
    }

    public record ReorderRequest(@NotNull List<UUID> ids) {
    }

    @GetMapping
    @Operation(summary = "All services, including inactive ones, in display order")
    public List<OwnerServiceResponse> list() {
        return respond(catalog.listAll());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a service", description = "A blank slug is made from the name. 409 when the slug is taken.")
    public OwnerServiceResponse create(@Valid @RequestBody OwnerServiceRequest request) {
        return respond(catalog.create(request.toCommand()));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Edit a service")
    public OwnerServiceResponse update(@PathVariable UUID id, @Valid @RequestBody OwnerServiceRequest request) {
        return respond(catalog.update(id, request.toCommand()));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Deactivate a service",
            description = "Services with bookings are kept; this hides the service from the booking page.")
    public OwnerServiceResponse deactivate(@PathVariable UUID id) {
        return respond(catalog.deactivate(id));
    }

    @PutMapping("/order")
    @Operation(summary = "Reorder services", description = "Send every service id in the new order.")
    public List<OwnerServiceResponse> reorder(@Valid @RequestBody ReorderRequest request) {
        return respond(catalog.reorder(request.ids()));
    }
}
