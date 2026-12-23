package com.tigtech.misslaura.booking.application;

import com.tigtech.misslaura.booking.infrastructure.AppointmentEntity;
import com.tigtech.misslaura.booking.infrastructure.AppointmentRepository;
import com.tigtech.misslaura.booking.infrastructure.ClientEntity;
import com.tigtech.misslaura.catalog.application.BookingLinkService;
import com.tigtech.misslaura.catalog.application.CatalogService;
import com.tigtech.misslaura.catalog.application.ClientGroupService;
import com.tigtech.misslaura.catalog.domain.BookingLinkContext;
import com.tigtech.misslaura.catalog.domain.BookingLinkView;
import com.tigtech.misslaura.catalog.domain.ClientGroupView;
import com.tigtech.misslaura.catalog.domain.EffectiveBookingRules;
import com.tigtech.misslaura.catalog.domain.OfferedService;
import com.tigtech.misslaura.catalog.domain.RuleSet;
import com.tigtech.misslaura.catalog.domain.SchedulingMode;
import com.tigtech.misslaura.catalog.domain.ServiceSelection;
import com.tigtech.misslaura.catalog.domain.ServiceView;
import com.tigtech.misslaura.scheduling.application.AvailabilityService;
import com.tigtech.misslaura.scheduling.domain.Slot;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The database exclusion constraint is the last line of defence when two requests race past the check. */
class BookingServiceTest {

    private static final Instant START = Instant.parse("2027-01-05T08:00:00Z");

    private static BookingService service(PublicLinkService publicLinks, AvailabilityService availability, ClientService clients,
                                          AppointmentRepository appointments, Clock clock) {
        ClientPriceService prices = mock(ClientPriceService.class);
        when(prices.apply(any(), any(), any())).thenAnswer(call -> call.getArgument(0));
        return new BookingService(mock(CatalogService.class), publicLinks, mock(BookingLinkService.class), mock(ClientGroupService.class),
                availability, clients, appointments,
                mock(AppointmentEvents.class), mock(PaymentService.class), mock(SurveyService.class), prices,
                mock(AppointmentRules.class), mock(LoyaltyService.class),
                new StaffAssignment(mock(com.tigtech.misslaura.scheduling.application.StaffService.class)), clock);
    }

    @Test
    void aRaceLostToTheDatabaseConstraintIsReportedAsAConflict() {
        UUID calendarId = UUID.randomUUID();
        UUID groupId = UUID.randomUUID();
        ServiceView braids = new ServiceView(UUID.randomUUID(), "Braids", "braids", null, 120, 30000, 0, "PLN", "#c2410c",
                SchedulingMode.FLEXIBLE, true, 0);
        var group = new ClientGroupView(groupId, "Everyone", "everyone", "#c2410c", null, 0, true, 0, calendarId, RuleSet.EMPTY, START, true);
        var link = new BookingLinkView(UUID.randomUUID(), groupId, "Braids", "braids", null, null, false, true, 0, RuleSet.EMPTY,
                Set.of(), null, null, 0, null, null, null, null, START);
        var offered = new OfferedService(braids, 30000, 0);
        var rules = new EffectiveBookingRules(true, 0, 60, 24, 0, ServiceSelection.PRESET, braids.id(), 60);
        var resolved = new PublicLinkService.Resolved(new BookingLinkContext(link, group, List.of(offered)), rules, Optional.empty());
        var selection = new PublicLinkService.Selection(offered, SchedulingMode.FLEXIBLE, 120);
        PublicLinkService publicLinks = mock(PublicLinkService.class);
        when(publicLinks.resolve("braids")).thenReturn(resolved);
        when(publicLinks.select(resolved, null)).thenReturn(selection);
        when(publicLinks.paymentModes(any())).thenReturn(java.util.Set.of(com.tigtech.misslaura.catalog.domain.PaymentMode.ONLINE));
        AvailabilityService availability = mock(AvailabilityService.class);
        when(availability.freeSlotAt(any(), any())).thenReturn(Optional.of(new Slot(START, START.plusSeconds(3600))));
        ClientService clients = mock(ClientService.class);
        when(clients.findOrCreate(any(), any(), any(), any(), any())).thenReturn(new ClientEntity());
        AppointmentRepository appointments = mock(AppointmentRepository.class);
        when(appointments.saveAndFlush(any(AppointmentEntity.class))).thenThrow(new DataIntegrityViolationException("exclusion"));
        var booking = service(publicLinks, availability, clients, appointments, Clock.fixed(START.minusSeconds(86400), ZoneOffset.UTC));

        assertThatThrownBy(() -> booking.bookPublic(new PublicBookingCommand(
                "braids", null, START, "Anna", "600100200", null, null, null)))
                .isInstanceOf(ApplicationException.class)
                .extracting("status").isEqualTo(409);
    }

    @Test
    void aFilledHoneypotSavesNothing() {
        AppointmentRepository appointments = mock(AppointmentRepository.class);
        ClientService clients = mock(ClientService.class);
        var booking = service(mock(PublicLinkService.class), mock(AvailabilityService.class), clients, appointments,
                Clock.fixed(START, ZoneOffset.UTC));

        var summary = booking.bookPublic(new PublicBookingCommand("braids", null, START, "Bot", null, null, null, "http://spam"));

        assertThat(summary.appointment().cancelToken()).isNotBlank();
        verify(appointments, never()).saveAndFlush(any());
        verify(appointments, never()).save(any());
        verify(clients, never()).findOrCreate(any(), any(), any(), any(), any());
    }

    private static EffectiveBookingRules formRules(boolean askAgreedPrice) {
        return new EffectiveBookingRules(true, 0, 60, 24, 0, ServiceSelection.PRESET, null, 60, askAgreedPrice, null,
                java.util.Set.of(com.tigtech.misslaura.catalog.domain.PaymentMode.ONLINE), null, null, null, null);
    }

    @Test
    void theAgreedPriceIsRequiredOnlyWhenTheFormAsksForIt() {
        assertThat(BookingService.agreedPriceOf(formRules(false), 5000)).isNull();
        assertThat(BookingService.agreedPriceOf(formRules(true), 5000)).isEqualTo(5000);
        assertThatThrownBy(() -> BookingService.agreedPriceOf(formRules(true), null)).isInstanceOf(ApplicationException.class);
        assertThatThrownBy(() -> BookingService.agreedPriceOf(formRules(true), 0)).isInstanceOf(ApplicationException.class);
        assertThatThrownBy(() -> BookingService.agreedPriceOf(formRules(true), Integer.MAX_VALUE)).isInstanceOf(ApplicationException.class);
    }

    @Test
    void thePaymentModeIsChosenOnlyWhenSeveralAreOffered() {
        var online = com.tigtech.misslaura.catalog.domain.PaymentMode.ONLINE;
        var manual = com.tigtech.misslaura.catalog.domain.PaymentMode.MANUAL;
        assertThat(BookingService.paymentModeOf(java.util.Set.of(manual), null)).isEqualTo(manual);
        assertThat(BookingService.paymentModeOf(java.util.Set.of(manual), online)).isEqualTo(manual);
        assertThat(BookingService.paymentModeOf(java.util.Set.of(online, manual), manual)).isEqualTo(manual);
        assertThatThrownBy(() -> BookingService.paymentModeOf(java.util.Set.of(online, manual), null)).isInstanceOf(ApplicationException.class);
    }
}
