package com.tigtech.misslaura.notifications.domain;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;

/**
 * The emails about the owner's own account: the welcome with the link to choose her password, and the link to choose
 * a new one. In English, Portuguese or Polish, with the app's own look (the business has no brand yet).
 */
public final class AccountEmails {

    private static final String BRAND = "#a8578f";
    private static final ZoneId ZONE = ZoneId.of("Europe/Warsaw");

    private static final Map<String, Map<String, String>> TEXTS = Map.of(
            "en", Map.ofEntries(
                    Map.entry("welcome.subject", "Welcome to {app}: your booking page for {business}"),
                    Map.entry("welcome.title", "Welcome to {app}"),
                    Map.entry("welcome.intro", "An account has been created for you to run the online booking of {business}."),
                    Map.entry("welcome.what", "From your panel you set your services, prices and opening hours, share your booking link, and see every appointment in one calendar. Clients book in a few taps and get their confirmations and reminders by email."),
                    Map.entry("welcome.step", "To start, choose your own password. Nobody else knows it, not even us."),
                    Map.entry("welcome.button", "Choose my password"),
                    Map.entry("welcome.account", "Your account: {email}"),
                    Map.entry("welcome.until", "This link works once, until {date}. If it has expired, ask for a new one."),
                    Map.entry("reset.subject", "Choose a new password for {app}"),
                    Map.entry("reset.title", "Choose a new password"),
                    Map.entry("reset.intro", "We received a request to choose a new password for {email}."),
                    Map.entry("reset.button", "Choose a new password"),
                    Map.entry("reset.until", "This link works once and expires within an hour."),
                    Map.entry("reset.ignore", "If you did not ask for this, ignore this email: your password stays the same."),
                    Map.entry("signup.subject", "We received your request for {business}"),
                    Map.entry("signup.title", "Thank you, {name}"),
                    Map.entry("signup.intro", "We received your request to take online bookings for {business} with {app}."),
                    Map.entry("signup.next", "We will read it and answer by email within one or two working days. When your page is ready, you will get an email with a link to choose your password."),
                    Map.entry("signup.ignore", "If you did not send this request, you can ignore this email."),
                    Map.entry("date", "d MMMM yyyy")),
            "pt", Map.ofEntries(
                    Map.entry("welcome.subject", "Boas-vindas à {app}: a sua página de marcações para {business}"),
                    Map.entry("welcome.title", "Boas-vindas à {app}"),
                    Map.entry("welcome.intro", "Foi criada uma conta para si, para gerir as marcações online de {business}."),
                    Map.entry("welcome.what", "No seu painel define os serviços, os preços e o horário, partilha o seu link de marcações e vê todas as marcações num só calendário. As clientes marcam em poucos toques e recebem a confirmação e os lembretes por email."),
                    Map.entry("welcome.step", "Para começar, escolha a sua palavra-passe. Mais ninguém a conhece, nem nós."),
                    Map.entry("welcome.button", "Escolher a minha palavra-passe"),
                    Map.entry("welcome.account", "A sua conta: {email}"),
                    Map.entry("welcome.until", "Este link só funciona uma vez, até {date}. Se tiver expirado, peça um novo."),
                    Map.entry("reset.subject", "Escolha uma nova palavra-passe para a {app}"),
                    Map.entry("reset.title", "Escolha uma nova palavra-passe"),
                    Map.entry("reset.intro", "Recebemos um pedido para escolher uma nova palavra-passe para {email}."),
                    Map.entry("reset.button", "Escolher uma nova palavra-passe"),
                    Map.entry("reset.until", "Este link só funciona uma vez e expira dentro de uma hora."),
                    Map.entry("reset.ignore", "Se não fez este pedido, ignore este email: a sua palavra-passe não muda."),
                    Map.entry("signup.subject", "Recebemos o seu pedido para {business}"),
                    Map.entry("signup.title", "Obrigado, {name}"),
                    Map.entry("signup.intro", "Recebemos o seu pedido para receber marcações online de {business} com a {app}."),
                    Map.entry("signup.next", "Vamos lê-lo e responder por email dentro de um ou dois dias úteis. Quando a sua página estiver pronta, recebe um email com um link para escolher a sua palavra-passe."),
                    Map.entry("signup.ignore", "Se não fez este pedido, pode ignorar este email."),
                    Map.entry("date", "d 'de' MMMM 'de' yyyy")),
            "pl", Map.ofEntries(
                    Map.entry("welcome.subject", "Witamy w {app}: Twoja strona rezerwacji dla {business}"),
                    Map.entry("welcome.title", "Witamy w {app}"),
                    Map.entry("welcome.intro", "Utworzyliśmy dla Ciebie konto do prowadzenia rezerwacji online dla {business}."),
                    Map.entry("welcome.what", "W panelu ustawisz usługi, ceny i godziny otwarcia, udostępnisz link do rezerwacji i zobaczysz wszystkie wizyty w jednym kalendarzu. Klientki rezerwują w kilka kliknięć i dostają potwierdzenia oraz przypomnienia e-mailem."),
                    Map.entry("welcome.step", "Na początek wybierz własne hasło. Nikt inny go nie zna, nawet my."),
                    Map.entry("welcome.button", "Wybierz hasło"),
                    Map.entry("welcome.account", "Twoje konto: {email}"),
                    Map.entry("welcome.until", "Link działa jeden raz, do {date}. Jeśli wygasł, poproś o nowy."),
                    Map.entry("reset.subject", "Wybierz nowe hasło do {app}"),
                    Map.entry("reset.title", "Wybierz nowe hasło"),
                    Map.entry("reset.intro", "Otrzymaliśmy prośbę o nowe hasło dla {email}."),
                    Map.entry("reset.button", "Wybierz nowe hasło"),
                    Map.entry("reset.until", "Link działa jeden raz i wygasa w ciągu godziny."),
                    Map.entry("reset.ignore", "Jeśli to nie Ty, zignoruj tę wiadomość: Twoje hasło się nie zmieni."),
                    Map.entry("signup.subject", "Otrzymaliśmy Twoje zgłoszenie dla {business}"),
                    Map.entry("signup.title", "Dziękujemy, {name}"),
                    Map.entry("signup.intro", "Otrzymaliśmy Twoje zgłoszenie, aby przyjmować rezerwacje online dla {business} w {app}."),
                    Map.entry("signup.next", "Przeczytamy je i odpowiemy e-mailem w ciągu jednego lub dwóch dni roboczych. Gdy Twoja strona będzie gotowa, dostaniesz e-mail z linkiem do wyboru hasła."),
                    Map.entry("signup.ignore", "Jeśli to zgłoszenie nie pochodzi od Ciebie, zignoruj tę wiadomość."),
                    Map.entry("date", "d MMMM yyyy")));

