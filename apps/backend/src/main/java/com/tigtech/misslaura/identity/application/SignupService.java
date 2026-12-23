package com.tigtech.misslaura.identity.application;

import com.tigtech.misslaura.identity.domain.SignupRequestView;
import com.tigtech.misslaura.identity.domain.TenantSummary;
import com.tigtech.misslaura.identity.infrastructure.SignupRequestEntity;
import com.tigtech.misslaura.identity.infrastructure.SignupRequestRepository;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import com.tigtech.misslaura.shared.domain.Languages;
import com.tigtech.misslaura.shared.events.SignupRequested;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Businesses asking to join from the public page. Nobody gets an account from the form: the admin reads the request
 * and, if it fits, makes the business, which sends the usual invitation.
 */
@Service
public class SignupService {

    /** What kind of business it is; the public page offers these. */
    public static final Set<String> TYPES = Set.of("braids", "hair", "nails", "barber", "beauty", "lashes", "massage", "tattoo",
            "physio", "lessons", "coaching", "other");
    static final int PER_EMAIL_PER_DAY = 3;
    static final int PER_HOUR = 30;
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final SignupRequestRepository requests;
    private final TenantAdminService tenants;
    private final PlatformAdmins admins;
    private final ApplicationEventPublisher events;
    private final TransactionTemplate tx;
    private final Clock clock;
    private final String publicUrl;

    public SignupService(SignupRequestRepository requests, TenantAdminService tenants, PlatformAdmins admins,
                         ApplicationEventPublisher events, PlatformTransactionManager transactions, Clock clock,
                         @Value("${app.public-url:http://localhost:5175}") String publicUrl) {
        this.requests = requests;
        this.tenants = tenants;
        this.admins = admins;
        this.events = events;
        this.tx = new TransactionTemplate(transactions);
        this.clock = clock;
        this.publicUrl = publicUrl.endsWith("/") ? publicUrl.substring(0, publicUrl.length() - 1) : publicUrl;
    }

    public record Submission(String name, String businessName, String businessType, String email, String phone, String language,
                             String message) {
    }

    /** Keeps the request and thanks the person. A repeated or flooding sender is quietly not stored again. */
    public void submit(Submission s) {
        String name = required(s.name(), 120, "Please enter your name.");
        String business = required(s.businessName(), 160, "Please enter the name of your business.");
        String type = s.businessType() == null ? "" : s.businessType().trim().toLowerCase(Locale.ROOT);
        if (!TYPES.contains(type)) {
            throw ApplicationException.badRequest("Please choose the kind of business.");
        }
        String email = s.email() == null ? "" : s.email().trim().toLowerCase(Locale.ROOT);
        if (!EMAIL.matcher(email).matches() || email.length() > 255) {
            throw ApplicationException.badRequest("Please enter a valid email address.");
        }
        String phone = optional(s.phone(), 40, "Please enter a valid phone number.");
        String message = optional(s.message(), 1000, "Keep the message under 1000 characters.");
        String lang = Languages.supportedOrNull(s.language()) == null ? "en" : Languages.supportedOrNull(s.language());
        Instant now = clock.instant();

        boolean stored = Boolean.TRUE.equals(tx.execute(st -> {
            if (requests.countByEmailIgnoreCaseAndCreatedAtAfter(email, now.minus(Duration.ofDays(1))) >= PER_EMAIL_PER_DAY
                    || requests.countByCreatedAtAfter(now.minus(Duration.ofHours(1))) >= PER_HOUR) {
                return false;
            }
            SignupRequestEntity r = new SignupRequestEntity();
            r.setName(name);
            r.setBusinessName(business);
            r.setBusinessType(type);
            r.setEmail(email);
            r.setPhone(phone);
            r.setLanguage(lang);
            r.setMessage(message);
            r.setStatus(SignupRequestEntity.NEW);
            r.setCreatedAt(now);
            requests.save(r);
            return true;
        }));
        if (stored) {
            events.publishEvent(new SignupRequested(name, business, type, email, phone, message, lang, admins.emails(), publicUrl + "/admin"));
        }
    }

    public List<SignupRequestView> pending() {
        return tx.execute(st -> requests.findByStatusOrderByCreatedAtDesc(SignupRequestEntity.NEW).stream().map(SignupService::view).toList());
    }

    /** Makes the business at this address and invites the person who asked, in their language. */
    public TenantSummary approve(UUID id, String slug) {
        SignupRequestEntity r = tx.execute(st -> newRequest(id));
        TenantSummary created = tenants.create(r.getBusinessName(), slug, r.getEmail(), r.getLanguage());
        tx.executeWithoutResult(st -> {
            SignupRequestEntity again = newRequest(id);
            again.setStatus(SignupRequestEntity.APPROVED);
            again.setTenantId(created.id());
            again.setHandledAt(clock.instant());
        });
        return created;
    }

    public void dismiss(UUID id) {
        tx.executeWithoutResult(st -> {
            SignupRequestEntity r = newRequest(id);
            r.setStatus(SignupRequestEntity.DISMISSED);
            r.setHandledAt(clock.instant());
        });
    }

    private SignupRequestEntity newRequest(UUID id) {
        SignupRequestEntity r = requests.findById(id).orElseThrow(() -> ApplicationException.notFound("This request is not there any more."));
        if (!SignupRequestEntity.NEW.equals(r.getStatus())) {
            throw ApplicationException.conflict("This request was already handled.");
        }
        return r;
    }

    private static SignupRequestView view(SignupRequestEntity r) {
        return new SignupRequestView(r.getId(), r.getName(), r.getBusinessName(), r.getBusinessType(), r.getEmail(), r.getPhone(),
                r.getLanguage(), r.getMessage(), r.getStatus(), r.getCreatedAt());
    }

    private static String required(String value, int max, String problem) {
        String v = value == null ? "" : value.strip();
        if (v.isEmpty() || v.length() > max) {
            throw ApplicationException.badRequest(problem);
        }
        return v;
    }

    private static String optional(String value, int max, String problem) {
        String v = value == null ? "" : value.strip();
        if (v.length() > max) {
            throw ApplicationException.badRequest(problem);
        }
        return v.isEmpty() ? null : v;
    }
}
