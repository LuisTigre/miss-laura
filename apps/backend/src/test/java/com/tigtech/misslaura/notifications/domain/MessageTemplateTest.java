package com.tigtech.misslaura.notifications.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MessageTemplateTest {

    @Test
    void fillsTheFourPlaceholders() {
        assertThat(MessageTemplate.render("Hi {firstName}! {linkName} on {date} at {time}.", "Anna", "Tuesday, 5 January 2027", "10:00",
                "Afro Braids with Miss Laura")).isEqualTo("Hi Anna! Afro Braids with Miss Laura on Tuesday, 5 January 2027 at 10:00.");
    }

    @Test
    void unknownPlaceholdersAreLeftAsWritten() {
        assertThat(MessageTemplate.render("Hello {name} {firstName}", "Anna", "d", "t", "l")).isEqualTo("Hello {name} Anna");
    }

    @Test
    void aValueThatLooksLikeAPlaceholderIsNotExpandedAgain() {
        assertThat(MessageTemplate.render("Hi {firstName} at {time}", "{time}", "d", "10:00", "l")).isEqualTo("Hi {time} at 10:00");
    }

    @Test
    void aMissingTemplateIsEmpty() {
        assertThat(MessageTemplate.render(null, "a", "b", "c", "d")).isEmpty();
    }
}
