package com.tigtech.misslaura.notifications.infrastructure;

import com.tigtech.misslaura.notifications.domain.DeliveryException;
import com.tigtech.misslaura.notifications.domain.EmailMessage;
import com.tigtech.misslaura.notifications.domain.EmailSender;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Sends through the Resend HTTP API (https://resend.com/docs/api-reference/emails/send-email). */
public class ResendEmailSender implements EmailSender {

    private final RestClient client;
    private final String from;
    private final Supplier<String> senderName;

    public ResendEmailSender(RestClient.Builder builder, String baseUrl, String apiKey, String from) {
        this(builder, baseUrl, apiKey, from, () -> null);
    }

    /**
     * @param senderName the name shown as the sender (the business the message is for), or null for the name in
     *                   {@code from}. The address always stays the platform's own, which Resend has verified.
     */
    public ResendEmailSender(RestClient.Builder builder, String baseUrl, String apiKey, String from, Supplier<String> senderName) {
        this.client = builder.baseUrl(baseUrl).defaultHeader("Authorization", "Bearer " + apiKey).build();
        this.from = from;
        this.senderName = senderName;
    }

    /** "Business name <address of MAIL_FROM>", or MAIL_FROM as it is when there is no business name. */
    static String fromWithName(String from, String name) {
        String clean = name == null ? "" : name.replaceAll("[<>\"\\\\,;\r\n]", " ").replaceAll("\\s+", " ").trim();
        if (clean.isEmpty()) {
            return from;
        }
        int open = from.indexOf('<');
        int close = from.indexOf('>', open + 1);
        String address = open >= 0 && close > open ? from.substring(open + 1, close).trim() : from.trim();
        return clean + " <" + address + ">";
    }

    @Override
    public boolean configured() {
        return true;
    }

    @Override
    public void send(EmailMessage message) {
        Map<String, Object> body = new LinkedHashMap<>();
        String name;
        try {
            name = senderName.get();
        } catch (RuntimeException e) {
            name = null;
        }
        body.put("from", fromWithName(from, name));
        body.put("to", List.of(message.to()));
        body.put("subject", message.subject());
        body.put("html", message.html());
        body.put("text", message.text());
        if (message.replyTo() != null) {
            body.put("reply_to", message.replyTo());
        }
        try {
            client.post().uri("/emails").contentType(MediaType.APPLICATION_JSON).body(body).retrieve()
                    .onStatus(HttpStatusCode::isError, (request, response) -> {
                        int code = response.getStatusCode().value();
                        String detail = new String(response.getBody().readAllBytes());
                        boolean permanent = code >= 400 && code < 500 && code != 429 && code != 408;
                        throw new DeliveryException("Resend answered " + code + ": " + truncate(detail), permanent);
                    })
                    .toBodilessEntity();
        } catch (RestClientException e) {
            throw new DeliveryException("Could not reach Resend: " + e.getMessage(), e);
        }
    }

    private static String truncate(String s) {
        return s.length() > 300 ? s.substring(0, 300) : s;
    }
}
