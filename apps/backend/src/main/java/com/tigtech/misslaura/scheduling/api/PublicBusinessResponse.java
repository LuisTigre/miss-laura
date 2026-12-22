package com.tigtech.misslaura.scheduling.api;

import com.tigtech.misslaura.identity.domain.TenantView;
import com.tigtech.misslaura.scheduling.domain.BusinessProfile;
import com.tigtech.misslaura.scheduling.domain.BusinessSettings;

public record PublicBusinessResponse(
        String name,
        String intro,
        String contactPhone,
        String instagramHandle,
        String timeZone,
        int maxAdvanceDays,
        int cancellationNoticeHours,
        /* The business's own address (/slug), and whether it is the first one, which also answers /book. */
        String slug,
        boolean legacy,
        String logoUrl,
        String coverUrl,
        String brandColor,
        String whatsapp,
        String address
) {

    static PublicBusinessResponse from(BusinessSettings s, BusinessProfile p, TenantView tenant) {
        return new PublicBusinessResponse(s.businessName(), s.bookingIntro(), s.contactPhone(), s.instagramHandle(),
                s.timeZone(), s.maxAdvanceDays(), s.cancellationNoticeHours(), tenant == null ? null : tenant.slug(),
                tenant != null && tenant.legacy(), p.logoUrl(), p.coverUrl(), p.brandColor(), p.whatsapp(), p.address());
    }
}
