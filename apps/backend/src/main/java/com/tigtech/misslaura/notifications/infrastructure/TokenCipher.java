package com.tigtech.misslaura.notifications.infrastructure;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Encrypts Google refresh tokens before they are stored (AES-256-GCM with a random nonce), and signs the short-lived
 * OAuth "state" (HMAC-SHA256 with a key derived from the same secret). The secret is 32 random bytes in base64.
 */
public class TokenCipher {

    private static final String PREFIX = "v1:";
    private static final int NONCE_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final SecretKeySpec aesKey;
    private final SecretKeySpec macKey;
    private final SecureRandom random = new SecureRandom();

    public TokenCipher(byte[] secret) {
        if (secret.length != 32) {
            throw new IllegalArgumentException("GOOGLE_TOKEN_ENCRYPTION_KEY must be 32 bytes in base64 (openssl rand -base64 32).");
        }
        this.aesKey = new SecretKeySpec(secret, "AES");
        this.macKey = new SecretKeySpec(hmac(new SecretKeySpec(secret, "HmacSHA256"), "oauth-state".getBytes(StandardCharsets.UTF_8)), "HmacSHA256");
    }

    public static TokenCipher fromBase64(String secret) {
        try {
            return new TokenCipher(Base64.getDecoder().decode(secret.trim()));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("GOOGLE_TOKEN_ENCRYPTION_KEY must be 32 bytes in base64 (openssl rand -base64 32).", e);
        }
    }

    public String encrypt(String plain) {
        try {
            byte[] nonce = new byte[NONCE_BYTES];
            random.nextBytes(nonce);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, aesKey, new GCMParameterSpec(TAG_BITS, nonce));
            byte[] sealed = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            return PREFIX + Base64.getEncoder().encodeToString(ByteBuffer.allocate(nonce.length + sealed.length).put(nonce).put(sealed).array());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Could not encrypt the token.", e);
        }
    }

    /** Throws when the text was not made with this key (for example after the key was changed). */
    public String decrypt(String stored) {
        if (stored == null || !stored.startsWith(PREFIX)) {
            throw new IllegalArgumentException("The stored token is not in a known format.");
        }
        try {
            byte[] all = Base64.getDecoder().decode(stored.substring(PREFIX.length()));
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, aesKey, new GCMParameterSpec(TAG_BITS, all, 0, NONCE_BYTES));
            return new String(cipher.doFinal(all, NONCE_BYTES, all.length - NONCE_BYTES), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalArgumentException("The stored token could not be decrypted with the current key.", e);
        }
    }

    public String sign(String payload) {
        return payload + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(hmac(macKey, payload.getBytes(StandardCharsets.UTF_8)));
    }

    /** The payload when the signature is right, else null. */
    public String verify(String signed) {
        if (signed == null) {
            return null;
        }
        int dot = signed.lastIndexOf('.');
        if (dot <= 0) {
            return null;
        }
        String payload = signed.substring(0, dot);
        byte[] expected = Base64.getUrlEncoder().withoutPadding().encodeToString(hmac(macKey, payload.getBytes(StandardCharsets.UTF_8)))
                .getBytes(StandardCharsets.US_ASCII);
        return MessageDigest.isEqual(expected, signed.substring(dot + 1).getBytes(StandardCharsets.US_ASCII)) ? payload : null;
    }

    private static byte[] hmac(SecretKeySpec key, byte[] data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(key);
            return mac.doFinal(data);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
