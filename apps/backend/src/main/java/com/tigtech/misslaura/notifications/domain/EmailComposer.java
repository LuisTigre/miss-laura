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
        return compose(kind, a, b, to, loyalty, MessageTexts.DEFAULT);
    }

    /** As above, written in {@code language} ("en", "pt" or "pl"; anything else gives English). */
    public static EmailMessage compose(NotificationKind kind, AppointmentSnapshot a, BusinessInfo b, String to, LoyaltyNote loyalty,
                                       String language) {
        final MessageTexts m = MessageTexts.of(language);
        final String brand = brand(b);
        final String onBrand = textOn(brand);
        DateTimeFormatter longFormat = DateTimeFormatter.ofPattern(m.t("date.long"), m.locale()).withZone(b.zone());
        DateTimeFormatter shortFormat = DateTimeFormatter.ofPattern(m.t("date.short"), m.locale()).withZone(b.zone());
        String when = longFormat.format(a.startAt());
        String shortWhen = shortFormat.format(a.startAt());
        String cancelLink = b.publicUrl() + "/cancel/" + a.cancelToken();
        String first = firstName(a.clientName());
        String name = a.displayName();
        BookingContent content = a.content();
        String dateOnly = DateTimeFormatter.ofPattern(m.t("date.day"), m.locale()).withZone(b.zone()).format(a.startAt());
        String timeOnly = DateTimeFormatter.ofPattern("HH:mm", m.locale()).withZone(b.zone()).format(a.startAt());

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
                subject = m.t("confirmation.subject", "name", name, "when", shortWhen);
                heading = m.t("confirmation.heading");
                intro = m.t("confirmation.intro", "first", first, "business", b.name());
                if (notBlank(content.confirmationMessage())) {
                    intro = MessageTemplate.render(content.confirmationMessage(), first, dateOnly, timeOnly, content.linkName() == null ? name : content.linkName());
                }
                if (content.firstBooking()) {
                    welcome = notBlank(content.welcomeMessage())
                            ? MessageTemplate.render(content.welcomeMessage(), first, dateOnly, timeOnly, content.linkName() == null ? name : content.linkName())
                            : m.t("confirmation.welcome", "first", first, "business", b.name());
                }
            }
            case CLIENT_REMINDER -> {
                subject = m.t("reminder.subject", "name", name, "when", shortWhen);
                heading = m.t("reminder.heading");
                intro = m.t("reminder.intro", "first", first, "business", b.name());
            }
            case CLIENT_RESCHEDULED -> {
                subject = m.t("rescheduled.subject", "when", shortWhen);
                heading = m.t("rescheduled.heading");
                intro = m.t("rescheduled.intro", "first", first, "business", b.name());
            }
            case CLIENT_CANCELLED -> {
                subject = m.t("cancelled.subject", "name", name, "when", shortWhen);
                heading = m.t("cancelled.heading");
                intro = m.t("cancelled.intro", "first", first, "business", b.name());
                clientFooter = false;
                closing = m.t("cancelled.closing", "url", b.publicUrl() + "/book");
            }
            case OWNER_NEW_BOOKING -> {
                subject = m.t("ownerNew.subject", "client", a.clientName(), "name", name, "when", shortWhen);
                heading = m.t("ownerNew.heading");
                intro = m.t("ownerNew.intro", "client", a.clientName(), "name", name);
                clientFooter = false;
            }
            case OWNER_CANCELLED -> {
                subject = m.t("ownerCancelled.subject", "client", a.clientName(), "name", name, "when", shortWhen);
                heading = m.t("ownerCancelled.heading");
                intro = m.t("ownerCancelled.intro", "client", a.clientName());
                clientFooter = false;
            }
            case CLIENT_REVIEW_REQUEST -> {
                subject = m.t("review.subject", "business", b.name());
                heading = m.t("review.heading");
                intro = m.t("review.intro", "first", first, "name", name, "when", shortWhen);
                details = false;
                clientFooter = false;
                actionLabel = m.t("review.action");
                actionUrl = b.publicUrl() + "/review/" + a.cancelToken();
            }
            case OWNER_TEST -> {
                subject = m.t("test.subject", "business", b.name());
                heading = m.t("test.heading");
                intro = m.t("test.intro");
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
            row(text, rows, m.t(hasService(a) ? "row.service" : "row.booking"), name);
            row(text, rows, m.t("row.when"), when);
            if (content.agreedPriceCents() != null) {
                row(text, rows, m.t("row.agreedPrice"), money(a, a.totalCents()));
            } else if (prices && a.totalBeforeLoyaltyCents() > 0) {
                row(text, rows, m.t("row.price"), money(a, a.totalCents()));
            }
            if (prices && a.loyaltyDiscountCents() > 0) {
                String reward = a.loyaltyRewardName() == null || a.loyaltyRewardName().isBlank() ? m.t("row.loyaltyReward") : a.loyaltyRewardName();
                row(text, rows, m.t("row.reward"), reward + " (−" + money(a, a.loyaltyDiscountCents()) + ")");
            }
            if (prices) {
                if (a.paidCents() > 0) {
                    row(text, rows, m.t("row.depositPaid"), money(a, a.paidCents()));
                    if (a.totalCents() > a.paidCents()) {
                        row(text, rows, m.t("row.toPay"), money(a, a.totalCents() - a.paidCents()));
                    }
                } else if (a.depositCents() > 0) {
                    row(text, rows, m.t("row.depositDue"), money(a, a.depositCents()));
                }
            }
            boolean manual = "MANUAL".equals(content.paymentMode());
            if (manual || (ownerMail && content.paymentMode() != null)) {
                row(text, rows, m.t("row.payment"), m.t(manual ? "row.paymentManual" : "row.paymentOnline"));
            }
            if (ownerMail) {
                row(text, rows, m.t("row.client"), a.clientName());
                if (notBlank(a.clientPhone())) {
                    row(text, rows, m.t("row.phone"), a.clientPhone());
                }
                if (notBlank(a.clientEmail())) {
                    row(text, rows, m.t("row.email"), a.clientEmail());
                }
                if (notBlank(a.clientNotes())) {
                    row(text, rows, m.t("row.clientNote"), a.clientNotes());
                }
            }
        }
        StringBuilder extra = new StringBuilder();
        boolean answersShown = kind == NotificationKind.CLIENT_CONFIRMATION || kind == NotificationKind.OWNER_NEW_BOOKING;
        if (answersShown && notBlank(content.answersSummary())) {
            String title = m.t(ownerMail ? "answers.owner" : "answers.client");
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
        String loyaltySentence = paymentKind && loyalty != null ? loyalty.sentence(m) : null;
        if (loyaltySentence != null) {
            text.append("\n").append(m.t("loyalty.title")).append(":\n").append(loyaltySentence).append("\n");
            extra.append("<p style=\"margin:20px 0 6px;font-weight:700\">").append(esc(m.t("loyalty.title"))).append("</p><p style=\"margin:0;line-height:1.5\">")
                    .append(esc(loyaltySentence)).append("</p>");
        }
        boolean settled = a.paidCents() > 0 && a.paidCents() >= a.totalCents();
        if (paymentKind && "MANUAL".equals(content.paymentMode()) && notBlank(content.manualPaymentInstructions()) && !settled) {
            text.append("\n").append(m.t("pay.title")).append(":\n").append(content.manualPaymentInstructions().trim()).append("\n");
            extra.append("<p style=\"margin:20px 0 6px;font-weight:700\">").append(esc(m.t("pay.title"))).append("</p><p style=\"margin:0;line-height:1.5\">")
                    .append(para(content.manualPaymentInstructions().trim())).append("</p>");
        }
        if (clientFooter) {
            text.append("\n").append(m.t("cancel.question")).append(" ").append(cancelLink).append("\n");
            extra.append("<p style=\"margin:24px 0 8px\">").append(esc(m.t("cancel.question"))).append("</p>")
                    .append("<p style=\"margin:0\"><a style=\"display:inline-block;color:")
                    .append(brand).append(";border:2px solid ").append(brand)
                    .append(";text-decoration:none;font-weight:700;padding:10px 20px;border-radius:12px\" href=\"")
                    .append(esc(cancelLink)).append("\">").append(esc(m.t("cancel.button"))).append("</a></p>");
        }
        if (actionUrl != null) {
            text.append("\n").append(actionLabel).append(": ").append(actionUrl).append("\n");
            extra.append("<p style=\"margin:24px 0 0\"><a style=\"display:inline-block;background:").append(brand)
                    .append(";color:").append(onBrand).append(";text-decoration:none;font-weight:700;padding:12px 22px;border-radius:12px\" href=\"")
                    .append(esc(actionUrl)).append("\">").append(esc(actionLabel)).append("</a></p>");
        }
        if (kind == NotificationKind.OWNER_CANCELLED && a.paidCents() > 0) {
            String refund = m.t("refund", "amount", money(a, a.paidCents()));
            text.append("\n").append(refund).append("\n");
            extra.append("<p style=\"margin:20px 0 0\">").append(esc(refund)).append("</p>");
        }
        if (closing != null) {
            text.append("\n").append(closing).append("\n");
            extra.append("<p style=\"margin:20px 0 0\">").append(esc(closing)).append("</p>");
        }
        if (ownerMail && details) {
            text.append("\n").append(m.t("openCalendar")).append(": ").append(b.publicUrl()).append("/\n");
            extra.append("<p style=\"margin:20px 0 0\"><a style=\"color:").append(brand).append("\" href=\"")
                    .append(esc(b.publicUrl())).append("/\">").append(esc(m.t("openCalendar"))).append("</a></p>");
        }
        String contact = contactLine(b, m);
        if (!ownerMail && !contact.isEmpty()) {
            text.append("\n").append(contact).append("\n");
            extra.append("<p style=\"margin:20px 0 0;color:#6b6478\">").append(esc(contact)).append("</p>");
        }
        if (!ownerMail && notBlank(b.address())) {
            String map = mapLink(b.address());
            text.append(m.t("where", "address", b.address())).append(" (").append(map).append(")\n");
            extra.append("<p style=\"margin:12px 0 0;color:#6b6478\">").append(esc(m.t("where", "address", b.address())))
                    .append(" · <a style=\"color:").append(brand).append("\" href=\"").append(esc(map)).append("\">").append(esc(m.t("openMap"))).append("</a></p>");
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

    private static String contactLine(BusinessInfo b, MessageTexts m) {
        StringBuilder sb = new StringBuilder();
        if (notBlank(b.phone())) {
            sb.append(m.t("contact.call", "phone", b.phone()));
        }
        if (notBlank(b.instagram())) {
            String handle = b.instagram().replaceFirst("^@", "");
            sb.append(m.t(sb.length() == 0 ? "contact.instagram" : "contact.alsoInstagram", "handle", handle));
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
