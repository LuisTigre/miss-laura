package com.tigtech.misslaura.booking.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ContactDetailsTest {

    @Test
    void normalizesPhoneNumbers() {
        assertThat(ContactDetails.normalizePhone("+48 600-100-200")).isEqualTo("+48600100200");
        assertThat(ContactDetails.normalizePhone("(600) 100 200")).isEqualTo("600100200");
        assertThat(ContactDetails.normalizePhone("  ")).isNull();
        assertThat(ContactDetails.normalizePhone(null)).isNull();
    }

    @Test
    void validatesPhoneNumbers() {
        assertThat(ContactDetails.isValidPhone("+48600100200")).isTrue();
        assertThat(ContactDetails.isValidPhone("600100200")).isTrue();
        assertThat(ContactDetails.isValidPhone("12345")).isFalse();
        assertThat(ContactDetails.isValidPhone("abc")).isFalse();
        assertThat(ContactDetails.isValidPhone(null)).isFalse();
    }

    @Test
    void validatesEmails() {
        assertThat(ContactDetails.isValidEmail("anna@example.com")).isTrue();
        assertThat(ContactDetails.isValidEmail("anna@example")).isFalse();
        assertThat(ContactDetails.isValidEmail("anna example@x.com")).isFalse();
        assertThat(ContactDetails.isValidEmail(null)).isFalse();
    }
}
