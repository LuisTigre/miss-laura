package com.tigtech.misslaura.notifications.infrastructure;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GoogleServiceAccountTest {

    @Test
    void readsTheKeyFileAsPastedJson() {
        GoogleServiceAccount account = GoogleServiceAccount.parse(GoogleTestKeys.json("https://oauth2.example/token"));

        assertThat(account.clientEmail()).isEqualTo(GoogleTestKeys.CLIENT_EMAIL);
        assertThat(account.tokenUri()).isEqualTo("https://oauth2.example/token");
        assertThat(account.privateKey().getEncoded()).isEqualTo(GoogleTestKeys.PAIR.getPrivate().getEncoded());
    }

    @Test
    void readsTheKeyFileAsBase64AndDefaultsTheTokenAddress() {
        String encoded = Base64.getEncoder().encodeToString(GoogleTestKeys.json(null).getBytes(StandardCharsets.UTF_8));

        GoogleServiceAccount account = GoogleServiceAccount.parse(encoded);

        assertThat(account.tokenUri()).isEqualTo("https://oauth2.googleapis.com/token");
    }

    @Test
    void anIncompleteOrBrokenKeyFileIsRejectedWithAReadableMessage() {
        assertThatThrownBy(() -> GoogleServiceAccount.parse("{\"client_email\":\"a@b.c\"}")).hasMessageContaining("client_email and private_key");
        assertThatThrownBy(() -> GoogleServiceAccount.parse("{\"client_email\":\"a@b.c\",\"private_key\":\"nope\"}")).hasMessageContaining("private_key");
    }
}
