package com.tigtech.misslaura.scheduling.api;

import com.tigtech.misslaura.scheduling.domain.BusinessSettings;

public record PublicBusinessResponse(
        String name,
        String intro,
        String contactPhone,
        String instagramHandle,
        String timeZone,
        int maxAdvanceDays,
        int cancellationNoticeHours
) {

    static PublicBusinessResponse from(BusinessSettings s) {
        return new PublicBusinessResponse(s.businessName(), s.bookingIntro(), s.contactPhone(), s.instagramHandle(),
                s.timeZone(), s.maxAdvanceDays(), s.cancellationNoticeHours());
    }
}
