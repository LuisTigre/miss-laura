package com.tigtech.misslaura.booking.api;

import com.tigtech.misslaura.booking.application.ClientDirectoryService;
import com.tigtech.misslaura.booking.domain.ConsentSource;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** One line of the Clients page: the client, her group, what she has had and when she was last here. */
public record ClientRowResponse(UUID id, String fullName, String phone, String email, String instagram, UUID groupId, String groupName,
                                boolean bookingBlocked, boolean marketingConsent, Instant marketingConsentAt,
                                ConsentSource marketingConsentSource, List<ServiceDoneBody> servicesDone, int visits, Instant lastVisit,
                                long points) {

    public record ServiceDoneBody(UUID serviceId, String name, int times) {
    }

    static ClientRowResponse from(ClientDirectoryService.Row r) {
        var c = r.client();
        return new ClientRowResponse(c.id(), c.fullName(), c.phone(), c.email(), c.instagram(), c.groupId(), r.groupName(),
                c.bookingBlocked(), c.marketingConsent(), c.marketingConsentAt(), c.marketingConsentSource(),
                r.servicesDone().stream().map(d -> new ServiceDoneBody(d.serviceId(), d.name(), d.times())).toList(),
                r.visits(), r.lastVisit(), r.points());
    }
}
