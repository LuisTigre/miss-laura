package com.tigtech.misslaura.identity.application;

import com.tigtech.misslaura.identity.domain.TenantView;
import com.tigtech.misslaura.identity.infrastructure.TenantEntity;
import com.tigtech.misslaura.identity.infrastructure.TenantMemberEntity;
import com.tigtech.misslaura.identity.infrastructure.TenantMemberRepository;
import com.tigtech.misslaura.identity.infrastructure.TenantRepository;
import com.tigtech.misslaura.shared.tenancy.TenantContext;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Finds the business a request works for: from the signed-in owner, a booking link, a client's secret token or a
 * business address. Call it before any transaction, then enter the business with {@link TenantContext}.
 */
@Service
public class TenantDirectory {

    private final TenantRepository tenants;
    private final TenantMemberRepository members;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    @PersistenceContext
    private EntityManager entityManager;

    public TenantDirectory(TenantRepository tenants, TenantMemberRepository members, JdbcTemplate jdbc, Clock clock) {
        this.tenants = tenants;
        this.members = members;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    /** The first business (Miss Laura): it answers the old addresses that name no business. */
    @Transactional(readOnly = true)
    public Optional<TenantView> legacy() {
        return tenants.findFirstByLegacyTrue().map(TenantEntity::toView);
    }

    @Transactional(readOnly = true)
    public Optional<TenantView> find(UUID id) {
        return id == null ? Optional.empty() : tenants.findById(id).map(TenantEntity::toView);
    }

    /** The current business, if the thread works for one. */
    public Optional<TenantView> current() {
        return TenantContext.business().flatMap(this::find);
    }

    /** True when the current business is the first one, which alone has Google Calendar and Stripe for now. */
    public boolean currentIsLegacy() {
        return current().map(TenantView::legacy).orElse(false);
    }

    @Transactional(readOnly = true)
    public Optional<TenantView> bySlug(String slug) {
        if (slug == null || slug.isBlank()) {
            return Optional.empty();
        }
        return tenants.findBySlugIgnoreCase(slug.trim()).map(TenantEntity::toView);
    }

    @Transactional(readOnly = true)
    public List<UUID> activeIds() {
        return tenants.findByActiveTrue().stream().map(TenantEntity::getId).toList();
    }

    /** The business of a booking link, by its address. */
    public Optional<UUID> forLink(String slug) {
        return slug == null ? Optional.empty() : single("SELECT tenant_id FROM booking.booking_link WHERE slug = ?", slug.trim());
    }

    /** The business of a booking, by the secret token in the client's cancel and review links. */
    public Optional<UUID> forAppointmentToken(String token) {
        return token == null ? Optional.empty() : single("SELECT tenant_id FROM booking.appointment WHERE cancel_token = ?", token);
    }

    /**
     * The business a signed-in user runs. The first owner account (app_metadata.role = "owner" in Supabase) needs no
     * invitation: it is linked to the first business the first time it signs in.
     */
    @Transactional
    public Optional<TenantView> forUser(UUID userId, String email, boolean ownerRole) {
        Optional<TenantMemberEntity> member = members.findById(userId);
        if (member.isPresent()) {
            return tenants.findById(member.get().getTenantId()).map(TenantEntity::toView);
        }
        if (!ownerRole) {
            return Optional.empty();
        }
        Optional<TenantEntity> legacy = tenants.findFirstByLegacyTrue();
        legacy.ifPresent(t -> members.save(new TenantMemberEntity(userId, t.getId(), email == null ? "" : email, clock.instant())));
        return legacy.map(TenantEntity::toView);
    }

    /** The email addresses of the people who run a business, oldest first. */
    @Transactional(readOnly = true)
    public List<String> ownerEmails(UUID tenantId) {
        return members.findByTenantIdOrderByCreatedAtAsc(tenantId).stream().map(TenantMemberEntity::getEmail)
                .filter(e -> e != null && !e.isBlank()).toList();
    }

    private Optional<UUID> single(String sql, String value) {
        // Inside a transaction (tests run in one), rows changed through JPA are written first so plain SQL sees them.
        if (TransactionSynchronizationManager.isActualTransactionActive() && entityManager.isJoinedToTransaction()) {
            entityManager.flush();
        }
        return jdbc.queryForList(sql, UUID.class, value).stream().findFirst();
    }
}
