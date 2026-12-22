package com.tigtech.misslaura.notifications.infrastructure;

/** The OAuth client from Google Cloud, plus the secret that encrypts the stored refresh tokens. */
public record GoogleOAuthProperties(String clientId, String clientSecret, String encryptionKey, String redirectUri, String authUrl,
                                    String tokenUrl, String revokeUrl, String apiBaseUrl) {

    public boolean configured() {
        return notBlank(clientId) && notBlank(clientSecret) && notBlank(encryptionKey) && notBlank(redirectUri);
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }
}
