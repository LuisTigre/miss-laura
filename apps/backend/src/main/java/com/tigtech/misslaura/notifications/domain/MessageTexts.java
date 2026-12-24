package com.tigtech.misslaura.notifications.domain;

import com.tigtech.misslaura.shared.domain.Languages;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * The words of the emails and text messages in each language the app speaks: English, Portuguese and Polish. Placeholders
 * are written {name}. An unknown language falls back to English. Text the owner writes is never translated.
 */
public final class MessageTexts {

    public static final String DEFAULT = "en";

    private static final Map<String, Map<String, String>> TEXTS = new HashMap<>();

    static {
        put("date.long", "EEEE, d MMMM yyyy 'at' HH:mm", "EEEE, d 'de' MMMM 'de' yyyy, 'às' HH:mm", "EEEE, d MMMM yyyy 'o' HH:mm");
        put("date.short", "EEE d MMM, HH:mm", "EEE, d MMM, HH:mm", "EEE d MMM, HH:mm");
        put("date.day", "EEEE, d MMMM yyyy", "EEEE, d 'de' MMMM 'de' yyyy", "EEEE, d MMMM yyyy");
        put("date.sms", "EEE d MMM 'at' HH:mm", "EEE d MMM 'as' HH:mm", "EEE d MMM 'o' HH:mm");
        put("confirmation.subject", "Your appointment is confirmed: {name}, {when}", "A sua marcação está confirmada: {name}, {when}", "Twoja wizyta jest potwierdzona: {name}, {when}");
        put("confirmation.heading", "You're booked!", "Está marcado!", "Do zobaczenia!");
        put("confirmation.intro", "Hi {first}, your appointment with {business} is confirmed.", "Olá {first}, a sua marcação com {business} está confirmada.", "Cześć {first}, Twoja wizyta w {business} jest potwierdzona.");
        put("confirmation.welcome", "Welcome, {first}! This is your first booking with {business}, and we are looking forward to meeting you.", "Bem-vinda, {first}! É a sua primeira marcação com {business} e estamos ansiosas por conhecê-la.", "Witaj, {first}! To Twoja pierwsza rezerwacja w {business}. Cieszymy się, że Cię poznamy.");
        put("reminder.subject", "Reminder: {name} on {when}", "Lembrete: {name}, {when}", "Przypomnienie: {name}, {when}");
        put("reminder.heading", "See you soon", "Até breve", "Do zobaczenia wkrótce");
        put("reminder.intro", "Hi {first}, a friendly reminder of your appointment with {business}.", "Olá {first}, um lembrete da sua marcação com {business}.", "Cześć {first}, przypominamy o Twojej wizycie w {business}.");
        put("rescheduled.subject", "Your appointment was moved to {when}", "A sua marcação passou para {when}", "Twoja wizyta została przeniesiona na {when}");
        put("rescheduled.heading", "Your appointment has a new time", "A sua marcação tem uma nova hora", "Twoja wizyta ma nowy termin");
        put("rescheduled.intro", "Hi {first}, your appointment with {business} was moved. The new time is below.", "Olá {first}, a sua marcação com {business} foi alterada. A nova hora está abaixo.", "Cześć {first}, Twoja wizyta w {business} została przeniesiona. Nowy termin znajdziesz poniżej.");
        put("cancelled.subject", "Your appointment was cancelled: {name}, {when}", "A sua marcação foi cancelada: {name}, {when}", "Twoja wizyta została odwołana: {name}, {when}");
        put("cancelled.heading", "Appointment cancelled", "Marcação cancelada", "Wizyta odwołana");
        put("cancelled.intro", "Hi {first}, your appointment with {business} is cancelled.", "Olá {first}, a sua marcação com {business} foi cancelada.", "Cześć {first}, Twoja wizyta w {business} została odwołana.");
        put("cancelled.closing", "You are welcome to book a new time any time at {url}.", "Pode marcar uma nova hora quando quiser em {url}.", "Nowy termin możesz zarezerwować w każdej chwili na {url}.");
        put("ownerNew.subject", "New booking: {client}, {name}, {when}", "Nova marcação: {client}, {name}, {when}", "Nowa rezerwacja: {client}, {name}, {when}");
        put("ownerNew.heading", "New booking", "Nova marcação", "Nowa rezerwacja");
        put("ownerNew.intro", "{client} booked {name}.", "{client} marcou {name}.", "{client} zarezerwowała: {name}.");
        put("ownerCancelled.subject", "Cancelled by client: {client}, {name}, {when}", "Cancelada pela cliente: {client}, {name}, {when}", "Odwołana przez klientkę: {client}, {name}, {when}");
        put("ownerCancelled.heading", "Client cancelled", "A cliente cancelou", "Klientka odwołała wizytę");
        put("ownerCancelled.intro", "{client} cancelled their appointment. The time is free again.", "{client} cancelou a marcação. A hora ficou livre.", "{client} odwołała wizytę. Termin jest znowu wolny.");
        put("review.subject", "How was your visit to {business}?", "Como correu a sua visita a {business}?", "Jak minęła wizyta w {business}?");
        put("review.heading", "How did it go?", "Como correu?", "Jak było?");
        put("review.intro", "Hi {first}, thank you for coming in for {name} on {when}. A short review takes a minute and means a lot.", "Olá {first}, obrigada pela visita para {name}, {when}. Uma opinião curta demora um minuto e ajuda muito.", "Cześć {first}, dziękujemy za wizytę ({name}, {when}). Krótka opinia zajmie minutę, a bardzo nam pomoże.");
        put("review.action", "Leave a review", "Deixar uma opinião", "Zostaw opinię");
        put("test.subject", "Test email from {business}", "Email de teste de {business}", "Testowy e-mail od {business}");
        put("test.heading", "Email is working", "O email está a funcionar", "E-mail działa");
        put("test.intro", "This is a test message. Booking confirmations and copies will arrive at this address.", "Esta é uma mensagem de teste. As confirmações e cópias das marcações vão chegar a este endereço.", "To jest wiadomość testowa. Potwierdzenia rezerwacji i kopie będą przychodzić na ten adres.");
        put("row.service", "Service", "Serviço", "Usługa");
        put("row.booking", "Booking", "Marcação", "Rezerwacja");
        put("row.when", "When", "Quando", "Kiedy");
        put("row.agreedPrice", "Agreed price", "Preço combinado", "Uzgodniona cena");
        put("row.price", "Price", "Preço", "Cena");
        put("row.reward", "Reward", "Recompensa", "Nagroda");
        put("row.loyaltyReward", "Loyalty reward", "Recompensa de fidelidade", "Nagroda za lojalność");
        put("row.depositPaid", "Deposit paid", "Sinal pago", "Zapłacony zadatek");
        put("row.toPay", "To pay at the visit", "A pagar na visita", "Do zapłaty na wizycie");
        put("row.depositDue", "Deposit due", "Sinal a pagar", "Zadatek do zapłaty");
        put("row.payment", "Payment", "Pagamento", "Płatność");
        put("row.paymentManual", "Cash or bank transfer", "Numerário ou transferência bancária", "Gotówką lub przelewem");
        put("row.paymentOnline", "Online", "Online", "Online");
        put("row.client", "Client", "Cliente", "Klientka");
        put("row.phone", "Phone", "Telefone", "Telefon");
        put("row.email", "Email", "Email", "E-mail");
        put("row.clientNote", "Client note", "Nota da cliente", "Uwagi klientki");
        put("answers.owner", "Survey answers", "Respostas ao questionário", "Odpowiedzi z ankiety");
        put("answers.client", "Your answers", "As suas respostas", "Twoje odpowiedzi");
        put("loyalty.title", "Your loyalty points", "Os seus pontos de fidelidade", "Twoje punkty lojalnościowe");
        put("loyalty.next", "You have {points}: {more} more for {reward}.", "Tem {points}: faltam {more} para {reward}.", "Masz {points}: jeszcze {more} do nagrody: {reward}.");
        put("loyalty.ask", "You have {points}. Ask about using them at your next visit.", "Tem {points}. Pergunte como usá-los na próxima visita.", "Masz {points}. Zapytaj o ich wykorzystanie podczas następnej wizyty.");
        put("points.one", "{count} point", "{count} ponto", "{count} punkt");
        put("points.few", "{count} points", "{count} pontos", "{count} punkty");
        put("points.many", "{count} points", "{count} pontos", "{count} punktów");
        put("pay.title", "How to pay", "Como pagar", "Jak zapłacić");
        put("cancel.question", "Need to cancel?", "Precisa de cancelar?", "Chcesz odwołać?");
        put("cancel.button", "Cancel my appointment", "Cancelar a minha marcação", "Odwołaj moją wizytę");
        put("refund", "A deposit of {amount} was paid online. Refund it from your payment dashboard if it is due.", "Foi pago online um sinal de {amount}. Devolva-o no painel de pagamentos, se for o caso.", "Zadatek {amount} został zapłacony online. Jeśli należy się zwrot, zrób go w panelu płatności.");
        put("openCalendar", "Open the calendar", "Abrir o calendário", "Otwórz kalendarz");
        put("contact.call", "Questions? Call {phone}", "Dúvidas? Ligue para {phone}", "Pytania? Zadzwoń: {phone}");
        put("contact.instagram", "Questions? Find us on Instagram: @{handle}", "Dúvidas? Encontre-nos no Instagram: @{handle}", "Pytania? Znajdziesz nas na Instagramie: @{handle}");
        put("contact.alsoInstagram", " or find us on Instagram: @{handle}", " ou encontre-nos no Instagram: @{handle}", " lub znajdź nas na Instagramie: @{handle}");
        put("where", "Where: {address}", "Onde: {address}", "Gdzie: {address}");
        put("openMap", "Open the map", "Abrir o mapa", "Otwórz mapę");
        put("sms.reminder", "{business}: reminder of your {name} appointment on {when}. Change or cancel: {url}", "{business}: lembrete da sua marcacao {name}, {when}. Alterar ou cancelar: {url}", "{business}: przypomnienie o wizycie {name}, {when}. Zmiana lub odwolanie: {url}");
        put("sms.test", "{business}: this is a test text message. SMS reminders are connected.", "{business}: isto e uma mensagem de teste. Os lembretes por SMS estao ligados.", "{business}: to jest testowy SMS. Przypomnienia SMS sa podlaczone.");
    }

