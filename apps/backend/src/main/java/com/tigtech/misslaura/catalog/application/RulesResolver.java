package com.tigtech.misslaura.catalog.application;

import com.tigtech.misslaura.catalog.domain.BookingLinkView;
import com.tigtech.misslaura.catalog.domain.BusinessRulesSource;
import com.tigtech.misslaura.catalog.domain.ClientGroupView;
import com.tigtech.misslaura.catalog.domain.EffectiveBookingRules;
import com.tigtech.misslaura.catalog.domain.RuleSet;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Applies {@link EffectiveBookingRules#resolve} with the business defaults. The editors use the "inherited" values to
 * show "Inherited from group: 24 h"; the booking flow uses the effective ones.
 */
@Service
public class RulesResolver {

    private final BusinessRulesSource business;

    public RulesResolver(BusinessRulesSource business) {
        this.business = business;
    }

    @Transactional(readOnly = true)
    public RuleSet businessRules() {
        return business.businessRules();
    }

    /** What a group inherits: the business defaults. */
    @Transactional(readOnly = true)
    public EffectiveBookingRules inheritedByGroup() {
        return EffectiveBookingRules.resolve(business.businessRules(), null, null, null);
    }

    /** What a link inherits: business defaults and its group. */
    @Transactional(readOnly = true)
    public EffectiveBookingRules inheritedByLink(ClientGroupView group) {
        return EffectiveBookingRules.resolve(business.businessRules(), group.rules(), null, null);
    }

    /** What a client inherits from the link or group her booking goes through. */
    @Transactional(readOnly = true)
    public EffectiveBookingRules inheritedByClient(ClientGroupView group, BookingLinkView link) {
        return EffectiveBookingRules.resolve(business.businessRules(), group == null ? null : group.rules(),
                link == null ? null : link.rules(), null);
    }

    /** The rules for a link; {@code client} is null for an anonymous visitor. */
    @Transactional(readOnly = true)
    public EffectiveBookingRules forLink(ClientGroupView group, BookingLinkView link, RuleSet client) {
        return EffectiveBookingRules.resolve(business.businessRules(), group.rules(), link == null ? null : link.rules(), client);
    }
}
