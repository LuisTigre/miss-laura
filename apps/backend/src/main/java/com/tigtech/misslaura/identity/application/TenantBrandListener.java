package com.tigtech.misslaura.identity.application;

import com.tigtech.misslaura.identity.infrastructure.TenantRepository;
import com.tigtech.misslaura.shared.events.BusinessBrandChanged;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Keeps the business's logo on the business itself, for the owner's header and the platform admin's list. */
@Component
public class TenantBrandListener {

    private final TenantRepository tenants;

    public TenantBrandListener(TenantRepository tenants) {
        this.tenants = tenants;
    }

    @EventListener
    public void on(BusinessBrandChanged event) {
        tenants.findById(event.tenantId()).ifPresent(t -> t.setLogoUrl(event.logoUrl()));
    }
}
