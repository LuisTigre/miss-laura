package com.tigtech.misslaura.identity.application;

import com.tigtech.misslaura.identity.domain.TenantSummary;
import com.tigtech.misslaura.identity.domain.TenantView;
import com.tigtech.misslaura.identity.infrastructure.TenantEntity;
import com.tigtech.misslaura.identity.infrastructure.TenantInviteEntity;
import com.tigtech.misslaura.identity.infrastructure.TenantInviteRepository;
import com.tigtech.misslaura.identity.infrastructure.TenantMemberEntity;
import com.tigtech.misslaura.identity.infrastructure.TenantMemberRepository;
import com.tigtech.misslaura.identity.infrastructure.TenantRepository;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import com.tigtech.misslaura.shared.domain.Languages;
import com.tigtech.misslaura.shared.events.OwnerInvited;
import com.tigtech.misslaura.shared.events.TenantCreated;
import com.tigtech.misslaura.shared.tenancy.TenantContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * What the platform admin does: add a business, invite the person who runs it, switch it off. And what that person
 * does with the invitation: accept it by signing in with the invited email.
 */
@Service
public class TenantAdminService {

    static final Duration INVITE_VALID_FOR = Duration.ofDays(14);
    private static final Pattern SLUG = Pattern.compile("^[a-z0-9](?:[a-z0-9-]{1,58}[a-z0-9])$");
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    /** First path segments the web app uses itself, so no business can take them as its address. */
    static final Set<String> RESERVED = Set.of("admin", "api", "app", "assets", "auth", "book", "booking", "c", "cancel",
            "dashboard", "invite", "login", "logout", "owner", "public", "review", "reviews", "settings", "signup", "static", "welcome", "reset-password", "demo",
            "www", "help", "about", "privacy", "terms", "appointments", "services", "groups", "availability", "clients",
            "calendar", "favicon.ico", "robots.txt", "manifest.webmanifest");

    private final TenantRepository tenants;
    private final TenantMemberRepository members;
    private final TenantInviteRepository invites;
    private final ApplicationEventPublisher events;
    private final TransactionTemplate tx;
    private final Clock clock;
    private final String publicUrl;
    private final SecureRandom random = new SecureRandom();

    public TenantAdminService(TenantRepository tenants, TenantMemberRepository members, TenantInviteRepository invites,
                              ApplicationEventPublisher events, PlatformTransactionManager transactions, Clock clock,
                              @Value("${app.public-url:http://localhost:5175}") String publicUrl) {
        this.tenants = tenants;
        this.members = members;
        this.invites = invites;
        this.events = events;
        this.tx = new TransactionTemplate(transactions);
        this.clock = clock;
        this.publicUrl = publicUrl.endsWith("/") ? publicUrl.substring(0, publicUrl.length() - 1) : publicUrl;
    }

    public List<TenantSummary> list() {
        return tx.execute(s -> tenants.findAllByOrderByCreatedAtAsc().stream().map(this::summary).toList());
    }

    /**
     * Adds a business and invites its owner. Its first calendar, Default group and settings are made inside the new
     * business by the modules that own them ({@link TenantCreated}), after the business itself is saved.
     */
    public TenantSummary create(String name, String slug, String ownerEmail) {
        return create(name, slug, ownerEmail, null);
    }

    /** As {@link #create(String, String, String)}, with the language the owner reads (en, pt or pl; else English). */
    public TenantSummary create(String name, String slug, String ownerEmail, String language) {
        String cleanName = name == null ? "" : name.trim();
        if (cleanName.isEmpty() || cleanName.length() > 160) {
            throw ApplicationException.badRequest("Give the business a name (up to 160 characters).");
        }
        String cleanSlug = slug == null ? "" : slug.trim().toLowerCase(Locale.ROOT);
        if (!SLUG.matcher(cleanSlug).matches()) {
            throw ApplicationException.badRequest("The address may use a-z, 0-9 and dashes, 3 to 60 characters.");
        }
        if (RESERVED.contains(cleanSlug)) {
            throw ApplicationException.badRequest("This address is taken by the app itself. Choose another one.");
        }
        String email = cleanEmail(ownerEmail);
        TenantEntity saved = tx.execute(s -> {
            if (tenants.existsBySlugIgnoreCase(cleanSlug)) {
                throw ApplicationException.conflict("Another business already uses this address.");
            }
            TenantEntity t = new TenantEntity();
            t.setName(cleanName);
            t.setSlug(cleanSlug);
            t.setCreatedAt(clock.instant());
            return tenants.save(t);
        });
        TenantContext.run(saved.getId(), () -> events.publishEvent(new TenantCreated(saved.getId(), saved.getName())));
        sendInvite(saved, email, language);
        return tx.execute(s -> summary(tenants.findById(saved.getId()).orElseThrow()));
    }

    /** Sends a new invitation (the old ones stay valid until they expire). */
    public TenantSummary invite(UUID tenantId, String ownerEmail) {
        return invite(tenantId, ownerEmail, null);
    }

