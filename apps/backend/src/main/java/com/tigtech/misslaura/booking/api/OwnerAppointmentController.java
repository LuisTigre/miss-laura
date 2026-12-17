package com.tigtech.misslaura.booking.api;

import com.tigtech.misslaura.booking.application.AppointmentManagementService;
import com.tigtech.misslaura.booking.application.OwnerBookingCommand;
import com.tigtech.misslaura.booking.domain.AppointmentStatus;
import com.tigtech.misslaura.booking.domain.AppointmentView;
import com.tigtech.misslaura.scheduling.application.StaffService;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/owner/appointments")
@Tag(name = "Owner: appointments")
public class OwnerAppointmentController {

    private final AppointmentManagementService appointments;
    private final StaffService staff;

    public OwnerAppointmentController(AppointmentManagementService appointments, StaffService staff) {
        this.appointments = appointments;
        this.staff = staff;
    }

    private OwnerAppointmentResponse respond(AppointmentView view) {
        return OwnerAppointmentResponse.from(view, staff.names());
    }

    public record CreateRequest(
            @NotNull UUID serviceId,
            @NotNull Instant startAt,
            UUID clientId,
            @Size(max = 160) String fullName,
            @Size(max = 40) String phone,
            @Size(max = 200) String email,
            @Size(max = 1000) String notes,
            String ownerNotes,
            Integer priceCents,
            @Schema(description = "Staff member doing the appointment; defaults to the first active staff member") UUID staffId
    ) {
    }

    public record RescheduleRequest(@NotNull Instant startAt) {
    }

    public record StatusRequest(@NotNull AppointmentStatus status) {
    }

    public record NotesRequest(String ownerNotes) {
    }

    @GetMapping
    @Operation(summary = "Appointments that overlap a range (for the calendar and the list)",
            description = "from and to are ISO-8601 instants. Optional status filter.")
    public List<OwnerAppointmentResponse> list(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) AppointmentStatus status) {
        if (!to.isAfter(from)) {
            throw ApplicationException.badRequest("\"to\" must be after \"from\".");
        }
        Map<UUID, String> names = staff.names();
        return appointments.list(from, to, status).stream().map(a -> OwnerAppointmentResponse.from(a, names)).toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "One appointment")
    public OwnerAppointmentResponse get(@PathVariable UUID id) {
        return respond(appointments.get(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Book an appointment for a client",
            description = "Minimum notice is ignored; working hours, blocked times and other appointments still apply (409 otherwise).")
    public OwnerAppointmentResponse create(@Valid @RequestBody CreateRequest request) {
        return respond(appointments.create(new OwnerBookingCommand(
                request.serviceId(), request.startAt(), request.clientId(), request.fullName(), request.phone(),
                request.email(), request.notes(), request.ownerNotes(), request.priceCents(), request.staffId())));
    }

    @PostMapping("/{id}/reschedule")
    @Operation(summary = "Move a confirmed appointment to another start time")
    public OwnerAppointmentResponse reschedule(@PathVariable UUID id, @Valid @RequestBody RescheduleRequest request) {
        return respond(appointments.reschedule(id, request.startAt()));
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Cancel an appointment (frees the time)")
    public OwnerAppointmentResponse cancel(@PathVariable UUID id) {
        return respond(appointments.cancel(id));
    }

    @PostMapping("/{id}/status")
    @Operation(summary = "Mark an appointment completed, no-show, cancelled or confirmed again")
    public OwnerAppointmentResponse status(@PathVariable UUID id, @Valid @RequestBody StatusRequest request) {
        return respond(appointments.changeStatus(id, request.status()));
    }

    @PostMapping("/{id}/deposit-paid")
    @Operation(summary = "Record that the deposit was received outside the app (and confirm a booking waiting for it)")
    public OwnerAppointmentResponse depositPaid(@PathVariable UUID id) {
        return respond(appointments.markDepositPaid(id));
    }

    @PatchMapping("/{id}/notes")
    @Operation(summary = "Edit the owner's private notes")
    public OwnerAppointmentResponse notes(@PathVariable UUID id, @RequestBody NotesRequest request) {
        return respond(appointments.editOwnerNotes(id, request.ownerNotes()));
    }
}
