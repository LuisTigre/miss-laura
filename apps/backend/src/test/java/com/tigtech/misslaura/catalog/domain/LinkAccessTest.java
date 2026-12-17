package com.tigtech.misslaura.catalog.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class LinkAccessTest {

    private static final Instant NOW = Instant.parse("2027-01-04T08:00:00Z");

    @Test
    void anActiveLinkWithNoLimitsIsUsable() {
        var access = new LinkAccess(true, null, null, null, 0);

        assertThat(access.isUsable(NOW)).isTrue();
        assertThat(access.status(NOW)).isEqualTo(LinkStatus.ACTIVE);
    }

    @Test
    void aRevokedLinkIsNotUsable() {
        var access = new LinkAccess(true, null, NOW.minusSeconds(1), null, 0);

        assertThat(access.isUsable(NOW)).isFalse();
        assertThat(access.status(NOW)).isEqualTo(LinkStatus.REVOKED);
    }

    @Test
    void anInactiveLinkIsNotUsable() {
        assertThat(new LinkAccess(false, null, null, null, 0).status(NOW)).isEqualTo(LinkStatus.INACTIVE);
    }

    @Test
    void aLinkStopsWorkingAtItsExpiry() {
        var access = new LinkAccess(true, NOW, null, null, 0);

        assertThat(access.status(NOW.minusSeconds(1))).isEqualTo(LinkStatus.ACTIVE);
        assertThat(access.status(NOW)).isEqualTo(LinkStatus.EXPIRED);
    }

    @Test
    void aLinkIsUsedUpAfterItsLastAllowedBooking() {
        var access = new LinkAccess(true, null, null, 1, 1);

        assertThat(access.isUsable(NOW)).isFalse();
        assertThat(access.status(NOW)).isEqualTo(LinkStatus.USED_UP);
        assertThat(new LinkAccess(true, null, null, 2, 1).isUsable(NOW)).isTrue();
    }

    @Test
    void revokedWinsOverEveryOtherReason() {
        var access = new LinkAccess(false, NOW.minusSeconds(10), NOW.minusSeconds(5), 1, 1);

        assertThat(access.status(NOW)).isEqualTo(LinkStatus.REVOKED);
    }
}
