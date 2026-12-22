package com.tigtech.misslaura.notifications.infrastructure;

import com.tigtech.misslaura.notifications.domain.CalendarEvent;
import com.tigtech.misslaura.notifications.domain.CalendarGateway;
import com.tigtech.misslaura.notifications.domain.DeliveryException;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.Signature;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Talks to the Google Calendar API. Either as the server's service account (the owner shares her calendar with the
 * account's address; the access token is requested with a signed JWT, RS256, done with the JDK), or with an access
 * token from the owner's own Google connection ({@link AccessTokenSource}).
 */
public class GoogleCalendarGateway implements CalendarGateway {

    static final String SCOPE = "https://www.googleapis.com/auth/calendar.events https://www.googleapis.com/auth/calendar.readonly";
    private static final long EXPIRY_MARGIN_SECONDS = 60;

    /** Where access tokens come from when the owner connected their own Google account. */
    public interface AccessTokenSource {
        String token();

        /** Called when Google answers 401, so the next call gets a fresh token. */
        void invalidate();
    }

    private final GoogleServiceAccount account;
    private final AccessTokenSource tokenSource;
    private final String calendarId;
    private final RestClient api;
    private final RestClient tokens;
    private final Clock clock;
    private final JsonMapper json = JsonMapper.builder().build();

    private String accessToken;
    private Instant accessTokenExpiresAt = Instant.EPOCH;

    public GoogleCalendarGateway(RestClient.Builder builder, String apiBaseUrl, GoogleServiceAccount account, String calendarId, Clock clock) {
        this.account = account;
        this.tokenSource = null;
        this.calendarId = calendarId;
        this.clock = clock;
        this.api = builder.clone().baseUrl(apiBaseUrl).build();
        this.tokens = builder.clone().build();
    }

    public GoogleCalendarGateway(RestClient.Builder builder, String apiBaseUrl, String calendarId, AccessTokenSource tokenSource) {
        this.account = null;
        this.tokenSource = tokenSource;
        this.calendarId = calendarId;
        this.clock = Clock.systemUTC();
        this.api = builder.clone().baseUrl(apiBaseUrl).build();
        this.tokens = builder.clone().build();
    }

    @Override
    public boolean configured() {
        return true;
    }

    @Override
    public String serviceAccountEmail() {
        return account == null ? null : account.clientEmail();
    }

    @Override
    public String calendarId() {
        return calendarId;
    }

    @Override
    public String upsert(String existingEventId, CalendarEvent event) {
        Map<String, Object> body = body(event);
        if (existingEventId != null) {
            Answer updated = send("update", () -> api.patch().uri("/calendar/v3/calendars/{cal}/events/{id}", calendarId, existingEventId)
                    .headers(h -> h.setBearerAuth(token())).contentType(MediaType.APPLICATION_JSON).body(body));
            if (!updated.gone()) {
                return updated.json().path("id").asString(existingEventId);
            }
        }
        Answer created = send("create", () -> api.post().uri("/calendar/v3/calendars/{cal}/events", calendarId)
                .headers(h -> h.setBearerAuth(token())).contentType(MediaType.APPLICATION_JSON).body(body));
        String id = created.json().path("id").asString("");
        if (id.isBlank()) {
            throw new DeliveryException("Google Calendar did not return an event id.", false);
        }
        return id;
    }

    @Override
    public void delete(String eventId) {
        send("delete", () -> api.delete().uri("/calendar/v3/calendars/{cal}/events/{id}", calendarId, eventId)
                .headers(h -> h.setBearerAuth(token())));
    }

    @Override
    public String check() {
        Answer calendar = send("read", () -> api.get().uri("/calendar/v3/calendars/{cal}", calendarId).headers(h -> h.setBearerAuth(token())));
        if (calendar.gone()) {
            throw new DeliveryException("Google Calendar could not find calendar " + calendarId + "." + shareHint(), true);
        }
        return calendar.json().path("summary").asString(calendarId);
    }

    private interface Request {
        RestClient.RequestHeadersSpec<?> build();
    }

    private record Answer(int status, String body, JsonMapper mapper) {

        /** "Not there" is an answer, not a failure, for the callers that expect it. */
        boolean gone() {
            return status == 404 || status == 410;
        }

