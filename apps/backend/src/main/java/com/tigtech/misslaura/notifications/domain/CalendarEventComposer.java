package com.tigtech.misslaura.notifications.domain;

import com.tigtech.misslaura.shared.events.AppointmentSnapshot;

/** Decides what the calendar entry for an appointment says. */
public final class CalendarEventComposer {

    private CalendarEventComposer() {
    }

    public static CalendarEvent compose(AppointmentSnapshot a, BusinessInfo b) {
        StringBuilder text = new StringBuilder();
        text.append("Client: ").append(a.clientName()).append('\n');
        line(text, "Phone", a.clientPhone());
        line(text, "Email", a.clientEmail());
        text.append("Price: ").append(EmailComposer.money(a, a.priceCents())).append('\n');
        if (a.depositCents() > 0) {
            text.append("Deposit: ").append(EmailComposer.money(a, a.depositCents())).append(a.paidCents() > 0 ? " (paid)" : " (not paid)").append('\n');
        }
        line(text, "Client note", a.clientNotes());
        text.append("\nBooked with Miss Laura: ").append(b.publicUrl()).append("/cancel/").append(a.cancelToken());
        return new CalendarEvent(a.appointmentId(), a.serviceName() + " · " + a.clientName(), text.toString(), a.startAt(), a.endAt(), b.zone());
    }

    private static void line(StringBuilder text, String label, String value) {
        if (value != null && !value.isBlank()) {
            text.append(label).append(": ").append(value.trim()).append('\n');
        }
    }
}
