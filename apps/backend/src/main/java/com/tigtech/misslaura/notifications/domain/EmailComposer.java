package com.tigtech.misslaura.notifications.domain;

import com.tigtech.misslaura.shared.events.AppointmentSnapshot;

import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.Currency;
import java.util.Locale;

/** Writes the emails. Plain Java: no templates engine, no Spring. All times are shown in the business time zone. */
public final class EmailComposer {

    private static final String BRAND = "#a8578f";

    private EmailComposer() {
    }

    public static EmailMessage compose(NotificationKind kind, AppointmentSnapshot a, BusinessInfo b, String to) {
        DateTimeFormatter longFormat = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy 'at' HH:mm", Locale.ENGLISH).withZone(b.zone());
        DateTimeFormatter shortFormat = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.ENGLISH).withZone(b.zone());
        String when = longFormat.format(a.startAt());
        String shortWhen = shortFormat.format(a.startAt());
        String price = price(a);
        String cancelLink = b.publicUrl() + "/cancel/" + a.cancelToken();
        String first = firstName(a.clientName());

        String subject;
        String heading;
        String intro;
        boolean details = true;
        boolean clientFooter = true;
        String closing = null;
        String actionLabel = null;
        String actionUrl = null;
        switch (kind) {
            case CLIENT_CONFIRMATION -> {
                subject = "Your appointment is confirmed: " + a.serviceName() + ", " + shortWhen;
                heading = "You're booked!";
                intro = "Hi " + first + ", your appointment with " + b.name() + " is confirmed.";
            }
            case CLIENT_REMINDER -> {
                subject = "Reminder: " + a.serviceName() + " on " + shortWhen;
                heading = "See you soon";
                intro = "Hi " + first + ", a friendly reminder of your appointment with " + b.name() + ".";
            }
            case CLIENT_RESCHEDULED -> {
                subject = "Your appointment was moved to " + shortWhen;
                heading = "Your appointment has a new time";
                intro = "Hi " + first + ", your appointment with " + b.name() + " was moved. The new time is below.";
            }
            case CLIENT_CANCELLED -> {
                subject = "Your appointment was cancelled: " + a.serviceName() + ", " + shortWhen;
                heading = "Appointment cancelled";
                intro = "Hi " + first + ", your appointment with " + b.name() + " is cancelled.";
                clientFooter = false;
                closing = "You are welcome to book a new time any time at " + b.publicUrl() + "/book.";
            }
            case OWNER_NEW_BOOKING -> {
                subject = "New booking: " + a.clientName() + ", " + a.serviceName() + ", " + shortWhen;
                heading = "New booking";
                intro = a.clientName() + " booked " + a.serviceName() + ".";
                clientFooter = false;
            }
            case OWNER_CANCELLED -> {
                subject = "Cancelled by client: " + a.clientName() + ", " + a.serviceName() + ", " + shortWhen;
                heading = "Client cancelled";
                intro = a.clientName() + " cancelled their appointment. The time is free again.";
                clientFooter = false;
            }
            case CLIENT_REVIEW_REQUEST -> {
                subject = "How was your visit to " + b.name() + "?";
                heading = "How did it go?";
                intro = "Hi " + first + ", thank you for coming in for " + a.serviceName() + " on " + shortWhen
                        + ". A short review takes a minute and means a lot.";
                details = false;
                clientFooter = false;
                actionLabel = "Leave a review";
                actionUrl = b.publicUrl() + "/review/" + a.cancelToken();
            }
            case OWNER_TEST -> {
                subject = "Test email from " + b.name();
                heading = "Email is working";
                intro = "This is a test message. Booking confirmations and copies will arrive at this address.";
                details = false;
                clientFooter = false;
            }
            default -> throw new IllegalArgumentException("Not an email kind: " + kind);
        }

