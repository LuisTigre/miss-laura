package com.tigtech.misslaura.support;

import com.tigtech.misslaura.catalog.application.CatalogService;
import com.tigtech.misslaura.catalog.application.ClientGroupService;
import com.tigtech.misslaura.catalog.application.BookingLinkService;
import com.tigtech.misslaura.catalog.application.GroupCommand;
import com.tigtech.misslaura.catalog.application.GroupServiceCommand;
import com.tigtech.misslaura.catalog.application.LinkCommand;
import com.tigtech.misslaura.catalog.application.ServiceCommand;
import com.tigtech.misslaura.catalog.domain.ClientGroupView;
import com.tigtech.misslaura.catalog.domain.RuleSet;
import com.tigtech.misslaura.catalog.domain.SchedulingMode;
import com.tigtech.misslaura.catalog.domain.ServiceSelection;
import com.tigtech.misslaura.catalog.domain.ServiceView;
import com.tigtech.misslaura.catalog.infrastructure.BookingLinkRepository;
import com.tigtech.misslaura.scheduling.application.CalendarService;
import com.tigtech.misslaura.scheduling.application.SlotService;
import com.tigtech.misslaura.scheduling.domain.CalendarView;
import com.tigtech.misslaura.scheduling.domain.WeeklyRange;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

/**
 * Sets a test database up the way V9 migrates a live one: one calendar, one group serving every active service as a
 * flexible service inside the given open windows, and one unlisted PRESET link per service whose slug is the service
 * slug (so a test can say {@code "linkSlug": "braids"}). Call {@link #openWeek} after creating the services.
 */
@TestComponent
public class BookingFixture {

    @Autowired
    CalendarService calendars;
    @Autowired
    ClientGroupService groups;
    @Autowired
    BookingLinkService links;
    @Autowired
    BookingLinkRepository linkRepository;
    @Autowired
    CatalogService catalog;
    @Autowired
    SlotService slots;

    public CalendarView calendar() {
        return calendars.list().stream().findFirst().orElseGet(() -> calendars.create("Miss Laura", "#c2410c"));
    }

    public ClientGroupView group() {
        return groups.list().stream().findFirst().orElseGet(() -> groups.create(
                new GroupCommand("Everyone", "everyone", "#c2410c", null, 0, true, calendar().id(), RuleSet.EMPTY)));
    }

    @Transactional
    public ClientGroupView openWeek(List<WeeklyRange> week) {
        ClientGroupView group = group();
        slots.replaceOpenWindows(group.id(), week);
        syncServices(group);
        return group;
    }

    /** The slug of the PRESET link for this service, created if it was missing. */
    @Transactional
    public String syncedLinkSlug(ServiceView service) {
        syncServices(group());
        return service.slug();
    }

    /** Puts every service into the group and gives each active one its PRESET link named after the service slug. */
    @Transactional
    public void syncServices(ClientGroupView group) {
        List<ServiceView> all = catalog.listAll();
        for (ServiceView s : all) {
            if (s.schedulingMode() != SchedulingMode.FLEXIBLE) {
                catalog.update(s.id(), new ServiceCommand(s.name(), s.slug(), s.description(), s.durationMinutes(), s.priceCents(),
                        s.depositCents(), s.currency(), s.color(), s.active(), SchedulingMode.FLEXIBLE));
            }
        }
        groups.replaceServices(group.id(), all.stream().map(s -> new GroupServiceCommand(s.id(), null, null)).toList());
        for (ServiceView s : all) {
            if (s.active() && linkRepository.findBySlug(s.slug()).isEmpty()) {
                var link = links.create(new LinkCommand(group.id(), s.name(), s.slug(), null, false, true,
                        new RuleSet(null, null, null, null, null, ServiceSelection.PRESET, s.id(), null), Set.of(), null));
                var entity = linkRepository.findById(link.id()).orElseThrow();
                entity.setSlug(s.slug());
                linkRepository.save(entity);
            }
        }
    }
}