    private AccountEmails() {
    }

    public static EmailMessage welcome(String app, String business, String email, String url, Instant until, String language) {
        Map<String, String> m = texts(language);
        String date = DateTimeFormatter.ofPattern(m.get("date"), locale(language)).withZone(ZONE).format(until);
        Map<String, String> v = Map.of("app", app, "business", business, "email", email, "date", date);
        return compose(email, fill(m.get("welcome.subject"), v), fill(m.get("welcome.title"), v),
                new String[] {fill(m.get("welcome.intro"), v), m.get("welcome.what"), m.get("welcome.step")},
                m.get("welcome.button"), url, new String[] {fill(m.get("welcome.account"), v), fill(m.get("welcome.until"), v)}, app);
    }

    public static EmailMessage passwordReset(String app, String email, String url, String language) {
        Map<String, String> m = texts(language);
        Map<String, String> v = Map.of("app", app, "email", email);
        return compose(email, fill(m.get("reset.subject"), v), m.get("reset.title"), new String[] {fill(m.get("reset.intro"), v)},
                m.get("reset.button"), url, new String[] {m.get("reset.until"), m.get("reset.ignore")}, app);
    }

    /** Thanks someone who asked to join, and says what happens next. */
    public static EmailMessage signupThanks(String app, String name, String business, String email, String language) {
        Map<String, String> m = texts(language);
        Map<String, String> v = Map.of("app", app, "name", firstName(name), "business", business);
        return compose(email, fill(m.get("signup.subject"), v), fill(m.get("signup.title"), v),
                new String[] {fill(m.get("signup.intro"), v), m.get("signup.next")}, null, null, new String[] {m.get("signup.ignore")}, app);
    }