        JsonNode json() {
            return body == null || body.isBlank() ? mapper.createObjectNode() : mapper.readTree(body);
        }
    }

    private Answer send(String action, Request request) {
        Answer answer;
        try {
            answer = request.build().exchange((req, response) ->
                    new Answer(response.getStatusCode().value(), new String(response.getBody().readAllBytes(), StandardCharsets.UTF_8), json));
        } catch (RestClientException e) {
            throw new DeliveryException("Could not reach Google Calendar: " + e.getMessage(), e);
        }
        int code = answer.status();
        if (code < 400 || answer.gone()) {
            return answer;
        }
        if (code == 401) {
            invalidateToken();
        }
        boolean permanent = code < 500 && code != 429 && code != 408 && code != 401;
        String hint = code == 403 ? (account == null ? " Check that the connected Google account can make changes to this calendar." : shareHint()) : "";
        throw new DeliveryException("Google Calendar " + action + " answered " + code + ": " + truncate(answer.body()) + hint, permanent);
    }

    private Map<String, Object> body(CalendarEvent event) {
        ZoneId zone = event.zone();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("summary", event.summary());
        body.put("description", event.description());
        body.put("start", Map.of("dateTime", DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(event.startAt().atZone(zone)), "timeZone", zone.getId()));
        body.put("end", Map.of("dateTime", DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(event.endAt().atZone(zone)), "timeZone", zone.getId()));
        body.put("extendedProperties", Map.of("private", Map.of("appointmentId", event.appointmentId().toString())));
        return body;
    }

    private String shareHint() {
        return account == null ? "" : " Share it with " + account.clientEmail() + " and allow it to make changes to events.";
    }

    private String token() {
        return tokenSource != null ? tokenSource.token() : serviceAccountToken();
    }

    private synchronized String serviceAccountToken() {
        Instant now = clock.instant();
        if (accessToken != null && accessTokenExpiresAt.minusSeconds(EXPIRY_MARGIN_SECONDS).isAfter(now)) {
            return accessToken;
        }
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "urn:ietf:params:oauth:grant-type:jwt-bearer");
        form.add("assertion", assertion(now));
        try {
            String body = tokens.post().uri(account.tokenUri()).contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve()
                    .onStatus(HttpStatusCode::isError, (req, response) -> {
                        int code = response.getStatusCode().value();
                        String detail = new String(response.getBody().readAllBytes(), StandardCharsets.UTF_8);
                        boolean permanent = code >= 400 && code < 500 && code != 429 && code != 408;
                        throw new DeliveryException("Google refused the service account (" + code + "): " + truncate(detail), permanent);
                    })
                    .body(String.class);
            JsonNode answer = json.readTree(body == null ? "" : body);
            String token = answer.path("access_token").asString("");
            if (token.isBlank()) {
                throw new DeliveryException("Google did not return an access token.", false);
            }
            accessToken = token;
            accessTokenExpiresAt = now.plusSeconds(answer.path("expires_in").asLong(3600));
            return token;
        } catch (RestClientException e) {
            throw new DeliveryException("Could not reach Google to sign in: " + e.getMessage(), e);
        }
    }

    private synchronized void invalidateToken() {
        if (tokenSource != null) {
            tokenSource.invalidate();
        }
        accessToken = null;
        accessTokenExpiresAt = Instant.EPOCH;
    }

    String assertion(Instant now) {
        Map<String, Object> header = Map.of("alg", "RS256", "typ", "JWT");
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("iss", account.clientEmail());
        claims.put("scope", SCOPE);
        claims.put("aud", account.tokenUri());
        claims.put("iat", now.getEpochSecond());
        claims.put("exp", now.getEpochSecond() + 3600);
        String signingInput = base64Url(json.writeValueAsBytes(header)) + "." + base64Url(json.writeValueAsBytes(claims));
        try {
            Signature signature = Signature.getInstance("SHA256withRSA");
            signature.initSign(account.privateKey());
            signature.update(signingInput.getBytes(StandardCharsets.US_ASCII));
            return signingInput + "." + base64Url(signature.sign());
        } catch (GeneralSecurityException e) {
            throw new DeliveryException("The service account key could not sign the request: " + e.getMessage(), true);
        }
    }

    private static String base64Url(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String truncate(String s) {
        return s.length() > 300 ? s.substring(0, 300) : s;
    }
}
