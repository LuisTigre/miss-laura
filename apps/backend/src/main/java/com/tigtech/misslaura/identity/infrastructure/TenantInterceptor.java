package com.tigtech.misslaura.identity.infrastructure;

import com.tigtech.misslaura.identity.application.PlatformAdmins;
import com.tigtech.misslaura.identity.application.TenantDirectory;
import com.tigtech.misslaura.identity.domain.TenantView;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import com.tigtech.misslaura.shared.tenancy.TenantContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Enters the business of each request before the controller runs (and so before any transaction):
 * <ul>
 *     <li>the owner's panel: the business the signed-in user runs, else 403;</li>
 *     <li>public pages: the business of the booking link or the client's token, else the one named by
 *     {@code ?link=}, {@code ?booking=} or {@code ?business=}, else the first business (the old /book addresses);</li>
 *     <li>the platform admin pages: only for PLATFORM_ADMIN_EMAILS, and no business.</li>
 * </ul>
 * A request that names a business that does not exist or is switched off works for no business and finds nothing.
 */
@Component
public class TenantInterceptor implements HandlerInterceptor {

    private static final String PREVIOUS = TenantInterceptor.class.getName() + ".previous";
    private static final UUID UNSET = new UUID(0L, 2L);

    private final TenantDirectory directory;
    private final PlatformAdmins admins;

    public TenantInterceptor(TenantDirectory directory, PlatformAdmins admins) {
        this.directory = directory;
        this.admins = admins;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        UUID tenant;
        if (path.startsWith("/api/admin/")) {
            Jwt jwt = jwt().orElseThrow(() -> ApplicationException.forbidden("Only platform admins can do this."));
            if (!admins.isAdmin(jwt.getClaimAsString("email"))) {
                throw ApplicationException.forbidden("Only platform admins can do this.");
            }
            tenant = TenantContext.NONE;
        } else if (path.startsWith("/api/owner/")) {
            tenant = signedInBusiness().map(TenantView::id)
                    .orElseThrow(() -> ApplicationException.forbidden("This account does not run a business yet."));
        } else if (path.startsWith("/api/public/")) {
            tenant = publicBusiness(request, path);
        } else {
            tenant = signedInBusiness().map(TenantView::id).orElse(TenantContext.NONE);
        }
        UUID previous = TenantContext.enter(tenant);
        request.setAttribute(PREVIOUS, previous == null ? UNSET : previous);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        Object previous = request.getAttribute(PREVIOUS);
        if (previous instanceof UUID id) {
            TenantContext.restore(id.equals(UNSET) ? null : id);
        }
    }

    private Optional<TenantView> signedInBusiness() {
        Optional<Jwt> jwt = jwt();
        if (jwt.isEmpty()) {
            return Optional.empty();
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean ownerRole = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_OWNER"));
        UUID userId;
        try {
            userId = UUID.fromString(jwt.get().getSubject());
        } catch (IllegalArgumentException | NullPointerException e) {
            return Optional.empty();
        }
        return directory.forUser(userId, jwt.get().getClaimAsString("email"), ownerRole).filter(TenantView::active);
    }

    private UUID publicBusiness(HttpServletRequest request, String path) {
        @SuppressWarnings("unchecked")
        Map<String, String> vars = (Map<String, String>) request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        vars = vars == null ? Map.of() : vars;
        Optional<UUID> found;
        if (vars.containsKey("slug") && path.startsWith("/api/public/links/")) {
            found = directory.forLink(vars.get("slug"));
        } else if (request.getParameter("link") != null) {
            // Any public call can name its booking link (?link=), so a business's own booking page needs no other address.
            found = directory.forLink(request.getParameter("link"));
        } else if (vars.containsKey("cancelToken")) {
            found = directory.forAppointmentToken(vars.get("cancelToken"));
        } else if (vars.containsKey("token") && path.startsWith("/api/public/reviews/")) {
            found = directory.forAppointmentToken(vars.get("token"));
        } else if (request.getParameter("booking") != null) {
            // Pages reached from a client's own links (cancel, review) name the booking by its token.
            found = directory.forAppointmentToken(request.getParameter("booking"));
        } else if (request.getParameter("business") != null) {
            found = directory.bySlug(request.getParameter("business")).filter(TenantView::active).map(TenantView::id);
            if (found.isEmpty()) {
                throw ApplicationException.notFound("There is no booking page at this address.");
            }
        } else {
            found = directory.legacy().map(TenantView::id);
        }
        return found.flatMap(directory::find).filter(TenantView::active).map(TenantView::id).orElse(TenantContext.NONE);
    }

    private static Optional<Jwt> jwt() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getPrincipal() instanceof Jwt jwt ? Optional.of(jwt) : Optional.empty();
    }
}
