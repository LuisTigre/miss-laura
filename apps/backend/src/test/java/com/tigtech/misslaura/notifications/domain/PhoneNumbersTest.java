package com.tigtech.misslaura.notifications.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PhoneNumbersTest {

    @Test
    void aPolishNumberGetsTheCountryCode() {
        assertThat(PhoneNumbers.normalize("511 222 333")).isEqualTo("+48511222333");
        assertThat(PhoneNumbers.normalize("511-222-333")).isEqualTo("+48511222333");
        assertThat(PhoneNumbers.normalize("0511222333")).isEqualTo("+48511222333");
    }

    @Test
    void internationalNumbersAreKept() {
        assertThat(PhoneNumbers.normalize("+48 511 222 333")).isEqualTo("+48511222333");
        assertThat(PhoneNumbers.normalize("0048511222333")).isEqualTo("+48511222333");
        assertThat(PhoneNumbers.normalize("+44 (0)7700 900123")).isEqualTo("+4407700900123");
    }

    @Test
    void thingsThatAreNotNumbersAreRejected() {
        assertThat(PhoneNumbers.normalize(null)).isNull();
        assertThat(PhoneNumbers.normalize("  ")).isNull();
        assertThat(PhoneNumbers.normalize("call me")).isNull();
        assertThat(PhoneNumbers.normalize("12345")).isNull();
        assertThat(PhoneNumbers.normalize("+1234")).isNull();
        assertThat(PhoneNumbers.normalize("+12345678901234567890")).isNull();
    }
}
