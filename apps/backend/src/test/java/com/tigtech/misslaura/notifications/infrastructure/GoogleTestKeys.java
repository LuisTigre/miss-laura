package com.tigtech.misslaura.notifications.infrastructure;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

/** A throwaway service account key file for tests. */
final class GoogleTestKeys {

    static final KeyPair PAIR = generate();
    static final String CLIENT_EMAIL = "sync@miss-laura.iam.gserviceaccount.com";

    private GoogleTestKeys() {
    }

    private static KeyPair generate() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    static String json(String tokenUri) {
        String pem = "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII)).encodeToString(PAIR.getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----\n";
        String tokenField = tokenUri == null ? "" : ",\"token_uri\":\"" + tokenUri + "\"";
        return "{\"type\":\"service_account\",\"client_email\":\"" + CLIENT_EMAIL + "\",\"private_key\":\"" + pem.replace("\n", "\\n") + "\"" + tokenField + "}";
    }
}
