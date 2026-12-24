package com.tigtech.misslaura.identity.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/** A business asking to join, from the public page. NEW until the admin approves it (a business is made) or dismisses it. */
@Entity
@Table(name = "signup_request")
@Getter
@Setter
@NoArgsConstructor
public class SignupRequestEntity {

    public static final String NEW = "NEW";
    public static final String APPROVED = "APPROVED";
    public static final String DISMISSED = "DISMISSED";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "business_name", nullable = false, length = 160)
    private String businessName;

    @Column(name = "business_type", nullable = false, length = 40)
    private String businessType;

    @Column(nullable = false)
    private String email;

    @Column(length = 40)
    private String phone;

    @Column(nullable = false, length = 2)
    private String language;

    @Column(length = 1000)
    private String message;

    @Column(nullable = false, length = 16)
    private String status;

    @Column(name = "tenant_id")
    private UUID tenantId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "handled_at")
    private Instant handledAt;
}