    private final String lang;

    private MessageTexts(String lang) {
        this.lang = lang;
    }

    /** The texts in this language; null, blank or unknown give English. */
    public static MessageTexts of(String language) {
        return new MessageTexts(normalize(language));
    }

    /** "pl-PL", "PT" or "pt_BR" become "pl" or "pt"; anything the app does not speak becomes English. */
    public static String normalize(String language) {
        String supported = Languages.supportedOrNull(language);
        return supported == null ? DEFAULT : supported;
    }

    public String language() {
        return lang;
    }

    public Locale locale() {
        return switch (lang) {
            case "pt" -> new Locale("pt", "PT");
            case "pl" -> new Locale("pl", "PL");
            default -> Locale.ENGLISH;
        };
    }

    /** The text for {@code key} with each {placeholder} replaced; {@code values} alternate name, value. */
    public String t(String key, Object... values) {
        Map<String, String> byLang = TEXTS.get(key);
        if (byLang == null) {
            throw new IllegalArgumentException("No message text " + key);
        }
        String text = byLang.getOrDefault(lang, byLang.get(DEFAULT));
        for (int i = 0; i + 1 < values.length; i += 2) {
            text = text.replace("{" + values[i] + "}", String.valueOf(values[i + 1]));
        }
        return text;
    }

    /** "1 point", "3 punkty", "5 punktów": the plural form the language needs. */
    public String points(long count) {
        return t("points." + pluralForm(count), "count", count);
    }

    private String pluralForm(long n) {
        if (n == 1) {
            return "one";
        }
        if ("pl".equals(lang)) {
            long ten = n % 10;
            long hundred = n % 100;
            return ten >= 2 && ten <= 4 && (hundred < 12 || hundred > 14) ? "few" : "many";
        }
        return "many";
    }

    private static void put(String key, String en, String pt, String pl) {
        TEXTS.put(key, Map.of("en", en, "pt", pt, "pl", pl));
    }
}
