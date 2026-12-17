package com.tigtech.misslaura.catalog.infrastructure;

import com.tigtech.misslaura.catalog.domain.RuleSet;
import com.tigtech.misslaura.catalog.domain.ServiceSelection;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** The nullable rule columns shared by client groups and booking links. */
@Embeddable
@Getter
@Setter
@NoArgsConstructor
public class RuleColumns {

    @Column(name = "show_prices")
    private Boolean showPrices;

    @Column(name = "min_notice_minutes")
    private Integer minNoticeMinutes;

    @Column(name = "max_advance_days")
    private Integer maxAdvanceDays;

    @Column(name = "cancellation_notice_hours")
    private Integer cancellationNoticeHours;

    @Column(name = "buffer_minutes")
    private Integer bufferMinutes;

    @Enumerated(EnumType.STRING)
    @Column(name = "service_selection", length = 16)
    private ServiceSelection serviceSelection;

    @Column(name = "default_service_id")
    private UUID defaultServiceId;

    @Column(name = "time_only_duration_minutes")
    private Integer timeOnlyDurationMinutes;

    public RuleSet toRuleSet() {
        return new RuleSet(showPrices, minNoticeMinutes, maxAdvanceDays, cancellationNoticeHours, bufferMinutes,
                serviceSelection, defaultServiceId, timeOnlyDurationMinutes);
    }

    public void apply(RuleSet rules) {
        RuleSet r = rules == null ? RuleSet.EMPTY : rules;
        showPrices = r.showPrices();
        minNoticeMinutes = r.minNoticeMinutes();
        maxAdvanceDays = r.maxAdvanceDays();
        cancellationNoticeHours = r.cancellationNoticeHours();
        bufferMinutes = r.bufferMinutes();
        serviceSelection = r.serviceSelection();
        defaultServiceId = r.defaultServiceId();
        timeOnlyDurationMinutes = r.timeOnlyDurationMinutes();
    }
}
