package com.tigtech.misslaura.booking.api;

import com.tigtech.misslaura.booking.application.ClientService;
import com.tigtech.misslaura.booking.domain.ClientView;
import com.tigtech.misslaura.scheduling.application.StaffService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/owner/clients")
@Tag(name = "Owner: clients")
public class OwnerClientController {

    private final ClientService clients;
    private final StaffService staff;

    public OwnerClientController(ClientService clients, StaffService staff) {
        this.clients = clients;
        this.staff = staff;
    }

    public record ClientResponse(UUID id, String fullName, String phone, String email, String instagram, String notes,
                                 Instant createdAt) {

        static ClientResponse from(ClientView c) {
            return new ClientResponse(c.id(), c.fullName(), c.phone(), c.email(), c.instagram(), c.notes(), c.createdAt());
        }
    }

    public record ClientDetailResponse(ClientResponse client, List<OwnerAppointmentResponse> appointments) {
    }

    public record ClientRequest(
            @NotBlank @Size(max = 160) String fullName,
            @Size(max = 40) String phone,
            @Size(max = 200) String email,
            @Size(max = 80) String instagram,
            String notes
    ) {
    }

    @GetMapping
    @Operation(summary = "Search clients by name, phone, email or Instagram (all clients when q is empty)")
    public List<ClientResponse> search(@RequestParam(required = false) String q) {
        return clients.search(q).stream().map(ClientResponse::from).toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "A client with their booking history, newest first")
    public ClientDetailResponse get(@PathVariable UUID id) {
        ClientService.ClientDetail detail = clients.get(id);
        Map<UUID, String> names = staff.names();
        return new ClientDetailResponse(ClientResponse.from(detail.client()),
                detail.appointments().stream().map(a -> OwnerAppointmentResponse.from(a, names)).toList());
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a client's contact details and notes")
    public ClientResponse update(@PathVariable UUID id, @Valid @RequestBody ClientRequest request) {
        return ClientResponse.from(clients.update(id, new ClientService.ClientUpdate(
                request.fullName(), request.phone(), request.email(), request.instagram(), request.notes())));
    }
}
