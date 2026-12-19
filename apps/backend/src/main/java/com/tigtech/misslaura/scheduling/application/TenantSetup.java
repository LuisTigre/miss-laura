package com.tigtech.misslaura.scheduling.application;

import com.tigtech.misslaura.catalog.application.ClientGroupService;
import com.tigtech.misslaura.catalog.application.GroupCommand;
import com.tigtech.misslaura.catalog.domain.RuleSet;
import com.tigtech.misslaura.scheduling.domain.CalendarView;
import com.tigtech.misslaura.shared.events.TenantCreated;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Gives a new business what the app needs to work: its settings under its own name, one calendar and the Default
 * group, which holds the opening hours every other group follows. Runs inside the new business.
 */
@Component
class TenantSetup {

    private final BusinessSettingsService settings;
    private final CalendarService calendars;
    private final ClientGroupService groups;

    TenantSetup(BusinessSettingsService settings, CalendarService calendars, ClientGroupService groups) {
        this.settings = settings;
        this.calendars = calendars;
        this.groups = groups;
    }

    @EventListener
    void onTenantCreated(TenantCreated event) {
        settings.setUp(event.name());
        CalendarView calendar = calendars.list().stream().findFirst().orElseGet(() -> calendars.create(event.name(), "#c2410c"));
        if (groups.defaultGroup().isEmpty()) {
            groups.create(new GroupCommand("Default", "default", "#c2410c", null, 0, true, calendar.id(), RuleSet.EMPTY));
        }
    }
}
