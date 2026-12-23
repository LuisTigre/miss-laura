package com.tigtech.misslaura.identity.infrastructure;

import com.tigtech.misslaura.identity.application.AuthAccounts;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

/** Supabase Auth's admin API. The secret key never leaves the server. */
@Component
class SupabaseAuthAccounts implements AuthAccounts {

    private final RestClient client;
    private final String key;

    SupabaseAuthAccounts(@Value("${app.supabase.url}") String supabaseUrl, @Value("${app.storage.secret-key:}") String secretKey) {
        String base = supabaseUrl.endsWith("/") ? supabaseUrl.substring(0, supabaseUrl.length() - 1) : supabaseUrl;
        // Its own builder: the app does not define a shared RestClient.Builder outside tests.
        this.client = RestClient.builder().baseUrl(base + "/auth/v1").build();
        this.key = secretKey == null ? "" : secretKey.trim();
    }

    @Override
    public boolean configured() {
        return !key.isEmpty();
    }

    @Override
    public UUID createConfirmedAccount(String email, String password) {
        try {
            JsonNode user = client.post().uri("/admin/users").headers(auth()).contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("email", email, "password", password, "email_confirm", true))
                    .retrieve().body(JsonNode.class);
            return UUID.fromString(user.path("id").asString(""));
        } catch (HttpClientErrorException e) {
            String body = e.getResponseBodyAsString();
            if (e.getStatusCode().value() == 422 && (body.contains("email_exists") || body.contains("already"))) {
                throw new AccountExistsException();
            }
            throw e;
        }
    }

    @Override
    public Optional<String> passwordResetCode(String email) {
        try {
            JsonNode link = client.post().uri("/admin/generate_link").headers(auth()).contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("type", "recovery", "email", email))
                    .retrieve().body(JsonNode.class);
            String hashed = link == null ? "" : link.path("hashed_token").asString("");
            if (hashed.isEmpty() && link != null) {
                hashed = link.path("properties").path("hashed_token").asString("");
            }
            return hashed.isEmpty() ? Optional.empty() : Optional.of(hashed);
        } catch (HttpClientErrorException.NotFound | HttpClientErrorException.UnprocessableEntity e) {
            return Optional.empty();
        }
    }

    /** New secret keys (sb_secret_...) go in the apikey header only; the old service_role JWT also as a bearer token. */
    private Consumer<HttpHeaders> auth() {
        return h -> {
            h.set("apikey", key);
            if (key.startsWith("eyJ")) {
                h.setBearerAuth(key);
            }
        };
    }
}
