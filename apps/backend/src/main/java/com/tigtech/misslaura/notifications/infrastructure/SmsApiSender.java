package com.tigtech.misslaura.notifications.infrastructure;

import com.tigtech.misslaura.notifications.domain.DeliveryException;
import com.tigtech.misslaura.notifications.domain.SmsMessage;
import com.tigtech.misslaura.notifications.domain.SmsSender;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.Set;

/** Sends through the SMSAPI.pl HTTP API (https://www.smsapi.pl/docs#2-wysylanie-sms). */
public class SmsApiSender implements SmsSender {

    /** SMSAPI's own "something broke on our side" codes. Every other error code means the request itself is wrong. */
    private static final Set<Integer> TEMPORARY_ERRORS = Set.of(8, 201, 666, 999);

    private final RestClient client;
    private final JsonMapper json = JsonMapper.builder().build();
    private final String senderName;

    public SmsApiSender(RestClient.Builder builder, String baseUrl, String token, String senderName) {
        this.client = builder.baseUrl(baseUrl).defaultHeader("Authorization", "Bearer " + token).build();
        this.senderName = senderName;
    }

    @Override
    public boolean configured() {
        return true;
    }

    @Override
    public void send(SmsMessage message) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("to", message.to().replace("+", ""));
        form.add("message", message.text());
        form.add("format", "json");
        form.add("encoding", "utf-8");
        if (senderName != null && !senderName.isBlank()) {
            form.add("from", senderName);
        }
        String body;
        try {
            body = client.post().uri("/sms.do").contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve()
                    .onStatus(HttpStatusCode::isError, (request, response) -> {
                        int code = response.getStatusCode().value();
                        String detail = new String(response.getBody().readAllBytes());
                        boolean permanent = code >= 400 && code < 500 && code != 429 && code != 408;
                        throw new DeliveryException("SMSAPI answered " + code + ": " + truncate(detail), permanent);
                    })
                    .body(String.class);
        } catch (RestClientException e) {
            throw new DeliveryException("Could not reach SMSAPI: " + e.getMessage(), e);
        }
        checkAnswer(body);
    }

    /** SMSAPI reports most refusals as HTTP 200 with an error code in the body. */
    private void checkAnswer(String body) {
        JsonNode answer;
        try {
            answer = json.readTree(body == null ? "" : body);
        } catch (RuntimeException e) {
            throw new DeliveryException("SMSAPI sent an answer that could not be read: " + truncate(String.valueOf(body)), false);
        }
        if (answer.has("error")) {
            int code = answer.path("error").asInt();
            throw new DeliveryException("SMSAPI error " + code + ": " + answer.path("message").asString(""),
                    !TEMPORARY_ERRORS.contains(code));
        }
    }

    private static String truncate(String s) {
        return s.length() > 300 ? s.substring(0, 300) : s;
    }
}
