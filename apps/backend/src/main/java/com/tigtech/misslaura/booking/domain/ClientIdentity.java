package com.tigtech.misslaura.booking.domain;

/**
 * How a booking came to be attached to a client record. Only an identity that cannot be faked lets her own rules,
 * prices and deposits apply: a phone number or email typed on a group link proves nothing about who is typing.
 */
public enum ClientIdentity {
    /** She opened her own personal link. */
    PERSONAL_LINK(true),
    /** The owner chose her when booking. */
    OWNER_BOOKING(true),
    /** Her phone or email, typed on a group link, matched her record: the booking is attached, nothing more. */
    CONTACT_MATCH(false);

    private final boolean appliesClientRules;

    ClientIdentity(boolean appliesClientRules) {
        this.appliesClientRules = appliesClientRules;
    }

    public boolean appliesClientRules() {
        return appliesClientRules;
    }
}
