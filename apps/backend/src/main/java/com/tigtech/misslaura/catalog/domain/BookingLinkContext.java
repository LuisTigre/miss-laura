package com.tigtech.misslaura.catalog.domain;

import java.util.List;

/** A usable link with its group and the services it offers (with the group's prices). */
public record BookingLinkContext(BookingLinkView link, ClientGroupView group, List<OfferedService> services) {

    public OfferedService offered(java.util.UUID serviceId) {
        return services.stream().filter(o -> o.service().id().equals(serviceId)).findFirst().orElse(null);
    }
}
