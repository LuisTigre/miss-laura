package com.tigtech.misslaura.notifications.infrastructure;

import com.tigtech.misslaura.notifications.domain.DeliveryException;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;

/**
 * Google's OAuth for a web app: the owner is sent to Google's consent page, Google sends a code back to our callback,
 * and the code is exchanged for a refresh token that lets the server write to the owner's calendar later on.
 */
public class GoogleOAuthClient {

    public static final String CALENDAR_SCOPE = "https://www.googleapis.com/auth/calendar.events";
    public static final String CALENDAR_LIST_SCOPE = "https://www.googleapis.com/auth/calendar.calendarlist.readonly";
    static final String SCOPES = "openid email " + CALENDAR_SCOPE + " " + CALENDAR_LIST_SCOPE;

    /** What the code exchange gives back. {@code grantedScopes} lets us see whether the owner unticked the calendar box. */
    public record Grant(String refreshToken, String accessToken, long expiresInSeconds, String email, List<String> grantedScopes) {
    }

    public record AccessToken(String token, long expiresInSeconds) {
    }

    public record GoogleCalendar(String id, String name, boolean primary) {
    }

    /** Google no longer accepts the refresh token: it was revoked, or it expired (after 7 days while the app is in Testing). */
    public static class RevokedException extends DeliveryException {
        public RevokedException(String message) {
            super(message, true);
        }
    }

    private final GoogleOAuthProperties properties;
    private final RestClient http;
    private final JsonMapper json = JsonMapper.builder().build();

    public GoogleOAuthClient(RestClient.Builder builder, GoogleOAuthProperties properties) {
        this.properties = properties;
        this.http = builder.clone().build();
    }

    public String authorizationUrl(String state, String loginHint) {
        UriComponentsBuilder url = UriComponentsBuilder.fromUriString(properties.authUrl())
                .queryParam("client_id", properties.clientId())
                .queryParam("redirect_uri", properties.redirectUri())
                .queryParam("response_type", "code")
                .queryParam("scope", SCOPES)
                .queryParam("access_type", "offline")
                .queryParam("prompt", "consent")
                .queryParam("include_granted_scopes", "true")
                .queryParam("state", state);
        if (loginHint != null && !loginHint.isBlank()) {
            url.queryParam("login_hint", loginHint);
        }
        return url.encode().build().toUriString();
    }

    public Grant exchange(String code) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("code", code);
        form.add("client_id", properties.clientId());
        form.add("client_secret", properties.clientSecret());
        form.add("redirect_uri", properties.redirectUri());
        JsonNode answer = tokenRequest(form, "exchange the sign-in code");
        String refresh = answer.path("refresh_token").asString("");
        if (refresh.isBlank()) {
            throw new DeliveryException("Google did not give a lasting permission. Remove Miss Laura from your Google account's third-party access, then connect again.", true);
        }
        List<String> scopes = new ArrayList<>(Arrays.asList(answer.path("scope").asString("").split(" ")));
        return new Grant(refresh, answer.path("access_token").asString(""), answer.path("expires_in").asLong(3600),
                emailFrom(answer.path("id_token").asString("")), scopes);
    }

    public AccessToken refresh(String refreshToken) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "refresh_token");
        form.add("refresh_token", refreshToken);
        form.add("client_id", properties.clientId());
        form.add("client_secret", properties.clientSecret());
        JsonNode answer = tokenRequest(form, "renew the calendar permission");
        String token = answer.path("access_token").asString("");
        if (token.isBlank()) {
            throw new DeliveryException("Google did not return an access token.", false);
        }
        return new AccessToken(token, answer.path("expires_in").asLong(3600));
    }

    /** Best effort: the connection is forgotten on our side whatever Google answers. */
    public void revoke(String token) {
        try {
            MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("token", token);
            http.post().uri(properties.revokeUrl()).contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form)
                    .exchange((req, res) -> res.getStatusCode().value());
        } catch (RestClientException ignored) {
            // Nothing to do: the owner can also remove the access in their Google account.
        }
    }

    /** The calendars the owner can add events to. */
    public List<GoogleCalendar> calendars(String accessToken) {
        String body = call(() -> http.get().uri(properties.apiBaseUrl() + "/calendar/v3/users/me/calendarList?minAccessRole=writer")
                .headers(h -> h.setBearerAuth(accessToken)), "list your calendars");
        List<GoogleCalendar> list = new ArrayList<>();
        for (JsonNode item : json.readTree(body).path("items")) {
            String id = item.path("id").asString("");
            if (!id.isBlank()) {
                String name = item.path("summaryOverride").asString(item.path("summary").asString(id));
                list.add(new GoogleCalendar(id, name.isBlank() ? id : name, item.path("primary").asBoolean(false)));
            }
        }
        return list;
    }

    private interface Request {
        RestClient.RequestHeadersSpec<?> build();
    }

    private record Answer(int status, String body) {
    }

    private String call(Request request, String action) {
        Answer answer;
        try {
            answer = request.build().exchange((req, res) -> new Answer(res.getStatusCode().value(),
                    new String(res.getBody().readAllBytes(), StandardCharsets.UTF_8)));
        } catch (RestClientException e) {
            throw new DeliveryException("Could not reach Google to " + action + ": " + e.getMessage(), e);
        }
        if (answer.status() >= 400) {
            boolean permanent = answer.status() < 500 && answer.status() != 429 && answer.status() != 408;
            throw new DeliveryException("Google could not " + action + " (" + answer.status() + "): " + truncate(answer.body()), permanent);
        }
        return answer.body();
    }

    private JsonNode tokenRequest(MultiValueMap<String, String> form, String action) {
        Answer answer;
        try {
            answer = http.post().uri(properties.tokenUrl()).contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form)
                    .exchange((req, res) -> new Answer(res.getStatusCode().value(), new String(res.getBody().readAllBytes(), StandardCharsets.UTF_8)));
        } catch (RestClientException e) {
            throw new DeliveryException("Could not reach Google to " + action + ": " + e.getMessage(), e);
        }
        JsonNode body = answer.body() == null || answer.body().isBlank() ? json.createObjectNode() : json.readTree(answer.body());
        if (answer.status() >= 400) {
            if ("invalid_grant".equals(body.path("error").asString(""))) {
                throw new RevokedException("Google no longer accepts the calendar permission. Connect Google Calendar again in Settings › Notifications.");
            }
            boolean permanent = answer.status() < 500 && answer.status() != 429 && answer.status() != 408;
            throw new DeliveryException("Google could not " + action + " (" + answer.status() + "): " + body.path("error").asString(truncate(answer.body())), permanent);
        }
        return body;
    }

    /**
     * The email in the ID token. It came straight from Google's token endpoint over TLS, so the payload is read without
     * checking its signature, as OpenID Connect allows for this case.
     */
    private String emailFrom(String idToken) {
        String[] parts = idToken.split("\\.");
        if (parts.length < 2) {
            return "";
        }
        try {
            JsonNode claims = json.readTree(new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8));
            return claims.path("email").asString("");
        } catch (RuntimeException e) {
            return "";
        }
    }

    private static String truncate(String s) {
        return s == null ? "" : s.length() > 300 ? s.substring(0, 300) : s;
    }
}
