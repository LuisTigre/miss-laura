package com.tigtech.misslaura.catalog.application;

import com.tigtech.misslaura.catalog.domain.ServiceView;
import com.tigtech.misslaura.catalog.infrastructure.ServiceEntity;
import com.tigtech.misslaura.catalog.infrastructure.ServiceRepository;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import com.tigtech.misslaura.shared.storage.ImageStore;
import com.tigtech.misslaura.shared.tenancy.TenantContext;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class CatalogService {

    static final Pattern SLUG = Pattern.compile("^[a-z0-9]+(-[a-z0-9]+)*$");
    static final Pattern COLOR = Pattern.compile("^#[0-9a-fA-F]{6}$");
    static final String DEFAULT_COLOR = "#c2410c";

    /** A small gallery: enough for a few examples of how the service looks. */
    public static final int MAX_PHOTOS = 6;

    private final ServiceRepository services;
    private final ImageStore images;

    public CatalogService(ServiceRepository services, ImageStore images) {
        this.services = services;
        this.images = images;
    }

    @Transactional(readOnly = true)
    public List<ServiceView> listAll() {
        return services.findAllByOrderBySortOrderAscNameAsc().stream().map(ServiceEntity::toView).toList();
    }

    @Transactional(readOnly = true)
    public Optional<ServiceView> findById(UUID id) {
        return id == null ? Optional.empty() : services.findById(id).map(ServiceEntity::toView);
    }

    @Transactional(readOnly = true)
    public ServiceView get(UUID id) {
        return findById(id).orElseThrow(() -> ApplicationException.notFound("Service not found."));
    }

    @Transactional(readOnly = true)
    public Set<String> allSlugs() {
        return new HashSet<>(services.findAllSlugs());
    }

    @Transactional(readOnly = true)
    public int maxSortOrder() {
        return services.maxSortOrder();
    }

    @Transactional
    public ServiceView create(ServiceCommand command) {
        return create(command, null);
    }

    /** Same rules as {@link #create(ServiceCommand)}; a null {@code sortOrder} puts the service at the end of the list. */
    @Transactional
    public ServiceView create(ServiceCommand command, Integer sortOrder) {
        ServiceEntity entity = new ServiceEntity();
        apply(entity, command, null);
        entity.setSortOrder(sortOrder != null ? sortOrder : services.maxSortOrder() + 1);
        return services.save(entity).toView();
    }

    @Transactional
    public ServiceView update(UUID id, ServiceCommand command) {
        ServiceEntity entity = services.findById(id).orElseThrow(() -> ApplicationException.notFound("Service not found."));
        apply(entity, command, id);
        return services.save(entity).toView();
    }

    /** A service with bookings cannot be deleted, so "removing" it only hides it from the booking page. */
    @Transactional
    public ServiceView deactivate(UUID id) {
        ServiceEntity entity = services.findById(id).orElseThrow(() -> ApplicationException.notFound("Service not found."));
        entity.setActive(false);
        return services.save(entity).toView();
    }

    @Transactional
    public List<ServiceView> reorder(List<UUID> orderedIds) {
        List<ServiceEntity> all = services.findAll();
        if (new HashSet<>(orderedIds).size() != orderedIds.size()
                || !new HashSet<>(orderedIds).equals(all.stream().map(ServiceEntity::getId).collect(java.util.stream.Collectors.toSet()))) {
            throw ApplicationException.badRequest("The order must list every service exactly once.");
        }
        for (ServiceEntity entity : all) {
            entity.setSortOrder(orderedIds.indexOf(entity.getId()));
        }
        services.saveAll(all);
        return listAll();
    }

    private void apply(ServiceEntity entity, ServiceCommand command, UUID existingId) {
        String name = command.name() == null ? "" : command.name().trim();
        if (name.isEmpty()) {
            throw ApplicationException.badRequest("Service name is required.");
        }
        if (command.durationMinutes() <= 0 || command.durationMinutes() > 24 * 60) {
            throw ApplicationException.badRequest("Duration must be between 1 minute and 24 hours.");
        }
        if (command.priceCents() < 0) {
            throw ApplicationException.badRequest("Price cannot be negative.");
        }
        if (command.depositCents() < 0 || command.depositCents() > command.priceCents()) {
            throw ApplicationException.badRequest("The deposit must be between 0 and the price.");
        }
        String color = command.color() == null || command.color().isBlank() ? DEFAULT_COLOR : command.color().trim();
        if (!COLOR.matcher(color).matches()) {
            throw ApplicationException.badRequest("Color must look like #c2410c.");
        }
        String currency = command.currency() == null || command.currency().isBlank() ? "PLN" : command.currency().trim().toUpperCase(Locale.ROOT);
        if (currency.length() != 3) {
            throw ApplicationException.badRequest("Currency must be a 3-letter code.");
        }
        String slug = command.slug() == null || command.slug().isBlank() ? slugify(name) : command.slug().trim();
        if (!SLUG.matcher(slug).matches()) {
            throw ApplicationException.badRequest("Slug can only contain lowercase letters, digits and hyphens.");
        }
        boolean taken = existingId == null ? services.existsBySlug(slug) : services.existsBySlugAndIdNot(slug, existingId);
        if (taken) {
            throw ApplicationException.conflict("Another service already uses this link name.");
        }
        entity.setName(name);
        entity.setSlug(slug);
        entity.setDescription(command.description() == null || command.description().isBlank() ? null : command.description().trim());
        entity.setDurationMinutes(command.durationMinutes());
        entity.setPriceCents(command.priceCents());
        entity.setDepositCents(command.depositCents());
        entity.setCurrency(currency);
        entity.setColor(color);
        entity.setSchedulingMode(command.schedulingMode());
        entity.setActive(command.active());
        if (command.photoUrls() != null) {
            setPhotos(entity, command.photoUrls());
        }
    }

    /** Only images uploaded for this business, each once; the ones taken out are removed from storage after the save. */
    private void setPhotos(ServiceEntity entity, List<String> requested) {
        UUID tenant = TenantContext.business().orElse(null);
        List<String> photos = requested.stream().filter(u -> u != null && !u.isBlank()).map(String::trim).distinct().toList();
        if (photos.size() > MAX_PHOTOS) {
            throw ApplicationException.badRequest("A service can have up to " + MAX_PHOTOS + " photos.");
        }
        for (String url : photos) {
            if (!images.owns(tenant, url)) {
                throw ApplicationException.badRequest("Upload the photos here first.");
            }
        }
        List<String> removed = entity.getPhotoUrls() == null ? List.of()
                : java.util.Arrays.stream(entity.getPhotoUrls()).filter(u -> !photos.contains(u)).toList();
        entity.setPhotoUrls(photos.toArray(String[]::new));
        if (!removed.isEmpty() && tenant != null) {
            afterCommit(() -> removed.forEach(url -> images.delete(tenant, url)));
        }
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

    public static String slugify(String name) {
        String ascii = Normalizer.normalize(name.replace('ł', 'l').replace('Ł', 'L'), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        String slug = ascii.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
        if (slug.isEmpty()) {
            throw ApplicationException.badRequest("Could not make a link name from the service name; enter one.");
        }
        return slug.length() > 80 ? slug.substring(0, 80).replaceAll("-+$", "") : slug;
    }
}
