package com.tigtech.misslaura.booking.api;

import com.tigtech.misslaura.booking.application.AppointmentManagementService;
import com.tigtech.misslaura.booking.application.OwnerBookingCommand;
import com.tigtech.misslaura.booking.domain.AppointmentStatus;
import com.tigtech.misslaura.catalog.domain.PaymentMode;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/owner/appointments")
@Tag(name = "Owner: appointments")
public class OwnerAppointmentController {

    private final AppointmentManagementService appointments;

    public OwnerAppointmentController(AppointmentManagementService appointments) {
        this.appointments = appointments;
    }

    public record CreateRequest(
            @Schema(description = "Defaults to the client's group, then to a group offering the service") UUID groupId,
            @Schema(description = "Defaults to the group's calendar") UUID calendarId,
            @Schema(description = "Optional: a booking without a service needs durationMinutes or uses the group's default length") UUID serviceId,
            @NotNull Instant startAt,
            UUID clientId,
            @Size(max = 160) String fullName,
            @Size(max = 40) String phone,
            @Size(max = 200) String email,
            @Size(max = 1000) String notes,
            String ownerNotes,
            Integer priceCents,
            @Min(1) @Max(1440) Integer durationMinutes,
            @Schema(description = "A price agreed beforehand, in cents; it becomes the total") @Min(0) Integer agreedPriceCents,
            @Schema(description = "How the client pays") PaymentMode paymentMode
    ) {
    }

    public record RescheduleRequest(@NotNull Instant startAt) {
    }

    public record StatusRequest(@NotNull AppointmentStatus status) {
    }

    public record NotesRequest(String ownerNotes) {
    }

    public record AgreedPriceRequest(@Min(0) Integer agreedPriceCents) {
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
        return appointments.list(from, to, status).stream().map(OwnerAppointmentResponse::from).toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "One appointment")
    public OwnerAppointmentResponse get(@PathVariable UUID id) {
        return OwnerAppointmentResponse.from(appointments.get(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Book an appointment for a client",
            description = "Any time that is free on the calendar works, inside the group's slots or not; minimum notice is ignored. 409 when the time is taken or off.")
    public OwnerAppointmentResponse create(@Valid @RequestBody CreateRequest request) {
        return OwnerAppointmentResponse.from(appointments.create(new OwnerBookingCommand(
                request.groupId(), request.calendarId(), request.serviceId(), request.startAt(), request.clientId(), request.fullName(), request.phone(),
                request.email(), request.notes(), request.ownerNotes(), request.priceCents(), request.durationMinutes(),
                request.agreedPriceCents(), request.paymentMode())));
    }

    @PostMapping("/{id}/reschedule")
    @Operation(summary = "Move a confirmed appointment to another start time")
    public OwnerAppointmentResponse reschedule(@PathVariable UUID id, @Valid @RequestBody RescheduleRequest request) {
        return OwnerAppointmentResponse.from(appointments.reschedule(id, request.startAt()));
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Cancel an appointment (frees the time)")
    public OwnerAppointmentResponse cancel(@PathVariable UUID id) {
        return OwnerAppointmentResponse.from(appointments.cancel(id));
    }

    @PostMapping("/{id}/status")
    @Operation(summary = "Mark an appointment completed, no-show, cancelled or confirmed again")
    public OwnerAppointmentResponse status(@PathVariable UUID id, @Valid @RequestBody StatusRequest request) {
        return OwnerAppointmentResponse.from(appointments.changeStatus(id, request.status()));
    }

    @PostMapping("/{id}/deposit-paid")
    @Operation(summary = "Record that the deposit was received outside the app (and confirm a booking waiting for it)")
    public OwnerAppointmentResponse depositPaid(@PathVariable UUID id) {
        return OwnerAppointmentResponse.from(appointments.markDepositPaid(id));
    }

    @PostMapping("/{id}/mark-paid")
    @Operation(summary = "Record that a booking paid by cash or transfer has been paid",
            description = "Only for payment mode MANUAL. Marks everything up to the total as paid; 409 when there is nothing to pay.")
    public OwnerAppointmentResponse markPaid(@PathVariable UUID id) {
        return OwnerAppointmentResponse.from(appointments.markManualPaid(id));
    }

    @PutMapping("/{id}/agreed-price")
    @Operation(summary = "Set or clear the agreed price", description = "null clears it; the total then follows the price of what was booked.")
    public OwnerAppointmentResponse agreedPrice(@PathVariable UUID id, @Valid @RequestBody AgreedPriceRequest request) {
        return OwnerAppointmentResponse.from(appointments.setAgreedPrice(id, request.agreedPriceCents()));
    }

    @PatchMapping("/{id}/notes")
    @Operation(summary = "Edit the owner's private notes")
    public OwnerAppointmentResponse notes(@PathVariable UUID id, @RequestBody NotesRequest request) {
        return OwnerAppointmentResponse.from(appointments.editOwnerNotes(id, request.ownerNotes()));
    }
}
