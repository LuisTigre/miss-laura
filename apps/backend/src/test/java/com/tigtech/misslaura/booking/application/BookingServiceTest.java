package com.tigtech.misslaura.booking.application;

import com.tigtech.misslaura.booking.infrastructure.AppointmentEntity;
import com.tigtech.misslaura.booking.infrastructure.AppointmentRepository;
import com.tigtech.misslaura.booking.infrastructure.ClientEntity;
import com.tigtech.misslaura.catalog.application.CatalogService;
import com.tigtech.misslaura.catalog.domain.ServiceView;
import com.tigtech.misslaura.scheduling.application.AvailabilityService;
import com.tigtech.misslaura.scheduling.application.StaffService;
import com.tigtech.misslaura.scheduling.application.BusinessSettingsService;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The database exclusion constraint is the last line of defence when two requests race past the check. */
class BookingServiceTest {

    private static final Instant START = Instant.parse("2027-01-05T08:00:00Z");

    @Test
    void aRaceLostToTheDatabaseConstraintIsReportedAsAConflict() {
        CatalogService catalog = mock(CatalogService.class);
        AvailabilityService availability = mock(AvailabilityService.class);
        ClientService clients = mock(ClientService.class);
        AppointmentRepository appointments = mock(AppointmentRepository.class);
        StaffService staff = mock(StaffService.class);
        ServiceView service = new ServiceView(UUID.randomUUID(), "Braids", "braids", null, 120, 30000, 0, "PLN", "#c2410c", true, 0);
        when(catalog.findActiveBySlug("braids")).thenReturn(Optional.of(service));
        when(staff.defaultStaffId()).thenReturn(UUID.randomUUID());
        when(availability.isSlotFree(any(), anyInt(), any(), anyBoolean(), isNull())).thenReturn(true);
        when(clients.findOrCreate(any(), any(), any(), any())).thenReturn(new ClientEntity());
        when(appointments.saveAndFlush(any(AppointmentEntity.class))).thenThrow(new DataIntegrityViolationException("exclusion"));
        var booking = new BookingService(catalog, availability, mock(BusinessSettingsService.class), staff, clients, appointments,
                mock(AppointmentEvents.class), mock(PaymentService.class), Clock.fixed(START.minusSeconds(86400), ZoneOffset.UTC));

        assertThatThrownBy(() -> booking.bookPublic(new PublicBookingCommand(
                "braids", START, "Anna", "600100200", null, null, null)))
                .isInstanceOf(ApplicationException.class)
                .extracting("status").isEqualTo(409);
    }

    @Test
    void aFilledHoneypotSavesNothing() {
        AppointmentRepository appointments = mock(AppointmentRepository.class);
        ClientService clients = mock(ClientService.class);
        CatalogService catalog = mock(CatalogService.class);
        var booking = new BookingService(catalog, mock(AvailabilityService.class), mock(BusinessSettingsService.class),
                mock(StaffService.class), clients, appointments, mock(AppointmentEvents.class), mock(PaymentService.class), Clock.fixed(START, ZoneOffset.UTC));

        var summary = booking.bookPublic(new PublicBookingCommand("braids", START, "Bot", null, null, null, "http://spam"));

        assertThat(summary.appointment().cancelToken()).isNotBlank();
        verify(appointments, never()).saveAndFlush(any());
        verify(appointments, never()).save(any());
        verify(clients, never()).findOrCreate(any(), any(), any(), any());
    }
}
