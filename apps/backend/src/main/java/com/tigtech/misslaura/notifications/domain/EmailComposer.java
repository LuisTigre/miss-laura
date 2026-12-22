package com.tigtech.misslaura.notifications.domain;

import com.tigtech.misslaura.shared.events.AppointmentSnapshot;
import com.tigtech.misslaura.shared.events.BookingContent;

import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.Currency;
import java.util.Locale;

/** Writes the emails. Plain Java: no templates engine, no Spring. All times are shown in the business time zone. */
public final class EmailComposer {

    private static final String DEFAULT_BRAND = "#a8578f";

    private EmailComposer() {
    }

    public static EmailMessage compose(NotificationKind kind, AppointmentSnapshot a, BusinessInfo b, String to) {
        return compose(kind, a, b, to, null);
    }

    /** As above; {@code loyalty} is shown in the client's confirmation and reminder only, and is null when there is nothing to say. */
    public static EmailMessage compose(NotificationKind kind, AppointmentSnapshot a, BusinessInfo b, String to, LoyaltyNote loyalty) {
        final String brand = brand(b);
        final String onBrand = textOn(brand);
        DateTimeFormatter longFormat = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy 'at' HH:mm", Locale.ENGLISH).withZone(b.zone());
        DateTimeFormatter shortFormat = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.ENGLISH).withZone(b.zone());
        String when = longFormat.format(a.startAt());
        String shortWhen = shortFormat.format(a.startAt());
        String cancelLink = b.publicUrl() + "/cancel/" + a.cancelToken();
        String first = firstName(a.clientName());
        String name = a.displayName();
        BookingContent content = a.content();
        String dateOnly = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH).withZone(b.zone()).format(a.startAt());
        String timeOnly = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH).withZone(b.zone()).format(a.startAt());

        String subject;
        String heading;
        String intro;
        boolean details = true;
        boolean clientFooter = true;
        String closing = null;
        String actionLabel = null;
        String actionUrl = null;
        String welcome = null;
        switch (kind) {
            case CLIENT_CONFIRMATION -> {
                subject = "Your appointment is confirmed: " + name + ", " + shortWhen;
                heading = "You're booked!";
                intro = "Hi " + first + ", your appointment with " + b.name() + " is confirmed.";
                if (notBlank(content.confirmationMessage())) {
                    intro = MessageTemplate.render(content.confirmationMessage(), first, dateOnly, timeOnly, content.linkName() == null ? name : content.linkName());
                }
                if (content.firstBooking()) {
                    welcome = notBlank(content.welcomeMessage())
                            ? MessageTemplate.render(content.welcomeMessage(), first, dateOnly, timeOnly, content.linkName() == null ? name : content.linkName())
                            : "Welcome, " + first + "! This is your first booking with " + b.name() + ", and we are looking forward to meeting you.";
                }
            }
            case CLIENT_REMINDER -> {
                subject = "Reminder: " + name + " on " + shortWhen;
                heading = "See you soon";
                intro = "Hi " + first + ", a friendly reminder of your appointment with " + b.name() + ".";
            }
            case CLIENT_RESCHEDULED -> {
                subject = "Your appointment was moved to " + shortWhen;
                heading = "Your appointment has a new time";
                intro = "Hi " + first + ", your appointment with " + b.name() + " was moved. The new time is below.";
            }
            case CLIENT_CANCELLED -> {
                subject = "Your appointment was cancelled: " + name + ", " + shortWhen;
                heading = "Appointment cancelled";
                intro = "Hi " + first + ", your appointment with " + b.name() + " is cancelled.";
                clientFooter = false;
                closing = "You are welcome to book a new time any time at " + b.publicUrl() + "/book.";
            }
            case OWNER_NEW_BOOKING -> {
                subject = "New booking: " + a.clientName() + ", " + name + ", " + shortWhen;
                heading = "New booking";
                intro = a.clientName() + " booked " + name + ".";
                clientFooter = false;
            }
            case OWNER_CANCELLED -> {
                subject = "Cancelled by client: " + a.clientName() + ", " + name + ", " + shortWhen;
                heading = "Client cancelled";
                intro = a.clientName() + " cancelled their appointment. The time is free again.";
                clientFooter = false;
            }
            case CLIENT_REVIEW_REQUEST -> {
                subject = "How was your visit to " + b.name() + "?";
                heading = "How did it go?";
                intro = "Hi " + first + ", thank you for coming in for " + name + " on " + shortWhen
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
        boolean prices = ownerMail || content.showPrices();
        StringBuilder text = new StringBuilder(heading).append("\n\n").append(intro).append("\n");
        if (welcome != null) {
            text.append("\n").append(welcome).append("\n");
        }
        StringBuilder rows = new StringBuilder();
        if (details) {
            row(text, rows, hasService(a) ? "Service" : "Booking", name);
            row(text, rows, "When", when);
            if (content.agreedPriceCents() != null) {
                row(text, rows, "Agreed price", money(a, a.totalCents()));
            } else if (prices && a.totalBeforeLoyaltyCents() > 0) {
                row(text, rows, "Price", money(a, a.totalCents()));
            }
            if (prices && a.loyaltyDiscountCents() > 0) {
                String reward = a.loyaltyRewardName() == null || a.loyaltyRewardName().isBlank() ? "Loyalty reward" : a.loyaltyRewardName();
                row(text, rows, "Reward", reward + " (−" + money(a, a.loyaltyDiscountCents()) + ")");
            }
            if (prices) {
                if (a.paidCents() > 0) {
                    row(text, rows, "Deposit paid", money(a, a.paidCents()));
                    if (a.totalCents() > a.paidCents()) {
                        row(text, rows, "To pay at the visit", money(a, a.totalCents() - a.paidCents()));
                    }
                } else if (a.depositCents() > 0) {
                    row(text, rows, "Deposit due", money(a, a.depositCents()));
                }
            }
            boolean manual = "MANUAL".equals(content.paymentMode());
            if (manual || (ownerMail && content.paymentMode() != null)) {
                row(text, rows, "Payment", manual ? "Cash or bank transfer" : "Online");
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
        boolean answersShown = kind == NotificationKind.CLIENT_CONFIRMATION || kind == NotificationKind.OWNER_NEW_BOOKING;
        if (answersShown && notBlank(content.answersSummary())) {
            String title = ownerMail ? "Survey answers" : "Your answers";
            text.append("\n").append(title).append(":\n");
            extra.append("<p style=\"margin:20px 0 6px;font-weight:700\">").append(esc(title)).append("</p><ul style=\"margin:0;padding-left:20px;line-height:1.5\">");
            for (String line : content.answersSummary().split("\n")) {
                if (!line.isBlank()) {
                    text.append("- ").append(line.trim()).append("\n");
                    extra.append("<li>").append(esc(line.trim())).append("</li>");
                }
            }
            extra.append("</ul>");
        }
        boolean paymentKind = kind == NotificationKind.CLIENT_CONFIRMATION || kind == NotificationKind.CLIENT_REMINDER;
        String loyaltySentence = paymentKind && loyalty != null ? loyalty.sentence() : null;
        if (loyaltySentence != null) {
            text.append("\nYour loyalty points:\n").append(loyaltySentence).append("\n");
            extra.append("<p style=\"margin:20px 0 6px;font-weight:700\">Your loyalty points</p><p style=\"margin:0;line-height:1.5\">")
                    .append(esc(loyaltySentence)).append("</p>");
        }
        boolean settled = a.paidCents() > 0 && a.paidCents() >= a.totalCents();
        if (paymentKind && "MANUAL".equals(content.paymentMode()) && notBlank(content.manualPaymentInstructions()) && !settled) {
            text.append("\nHow to pay:\n").append(content.manualPaymentInstructions().trim()).append("\n");
            extra.append("<p style=\"margin:20px 0 6px;font-weight:700\">How to pay</p><p style=\"margin:0;line-height:1.5\">")
                    .append(para(content.manualPaymentInstructions().trim())).append("</p>");
        }
        if (clientFooter) {
            text.append("\nNeed to cancel? ").append(cancelLink).append("\n");
            extra.append("<p style=\"margin:24px 0 8px\">Need to cancel?</p><p style=\"margin:0\"><a style=\"display:inline-block;color:")
                    .append(brand).append(";border:2px solid ").append(brand)
                    .append(";text-decoration:none;font-weight:700;padding:10px 20px;border-radius:12px\" href=\"")
                    .append(esc(cancelLink)).append("\">Cancel my appointment</a></p>");
        }
        if (actionUrl != null) {
            text.append("\n").append(actionLabel).append(": ").append(actionUrl).append("\n");
            extra.append("<p style=\"margin:24px 0 0\"><a style=\"display:inline-block;background:").append(brand)
                    .append(";color:").append(onBrand).append(";text-decoration:none;font-weight:700;padding:12px 22px;border-radius:12px\" href=\"")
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
            extra.append("<p style=\"margin:20px 0 0\"><a style=\"color:").append(brand).append("\" href=\"")
                    .append(esc(b.publicUrl())).append("/\">Open the calendar</a></p>");
        }
        String contact = contactLine(b);
        if (!ownerMail && !contact.isEmpty()) {
            text.append("\n").append(contact).append("\n");
            extra.append("<p style=\"margin:20px 0 0;color:#6b6478\">").append(esc(contact)).append("</p>");
        }
        if (!ownerMail && notBlank(b.address())) {
            String map = mapLink(b.address());
            text.append("Where: ").append(b.address()).append(" (").append(map).append(")\n");
            extra.append("<p style=\"margin:12px 0 0;color:#6b6478\">Where: ").append(esc(b.address()))
                    .append(" · <a style=\"color:").append(brand).append("\" href=\"").append(esc(map)).append("\">Open the map</a></p>");
        }
        text.append("\n").append(b.name());

        String html = "<!doctype html><html><body style=\"margin:0;padding:24px;background:#f6f4f8;font-family:Arial,Helvetica,sans-serif;color:#14111a\">"
                + "<div style=\"max-width:520px;margin:0 auto;background:#ffffff;border-radius:16px;padding:28px;border:1px solid #e4e0ea\">"
                + header(b, brand)
                + "<h1 style=\"font-size:22px;margin:16px 0 8px\">" + esc(heading) + "</h1>"
                + "<p style=\"margin:0 0 16px;line-height:1.5\">" + para(intro) + "</p>"
                + (welcome == null ? "" : "<p style=\"margin:0 0 16px;line-height:1.5\">" + para(welcome) + "</p>")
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

    /** The logo beside the name when there is one, otherwise the name in the brand colour, as before. */
    private static String header(BusinessInfo b, String brand) {
        String name = "<span style=\"font-weight:800;font-size:18px;color:" + brand + ";vertical-align:middle\">" + esc(b.name()) + "</span>";
        if (!notBlank(b.logoUrl()) || !b.logoUrl().startsWith("https://")) {
            return "<div>" + name + "</div>";
        }
        return "<div><img src=\"" + esc(b.logoUrl()) + "\" alt=\"\" width=\"44\" height=\"44\" "
                + "style=\"width:44px;height:44px;border-radius:10px;object-fit:cover;vertical-align:middle;margin-right:10px\">"
                + name + "</div>";
    }

    /** The business's colour, unless it is missing or too pale to read on white; then the app's own. */
    static String brand(BusinessInfo b) {
        String c = b.brandColor();
        if (c == null || !c.matches("#[0-9a-fA-F]{6}") || luminance(c) > 0.6) {
            return DEFAULT_BRAND;
        }
        return c.toLowerCase(Locale.ROOT);
    }

    /** White text on dark colours, near-black on light ones. */
    static String textOn(String color) {
        return luminance(color) > 0.45 ? "#14111a" : "#ffffff";
    }

    private static double luminance(String hex) {
        double[] rgb = new double[3];
        for (int i = 0; i < 3; i++) {
            double v = Integer.parseInt(hex.substring(1 + i * 2, 3 + i * 2), 16) / 255.0;
            rgb[i] = v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * rgb[0] + 0.7152 * rgb[1] + 0.0722 * rgb[2];
    }

    static String mapLink(String address) {
        return "https://www.google.com/maps/search/?api=1&query=" + java.net.URLEncoder.encode(address.trim(), java.nio.charset.StandardCharsets.UTF_8);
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

    private static boolean hasService(AppointmentSnapshot a) {
        String link = a.content().linkName();
        return notBlank(a.serviceName()) && !"null".equalsIgnoreCase(a.serviceName().trim()) && !a.serviceName().equals(link);
    }

    /** Escaped text with line breaks kept. */
    private static String para(String s) {
        return esc(s).replace("\r\n", "\n").replace("\n", "<br>");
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
