package com.tigtech.misslaura.booking.api;

import com.tigtech.misslaura.booking.application.BookingService;
import com.tigtech.misslaura.booking.application.PublicBookingCommand;
import com.tigtech.misslaura.identity.application.TenantDirectory;
import com.tigtech.misslaura.identity.domain.TenantView;
import com.tigtech.misslaura.shared.tenancy.TenantContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/public/appointments")
@Tag(name = "Public booking")
@SecurityRequirements
public class PublicAppointmentController {

    private final BookingService booking;
    private final TenantDirectory tenants;

    public PublicAppointmentController(BookingService booking, TenantDirectory tenants) {
        this.booking = booking;
        this.tenants = tenants;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Book a time slot without an account",
            description = "Re-checks the link, the service and the slot inside the transaction. Phone or email is required.")
    @ApiResponse(responseCode = "201", description = "Booked")
    @ApiResponse(responseCode = "400", description = "Missing or invalid name, contact details or time")
    @ApiResponse(responseCode = "404", description = "Inactive, revoked, expired or used-up link (always the same message), or a service the link does not offer")
    @ApiResponse(responseCode = "403", description = "This client may not book online")
    @ApiResponse(responseCode = "409", description = "The slot was just taken or is no longer bookable")
    public PublicAppointmentResponse book(@RequestBody PublicBookingRequest request) {
        // The link names the business; a link that does not exist books into no business and is refused as unknown.
        UUID business = tenants.forLink(request.linkSlug()).flatMap(tenants::find).filter(TenantView::active)
                .map(TenantView::id).orElse(TenantContext.NONE);
        return TenantContext.call(business, () -> PublicAppointmentResponse.from(booking.bookPublic(new PublicBookingCommand(
                request.linkSlug(), request.serviceId(), request.startAt(), request.fullName(), request.phone(),
                request.email(), request.notes(), request.website(), request.agreedPriceCents(), request.answers(),
                request.paymentMode(), request.marketingConsent(), request.staffId(), request.language()))));
    }

    @GetMapping("/{cancelToken}")
    @Operation(summary = "Booking summary for the client, found by the secret token in their cancel link")
    public PublicAppointmentResponse summary(@PathVariable String cancelToken) {
        return PublicAppointmentResponse.from(booking.findByToken(cancelToken));
    }

    @PostMapping("/{cancelToken}/cancel")
    @Operation(summary = "Cancel a booking",
            description = "Allowed until the business's cancellation notice before the start; otherwise 409 with the reason.")
    public PublicAppointmentResponse cancel(@PathVariable String cancelToken) {
        return PublicAppointmentResponse.from(booking.cancelByToken(cancelToken));
    }
}
