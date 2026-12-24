package com.tigtech.misslaura.booking.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ClientIdentityTest {

    @Test
    void onlyAPersonalLinkAndAnOwnerBookingIdentifyTheClientForCertain() {
        assertThat(ClientIdentity.PERSONAL_LINK.appliesClientRules()).isTrue();
        assertThat(ClientIdentity.OWNER_BOOKING.appliesClientRules()).isTrue();
        assertThat(ClientIdentity.CONTACT_MATCH.appliesClientRules()).isFalse();
    }
}