        boolean ownerMail = kind.name().startsWith("OWNER_");
        StringBuilder text = new StringBuilder(heading).append("\n\n").append(intro).append("\n");
        StringBuilder rows = new StringBuilder();
        if (details) {
            row(text, rows, "Service", a.serviceName());
            row(text, rows, "When", when);
            row(text, rows, "Price", price);
            if (a.paidCents() > 0) {
                row(text, rows, "Deposit paid", money(a, a.paidCents()));
                if (a.priceCents() > a.paidCents()) {
                    row(text, rows, "To pay at the visit", money(a, a.priceCents() - a.paidCents()));
                }
            } else if (a.depositCents() > 0) {
                row(text, rows, "Deposit due", money(a, a.depositCents()));
            }
            if (ownerMail) {
                row(text, rows, "Client", a.clientName());
                if (notBlank(a.clientPhone())) {
                    row(text, rows, "Phone", a.clientPhone());
                }
                if (notBlank(a.clientEmail())) {
                    row(text, rows, "Email", a.clientEmail());
                }
                if (notBlank(a.clientNotes())) {
                    row(text, rows, "Client note", a.clientNotes());
                }
            }
        }
        StringBuilder extra = new StringBuilder();
        if (clientFooter) {
            text.append("\nNeed to cancel? ").append(cancelLink).append("\n");
            extra.append("<p style=\"margin:20px 0 0\">Need to cancel? <a style=\"color:").append(BRAND)
                    .append("\" href=\"").append(esc(cancelLink)).append("\">Open your booking</a></p>");
        }
        if (actionUrl != null) {
            text.append("\n").append(actionLabel).append(": ").append(actionUrl).append("\n");
            extra.append("<p style=\"margin:24px 0 0\"><a style=\"display:inline-block;background:").append(BRAND)
                    .append(";color:#ffffff;text-decoration:none;font-weight:700;padding:12px 22px;border-radius:12px\" href=\"")
                    .append(esc(actionUrl)).append("\">").append(esc(actionLabel)).append("</a></p>");
        }
        if (kind == NotificationKind.OWNER_CANCELLED && a.paidCents() > 0) {
            String refund = "A deposit of " + money(a, a.paidCents()) + " was paid online. Refund it from your payment dashboard if it is due.";
            text.append("\n").append(refund).append("\n");
            extra.append("<p style=\"margin:20px 0 0\">").append(esc(refund)).append("</p>");
        }
        if (closing != null) {
            text.append("\n").append(closing).append("\n");
            extra.append("<p style=\"margin:20px 0 0\">").append(esc(closing)).append("</p>");
        }
        if (ownerMail && details) {
            text.append("\nOpen the calendar: ").append(b.publicUrl()).append("/\n");
            extra.append("<p style=\"margin:20px 0 0\"><a style=\"color:").append(BRAND).append("\" href=\"")
                    .append(esc(b.publicUrl())).append("/\">Open the calendar</a></p>");
        }
        String contact = contactLine(b);
        if (!ownerMail && !contact.isEmpty()) {
            text.append("\n").append(contact).append("\n");
            extra.append("<p style=\"margin:20px 0 0;color:#6b6478\">").append(esc(contact)).append("</p>");
        }
        text.append("\n").append(b.name());

        String html = "<!doctype html><html><body style=\"margin:0;padding:24px;background:#f6f4f8;font-family:Arial,Helvetica,sans-serif;color:#14111a\">"
                + "<div style=\"max-width:520px;margin:0 auto;background:#ffffff;border-radius:16px;padding:28px;border:1px solid #e4e0ea\">"
                + "<div style=\"font-weight:800;font-size:18px;color:" + BRAND + "\">" + esc(b.name()) + "</div>"
                + "<h1 style=\"font-size:22px;margin:16px 0 8px\">" + esc(heading) + "</h1>"
                + "<p style=\"margin:0 0 16px;line-height:1.5\">" + esc(intro) + "</p>"
                + (rows.length() > 0 ? "<table style=\"width:100%;border-collapse:collapse\">" + rows + "</table>" : "")
                + extra
                + "</div></body></html>";
        return new EmailMessage(to, subject, html, text.toString(), notBlank(b.ownerEmail()) && !ownerMail ? b.ownerEmail() : null);
    }

    private static void row(StringBuilder text, StringBuilder rows, String label, String value) {
        text.append(label).append(": ").append(value).append("\n");
        rows.append("<tr><td style=\"padding:8px 0;border-top:1px solid #e4e0ea;color:#6b6478;width:110px\">").append(esc(label))
                .append("</td><td style=\"padding:8px 0;border-top:1px solid #e4e0ea;font-weight:600\">").append(esc(value)).append("</td></tr>");
    }

    private static String contactLine(BusinessInfo b) {
        StringBuilder sb = new StringBuilder();
        if (notBlank(b.phone())) {
            sb.append("Questions? Call ").append(b.phone());
        }
        if (notBlank(b.instagram())) {
            sb.append(sb.length() == 0 ? "Questions? Find us on Instagram: @" : " or find us on Instagram: @")
                    .append(b.instagram().replaceFirst("^@", ""));
        }
        return sb.toString();
    }

    private static String price(AppointmentSnapshot a) {
        return money(a, a.priceCents());
    }

    static String money(AppointmentSnapshot a, int cents) {
        NumberFormat format = NumberFormat.getCurrencyInstance(new Locale("pl", "PL"));
        try {
            format.setCurrency(Currency.getInstance(a.currency()));
        } catch (IllegalArgumentException e) {
            return cents / 100 + " " + a.currency();
        }
        format.setMinimumFractionDigits(cents % 100 == 0 ? 0 : 2);
        return format.format(cents / 100.0).replace('\u00a0', ' ');
    }

    private static String firstName(String full) {
        String trimmed = full == null ? "" : full.trim();
        int space = trimmed.indexOf(' ');
        return space > 0 ? trimmed.substring(0, space) : trimmed;
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }

    static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }
}
