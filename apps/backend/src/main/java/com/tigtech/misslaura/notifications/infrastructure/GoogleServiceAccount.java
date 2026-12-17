package com.tigtech.misslaura.notifications.infrastructure;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Base64;

/** The key file Google gives for a service account. It can be pasted as JSON or as base64 of the JSON. */
public record GoogleServiceAccount(String clientEmail, PrivateKey privateKey, String tokenUri) {

    private static final String DEFAULT_TOKEN_URI = "https://oauth2.googleapis.com/token";

    public static GoogleServiceAccount parse(String raw) {
        String text = raw.trim();
        if (!text.startsWith("{")) {
            text = new String(Base64.getMimeDecoder().decode(text), StandardCharsets.UTF_8).trim();
        }
        JsonNode json = JsonMapper.builder().build().readTree(text);
        String email = json.path("client_email").asString("");
        String pem = json.path("private_key").asString("");
        if (email.isBlank() || pem.isBlank()) {
            throw new IllegalArgumentException("The service account JSON needs client_email and private_key.");
        }
        String tokenUri = json.path("token_uri").asString(DEFAULT_TOKEN_URI);
        return new GoogleServiceAccount(email, privateKey(pem), tokenUri.isBlank() ? DEFAULT_TOKEN_URI : tokenUri);
    }

    private static PrivateKey privateKey(String pem) {
        String body = pem.replaceAll("-----(BEGIN|END) [A-Z ]*PRIVATE KEY-----", "").replaceAll("\\s", "");
        try {
            return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(body)));
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalArgumentException("The private_key in the service account JSON could not be read.", e);
        }
    }
}
