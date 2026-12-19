package com.tigtech.misslaura.booking.infrastructure;

import org.hibernate.annotations.TenantId;

import com.tigtech.misslaura.booking.domain.SurveyDateMode;
import com.tigtech.misslaura.booking.domain.SurveyQuestionType;
import com.tigtech.misslaura.booking.domain.SurveyQuestionView;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "survey_question")
@Getter
@Setter
@NoArgsConstructor
public class SurveyQuestionEntity {

    /** The business this row belongs to; Hibernate sets it on insert and scopes every query by it. */
    @TenantId
    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    /** Assigned by the service, so a condition can point at a question that is saved in the same request. */
    @Id
    private UUID id;

    @Column(name = "survey_id", nullable = false)
    private UUID surveyId;

    @Column(nullable = false, length = 300)
    private String label;

    @Column(name = "help_text", columnDefinition = "text")
    private String helpText;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private SurveyQuestionType type;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private List<String> options = new ArrayList<>();

    @Column(nullable = false)
    private boolean required;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "show_if_question_id")
    private UUID showIfQuestionId;

    @Column(name = "show_if_answer", length = 300)
    private String showIfAnswer;

    @Column(name = "number_min", precision = 15, scale = 2)
    private BigDecimal numberMin;

    @Column(name = "number_max", precision = 15, scale = 2)
    private BigDecimal numberMax;

    @Enumerated(EnumType.STRING)
    @Column(name = "date_mode", length = 16)
    private SurveyDateMode dateMode;

    public SurveyQuestionView toView() {
        return new SurveyQuestionView(id, label, helpText, type, List.copyOf(options == null ? List.of() : options), required,
                sortOrder, active, showIfQuestionId, showIfAnswer, numberMin, numberMax, dateMode);
    }
}