    public TenantSummary invite(UUID tenantId, String ownerEmail, String language) {
        String email = cleanEmail(ownerEmail);
        TenantEntity tenant = tx.execute(s -> tenants.findById(tenantId).orElseThrow(() -> ApplicationException.notFound("No such business.")));
        sendInvite(tenant, email, language);
        return tx.execute(s -> summary(tenants.findById(tenantId).orElseThrow()));
    }

    public TenantSummary setActive(UUID tenantId, boolean active) {
        return tx.execute(s -> {
            TenantEntity t = tenants.findById(tenantId).orElseThrow(() -> ApplicationException.notFound("No such business."));
            if (t.isLegacy() && !active) {
                throw ApplicationException.conflict("The first business cannot be switched off.");
            }
            t.setActive(active);
            return summary(t);
        });
    }

    /** What the invited person sees before they accept. */
    public TenantView invitation(String token) {
        return invitationDetails(token).business();
    }

    /** The business, the invited address and the language of an invitation that can still be used. */
    public Invitation invitationDetails(String token) {
        return tx.execute(s -> {
            TenantInviteEntity invite = usableInvite(token);
            TenantView business = tenants.findById(invite.getTenantId()).map(TenantEntity::toView).orElseThrow();
            return new Invitation(business, invite.getEmail(), invite.getLanguage() == null ? "en" : invite.getLanguage());
        });
    }

    public record Invitation(TenantView business, String email, String language) {
    }

    /** Makes the signed-in user an owner of the business, if they signed in with the invited email. */
    public TenantView accept(String token, UUID userId, String email) {
        return tx.execute(s -> {
            TenantInviteEntity invite = usableInvite(token);
            if (email == null || !invite.getEmail().equalsIgnoreCase(email.trim())) {
                throw ApplicationException.forbidden("Sign in with " + invite.getEmail() + " to accept this invitation.");
            }
            members.findById(userId).ifPresent(m -> {
                if (!m.getTenantId().equals(invite.getTenantId())) {
                    throw ApplicationException.conflict("This account already runs another business.");
                }
            });
            if (members.findById(userId).isEmpty()) {
                members.save(new TenantMemberEntity(userId, invite.getTenantId(), invite.getEmail(), clock.instant()));
            }
            invite.setAcceptedAt(clock.instant());
            invite.setAcceptedBy(userId);
            return tenants.findById(invite.getTenantId()).map(TenantEntity::toView).orElseThrow();
        });
    }

    private TenantInviteEntity usableInvite(String token) {
        TenantInviteEntity invite = token == null ? null : invites.findByToken(token).orElse(null);
        if (invite == null || invite.getAcceptedAt() != null || !invite.getExpiresAt().isAfter(clock.instant())) {
            throw ApplicationException.notFound("This invitation is not valid any more. Ask for a new one.");
        }
        return invite;
    }

    private void sendInvite(TenantEntity tenant, String email, String language) {
        String lang = Languages.supportedOrNull(language) == null ? "en" : Languages.supportedOrNull(language);
        Instant now = clock.instant();
        TenantInviteEntity invite = tx.execute(s -> {
            TenantInviteEntity i = new TenantInviteEntity();
            i.setTenantId(tenant.getId());
            i.setEmail(email);
            i.setToken(newToken());
            i.setLanguage(lang);
            i.setCreatedAt(now);
            i.setExpiresAt(now.plus(INVITE_VALID_FOR));
            return invites.save(i);
        });
        String url = publicUrl + "/invite/" + invite.getToken();
        TenantContext.run(tenant.getId(), () ->
                events.publishEvent(new OwnerInvited(tenant.getId(), tenant.getName(), email, url, invite.getExpiresAt(), lang)));
    }

    private TenantSummary summary(TenantEntity t) {
        Instant now = clock.instant();
        List<String> owners = members.findByTenantIdOrderByCreatedAtAsc(t.getId()).stream().map(TenantMemberEntity::getEmail).toList();
        List<TenantSummary.PendingInvite> pending = invites.findByTenantIdOrderByCreatedAtDesc(t.getId()).stream()
                .filter(i -> i.getAcceptedAt() == null && i.getExpiresAt().isAfter(now))
                .map(i -> new TenantSummary.PendingInvite(i.getId(), i.getEmail(), i.getExpiresAt())).toList();
        return new TenantSummary(t.getId(), t.getSlug(), t.getName(), t.isActive(), t.isLegacy(), t.getLogoUrl(), t.getCreatedAt(), owners, pending);
    }

    private static String cleanEmail(String email) {
        String clean = email == null ? "" : email.trim();
        if (!EMAIL.matcher(clean).matches() || clean.length() > 255) {
            throw ApplicationException.badRequest("Enter the owner's email address.");
        }
        return clean.toLowerCase(Locale.ROOT);
    }

    private String newToken() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