    /** Tells a platform admin about a new request to join. In English: it is for the people who run the platform. */
    public static EmailMessage signupNotice(String app, String to, String name, String business, String type, String email, String phone,
                                            String language, String message, String adminUrl) {
        String[] lines = {
                "Name: " + name,
                "Business: " + business + " (" + type + ")",
                "Email: " + email,
                "Phone: " + (phone == null ? "-" : phone),
                "Language: " + language,
                "Message: " + (message == null ? "-" : message)};
        return compose(to, "New request to join " + app + ": " + business, "New request to join", lines, "Open the admin page", adminUrl,
                new String[0], app);
    }

    private static String firstName(String full) {
        String trimmed = full == null ? "" : full.strip();
        int space = trimmed.indexOf(' ');
        return space > 0 ? trimmed.substring(0, space) : trimmed;
    }

    private static EmailMessage compose(String to, String subject, String title, String[] paragraphs, String button, String url,
                                        String[] notes, String app) {
        StringBuilder html = new StringBuilder();
        StringBuilder text = new StringBuilder(title).append("\n\n");
        html.append("<!doctype html><html><body style=\"margin:0;padding:24px;background:#f6f4f8;font-family:Arial,Helvetica,sans-serif;color:#14111a\">")
                .append("<div style=\"max-width:520px;margin:0 auto;background:#ffffff;border-radius:16px;padding:28px;border:1px solid #e4e0ea\">")
                .append("<div style=\"font-weight:800;font-size:18px;color:").append(BRAND).append("\">").append(EmailComposer.esc(app)).append("</div>")
                .append("<h1 style=\"font-size:22px;margin:16px 0 8px\">").append(EmailComposer.esc(title)).append("</h1>");
        for (String p : paragraphs) {
            html.append("<p style=\"margin:0 0 14px;line-height:1.5\">").append(EmailComposer.esc(p)).append("</p>");
            text.append(p).append("\n\n");
        }
        if (button != null && url != null) {
            html.append("<p style=\"margin:22px 0\"><a style=\"display:inline-block;background:").append(BRAND)
                    .append(";color:#ffffff;text-decoration:none;font-weight:700;padding:13px 24px;border-radius:12px\" href=\"")
                    .append(EmailComposer.esc(url)).append("\">").append(EmailComposer.esc(button)).append("</a></p>");
            text.append(button).append(": ").append(url).append("\n\n");
        }
        for (String n : notes) {
            html.append("<p style=\"margin:0 0 8px;color:#6b6478;font-size:13px;line-height:1.5\">").append(EmailComposer.esc(n)).append("</p>");
            text.append(n).append("\n");
        }
        html.append("</div></body></html>");
        return new EmailMessage(to, subject, html.toString(), text.toString(), null);
    }

    private static Map<String, String> texts(String language) {
        return TEXTS.getOrDefault(language == null ? "en" : language, TEXTS.get("en"));
    }

    private static Locale locale(String language) {
        return TEXTS.containsKey(language) ? Locale.forLanguageTag(language) : Locale.ENGLISH;
    }

    private static String fill(String template, Map<String, String> values) {
        String out = template;
        for (Map.Entry<String, String> e : values.entrySet()) {
            out = out.replace("{" + e.getKey() + "}", e.getValue());
        }
        return out;
    }
}
