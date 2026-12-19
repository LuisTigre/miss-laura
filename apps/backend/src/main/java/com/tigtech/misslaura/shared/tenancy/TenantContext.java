package com.tigtech.misslaura.shared.tenancy;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * The business ("tenant") the current thread works for. Every query and every new row is scoped to it by Hibernate, so
 * it must be set before a transaction starts. Nothing set means {@link #NONE}: a business that does not exist, so
 * unscoped code reads nothing and cannot write. {@link #ROOT} reads across businesses and is only for looking a
 * business up and for background jobs that then work inside each business.
 */
public final class TenantContext {

    /** Reads every business. Never used to write rows without their tenant id set. */
    public static final UUID ROOT = new UUID(0L, 0L);
    /** No business: matches no row. */
    public static final UUID NONE = new UUID(0L, 1L);

    private static final ThreadLocal<UUID> CURRENT = new ThreadLocal<>();

    private TenantContext() {
    }

    /** The business of this thread, or {@link #NONE}. */
    public static UUID current() {
        UUID id = CURRENT.get();
        return id == null ? NONE : id;
    }

    /** The business of this thread, if one is set (not root, not none). */
    public static java.util.Optional<UUID> business() {
        UUID id = CURRENT.get();
        return id == null || id.equals(ROOT) || id.equals(NONE) ? java.util.Optional.empty() : java.util.Optional.of(id);
    }

    /** Sets the business for the rest of this thread's work, and returns the one it replaces (to restore later). */
    public static UUID enter(UUID tenantId) {
        UUID previous = CURRENT.get();
        CURRENT.set(tenantId);
        return previous;
    }

    /** Puts back what {@link #enter} returned. */
    public static void restore(UUID previous) {
        if (previous == null) {
            CURRENT.remove();
        } else {
            CURRENT.set(previous);
        }
    }

    /** Runs the work inside one business, then puts the previous business back. */
    public static <T> T call(UUID tenantId, Supplier<T> work) {
        UUID previous = enter(tenantId);
        try {
            return work.get();
        } finally {
            restore(previous);
        }
    }

    public static void run(UUID tenantId, Runnable work) {
        call(tenantId, () -> {
            work.run();
            return null;
        });
    }
}
