package com.tigtech.misslaura.booking.application;

import com.tigtech.misslaura.booking.domain.AppointmentSource;
import com.tigtech.misslaura.booking.domain.ClientIdentity;
import com.tigtech.misslaura.booking.infrastructure.AppointmentEntity;
import com.tigtech.misslaura.catalog.application.BookingLinkService;
import com.tigtech.misslaura.catalog.application.ClientGroupService;
import com.tigtech.misslaura.catalog.application.RulesResolver;
import com.tigtech.misslaura.catalog.domain.BookingLinkView;
import com.tigtech.misslaura.catalog.domain.ClientGroupView;
import com.tigtech.misslaura.catalog.domain.EffectiveBookingRules;
import org.springframework.stereotype.Component;

/** The rules in force for a booking that exists: its group, the link it came through and the client's own, over the business defaults. */
@Component
class AppointmentRules {

    private final ClientGroupService groups;
    private final BookingLinkService links;
    private final RulesResolver rules;

    AppointmentRules(ClientGroupService groups, BookingLinkService links, RulesResolver rules) {
        this.groups = groups;
        this.links = links;
        this.rules = rules;
    }

    EffectiveBookingRules of(AppointmentEntity appointment) {
        ClientGroupView group = group(appointment);
        if (group == null) {
            return rules.inheritedByGroup();
        }
        BookingLinkView link = link(appointment);
        return rules.forLink(group, link, appliesClientRules(appointment, link) ? appointment.getClient().ruleSet() : null);
    }

    /** Her own rules govern only a booking she made through her personal link or the owner made for her. */
    static boolean appliesClientRules(AppointmentEntity appointment, BookingLinkView link) {
        ClientIdentity identity = appointment.getSource() == AppointmentSource.OWNER ? ClientIdentity.OWNER_BOOKING
                : link != null && link.isPersonal() ? ClientIdentity.PERSONAL_LINK : ClientIdentity.CONTACT_MATCH;
        return identity.appliesClientRules();
    }

    ClientGroupView group(AppointmentEntity appointment) {
        return appointment.getGroupId() == null ? null : groups.find(appointment.getGroupId()).orElse(null);
    }

    BookingLinkView link(AppointmentEntity appointment) {
        return appointment.getBookingLinkId() == null ? null : links.find(appointment.getBookingLinkId()).orElse(null);
    }
}
