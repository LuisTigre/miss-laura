package com.tigtech.misslaura.booking.application;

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
        return rules.forLink(group, link(appointment), appointment.getClient().ruleSet());
    }

    ClientGroupView group(AppointmentEntity appointment) {
        return appointment.getGroupId() == null ? null : groups.find(appointment.getGroupId()).orElse(null);
    }

    BookingLinkView link(AppointmentEntity appointment) {
        return appointment.getBookingLinkId() == null ? null : links.find(appointment.getBookingLinkId()).orElse(null);
    }
}
