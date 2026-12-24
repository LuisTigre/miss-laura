package com.tigtech.misslaura.notifications.application;

import com.tigtech.misslaura.identity.application.TenantDirectory;
import com.tigtech.misslaura.notifications.domain.CalendarGateway;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Which calendar the current business writes to: its owner's own connected Google account when there is one, else, for
 * the first business only, the server's service-account calendar (the set-up from before owners could connect).
 */
@Component
class CalendarGateways {

    private final CalendarGateway serverCalendar;
    private final GoogleConnectionService connections;
    private final TenantDirectory tenants;

    CalendarGateways(CalendarGateway serverCalendar, GoogleConnectionService connections, TenantDirectory tenants) {
        this.serverCalendar = serverCalendar;
        this.connections = connections;
        this.tenants = tenants;
    }

    Optional<CalendarGateway> current() {
        Optional<CalendarGateway> own = connections.ownGateway();
        if (own.isPresent()) {
            return own;
        }
        return serverCalendar.configured() && tenants.currentIsLegacy() ? Optional.of(serverCalendar) : Optional.empty();
    }

    /** True when the server's shared calendar is the one in use (the owner shares her calendar with its address). */
    boolean usingServerCalendar() {
        return connections.ownGateway().isEmpty() && serverCalendar.configured() && tenants.currentIsLegacy();
    }

    CalendarGateway serverCalendar() {
        return serverCalendar;
    }
}
