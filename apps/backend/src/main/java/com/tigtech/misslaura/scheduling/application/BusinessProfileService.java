package com.tigtech.misslaura.scheduling.application;

import com.tigtech.misslaura.scheduling.domain.BusinessProfile;
import com.tigtech.misslaura.scheduling.infrastructure.BusinessSettingsEntity;
import com.tigtech.misslaura.scheduling.infrastructure.BusinessSettingsRepository;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import com.tigtech.misslaura.shared.events.BusinessBrandChanged;
import com.tigtech.misslaura.shared.storage.ImageStore;
import com.tigtech.misslaura.shared.tenancy.TenantContext;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/** The business's profile: brand, contact and default currency. Lives next to the other business settings. */
@Service
public class BusinessProfileService {

    private static final Pattern COLOR = Pattern.compile("#[0-9a-fA-F]{6}");
    private static final Pattern PHONE = Pattern.compile("\\+?[0-9 ()-]{6,40}");

    private final BusinessSettingsRepository repository;
    private final ImageStore images;
    private final ApplicationEventPublisher events;

    public BusinessProfileService(BusinessSettingsRepository repository, ImageStore images, ApplicationEventPublisher events) {
        this.repository = repository;
        this.images = images;
        this.events = events;
    }

    @Transactional
    public BusinessProfile get() {
        return repository.findFirstBy().map(BusinessSettingsEntity::toProfile)
                .orElseGet(() -> new BusinessSettingsEntity().toProfile());
    }

    @Transactional
    public BusinessProfile update(BusinessProfile requested) {
        UUID tenant = TenantContext.business().orElseThrow(() -> ApplicationException.forbidden("No business."));
        BusinessProfile clean = clean(tenant, requested);
        BusinessSettingsEntity entity = repository.findFirstBy().orElseGet(() -> repository.save(new BusinessSettingsEntity()));
        BusinessProfile before = entity.toProfile();
        entity.apply(clean);
        BusinessProfile saved = repository.save(entity).toProfile();

        List<String> replaced = new ArrayList<>();
        if (before.logoUrl() != null && !before.logoUrl().equals(saved.logoUrl())) {
            replaced.add(before.logoUrl());
        }
        if (before.coverUrl() != null && !before.coverUrl().equals(saved.coverUrl())) {
            replaced.add(before.coverUrl());
        }
        afterCommit(() -> replaced.forEach(url -> images.delete(tenant, url)));
        if (!Objects.equals(before.logoUrl(), saved.logoUrl())) {
            events.publishEvent(new BusinessBrandChanged(tenant, saved.logoUrl()));
        }
        return saved;
    }

    private BusinessProfile clean(UUID tenant, BusinessProfile p) {
        String logo = image(tenant, p.logoUrl(), "logo");
        String cover = image(tenant, p.coverUrl(), "cover");
        String color = blankToNull(p.brandColor());
        if (color != null && !COLOR.matcher(color).matches()) {
            throw ApplicationException.badRequest("Use a colour code such as #a8558c.");
        }
        String whatsapp = blankToNull(p.whatsapp());
        if (whatsapp != null && !PHONE.matcher(whatsapp).matches()) {
            throw ApplicationException.badRequest("Use a WhatsApp number with digits only, such as +48 600 000 000.");
        }
        String address = blankToNull(p.address());
        if (address != null && address.length() > 300) {
            throw ApplicationException.badRequest("The address is too long.");
        }
        String currency = blankToNull(p.defaultCurrency());
        currency = currency == null ? BusinessProfile.DEFAULT_CURRENCY : currency.toUpperCase(Locale.ROOT);
        try {
            Currency.getInstance(currency);
        } catch (IllegalArgumentException e) {
            throw ApplicationException.badRequest("Unknown currency.");
        }
        return new BusinessProfile(logo, cover, color == null ? null : color.toLowerCase(Locale.ROOT), whatsapp, address, currency);
    }

    private String image(UUID tenant, String url, String what) {
        String value = blankToNull(url);
        if (value != null && !images.owns(tenant, value)) {
            throw ApplicationException.badRequest("Upload the " + what + " here first.");
        }
        return value;
    }

    private static void afterCommit(Runnable work) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            work.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                work.run();
            }
        });
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
