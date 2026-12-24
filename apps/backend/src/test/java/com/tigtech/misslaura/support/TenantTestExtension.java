package com.tigtech.misslaura.support;

import com.tigtech.misslaura.identity.infrastructure.DefaultTenantInitializer;
import com.tigtech.misslaura.shared.tenancy.TenantContext;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

/**
 * Every test works inside the first business, the one {@link DefaultTenantInitializer} creates, unless it enters
 * another one itself. Registered for all tests through META-INF/services (junit-platform.properties turns that on).
 */
public class TenantTestExtension implements BeforeAllCallback, AfterAllCallback, BeforeEachCallback, AfterEachCallback {

    @Override
    public void beforeAll(ExtensionContext context) {
        TenantContext.enter(DefaultTenantInitializer.DEFAULT_ID);
    }

    @Override
    public void beforeEach(ExtensionContext context) {
        TenantContext.enter(DefaultTenantInitializer.DEFAULT_ID);
    }

    @Override
    public void afterEach(ExtensionContext context) {
        TenantContext.enter(DefaultTenantInitializer.DEFAULT_ID);
    }

    @Override
    public void afterAll(ExtensionContext context) {
        TenantContext.restore(null);
    }
}
