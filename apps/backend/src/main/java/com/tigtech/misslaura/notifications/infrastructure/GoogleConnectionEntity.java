package com.tigtech.misslaura.notifications.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.TenantId;

import java.time.Instant;
import java.util.UUID;

/** A business's own Google account, connected by its owner. The refresh token is kept encrypted. */
@Entity
@Table(name = "google_connection", uniqueConstraints = @UniqueConstraint(columnNames = {"tenant_id"}))
@Getter
@Setter
@NoArgsConstructor
public class GoogleConnectionEntity {

    @TenantId
    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Id
    private UUID id;

    @Column(name = "google_email", nullable = false, length = 320)
    private String googleEmail;

    /** Encrypted with {@link TokenCipher}. */
    @Column(name = "refresh_token", nullable = false, columnDefinition = "text")
    private String refreshToken;

    @Column(name = "calendar_id", nullable = false, length = 300)
    private String calendarId = "primary";

    @Column(name = "calendar_name", length = 300)
    private String calendarName;

    @Column(name = "needs_reconnect", nullable = false)
    private boolean needsReconnect;

    @Column(name = "last_error", length = 500)
    private String lastError;

    @Column(name = "connected_at", nullable = false)
    private Instant connectedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public GoogleConnectionEntity(UUID id, Instant now) {
        this.id = id;
        this.connectedAt = now;
        this.updatedAt = now;
    }
}
