package com.tigtech.misslaura.catalog.infrastructure;

import com.tigtech.misslaura.catalog.domain.PaymentMode;
import com.tigtech.misslaura.catalog.domain.RuleSet;
import com.tigtech.misslaura.catalog.domain.ServiceSelection;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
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

    @Column(name = "ask_agreed_price")
    private Boolean askAgreedPrice;

    @Column(name = "survey_id")
    private UUID surveyId;

    @Column(name = "no_survey")
    private Boolean noSurvey;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "payment_modes")
    private String[] paymentModes;

    @Column(name = "manual_payment_instructions", columnDefinition = "text")
    private String manualPaymentInstructions;

    @Column(name = "confirmation_message", columnDefinition = "text")
    private String confirmationMessage;

    @Column(name = "welcome_message", columnDefinition = "text")
    private String welcomeMessage;

    public RuleSet toRuleSet() {
        return new RuleSet(showPrices, minNoticeMinutes, maxAdvanceDays, cancellationNoticeHours, bufferMinutes,
                serviceSelection, defaultServiceId, timeOnlyDurationMinutes, askAgreedPrice, surveyId, noSurvey,
                toModes(paymentModes), manualPaymentInstructions, confirmationMessage, welcomeMessage, null);
    }

    public static Set<PaymentMode> toModes(String[] names) {
        if (names == null || names.length == 0) {
            return null;
        }
        Set<PaymentMode> modes = EnumSet.noneOf(PaymentMode.class);
        Arrays.stream(names).map(PaymentMode::valueOf).forEach(modes::add);
        return modes;
    }

    public static String[] toNames(Set<PaymentMode> modes) {
        return modes == null || modes.isEmpty() ? null : modes.stream().map(Enum::name).sorted().toArray(String[]::new);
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
        askAgreedPrice = r.askAgreedPrice();
        surveyId = r.surveyId();
        noSurvey = r.noSurvey();
        paymentModes = toNames(r.paymentModes());
        manualPaymentInstructions = r.manualPaymentInstructions();
        confirmationMessage = r.confirmationMessage();
        welcomeMessage = r.welcomeMessage();
    }
}
