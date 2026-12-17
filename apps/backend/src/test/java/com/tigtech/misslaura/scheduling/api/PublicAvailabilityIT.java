package com.tigtech.misslaura.scheduling.api;

import com.tigtech.misslaura.catalog.application.CatalogService;
import com.tigtech.misslaura.catalog.application.ServiceCommand;
import com.tigtech.misslaura.scheduling.application.BusinessSettingsService;
import com.tigtech.misslaura.scheduling.application.TimeBlockService;
import com.tigtech.misslaura.scheduling.application.AvailabilityExceptionService;
import com.tigtech.misslaura.scheduling.application.WeeklyHoursService;
import com.tigtech.misslaura.scheduling.domain.ExceptionKind;
import com.tigtech.misslaura.scheduling.domain.WeeklyRange;
import com.tigtech.misslaura.support.TestClockConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** "Now" is Monday 2027-01-04 08:00 in Warsaw; the default notice is 12 hours. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestClockConfig.class)
@Transactional
class PublicAvailabilityIT {

    @Autowired
    MockMvc mvc;
    @Autowired
    CatalogService catalog;
    @Autowired
    WeeklyHoursService weeklyHours;
    @Autowired
    AvailabilityExceptionService exceptions;
    @Autowired
    TimeBlockService blocks;
    @Autowired
    BusinessSettingsService settings;

    @BeforeEach
    void data() {
        catalog.create(new ServiceCommand("Braids", "braids", null, 120, 30000, "PLN", "#c2410c", true));
        List<WeeklyRange> week = new ArrayList<>();
        for (DayOfWeek day : List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY)) {
            week.add(new WeeklyRange(day, LocalTime.of(9, 0), LocalTime.of(17, 0)));
        }
        weeklyHours.replaceWeek(week);
    }

    @Test
    void returnsEveryDateWithItsSlotsAsUtcInstants() throws Exception {
        mvc.perform(get("/api/public/availability?service=braids&from=2027-01-04&to=2027-01-06"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serviceSlug").value("braids"))
                .andExpect(jsonPath("$.timeZone").value("Europe/Warsaw"))
                .andExpect(jsonPath("$.durationMinutes").value(120))
                // Monday 08:00 + 12 h notice: the first slot that day is 20:00, which is after closing, so none.
                .andExpect(jsonPath("$.days['2027-01-04']").isEmpty())
                // Tuesday 09:00 Warsaw is 08:00Z; a 2 hour service on a 15 minute grid, last start 15:00.
                .andExpect(jsonPath("$.days['2027-01-05'][0]").value("2027-01-05T08:00:00Z"))
                .andExpect(jsonPath("$.days['2027-01-05']", hasSize(25)))
                .andExpect(jsonPath("$.days['2027-01-05'][24]").value("2027-01-05T14:00:00Z"));
    }

    @Test
    void aBlockedTimeRemovesTheSlotsItTouches() throws Exception {
        // 11:00-17:00 in Warsaw is blocked: only a 2 hour service that ends by 11:00 still fits, i.e. 09:00.
        blocks.create(Instant.parse("2027-01-05T10:00:00Z"), Instant.parse("2027-01-05T16:00:00Z"), "Dentist");

        mvc.perform(get("/api/public/availability?service=braids&from=2027-01-05&to=2027-01-05"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.days['2027-01-05']", hasSize(1)))
                .andExpect(jsonPath("$.days['2027-01-05'][0]").value("2027-01-05T08:00:00Z"));
    }

    @Test
    void aDayWithoutWorkingHoursHasNoSlots() throws Exception {
        mvc.perform(get("/api/public/availability?service=braids&from=2027-01-07&to=2027-01-07"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.days['2027-01-07']").isEmpty());
    }

    @Test
    void daysBeyondTheMaximumAdvanceAreEmpty() throws Exception {
        weeklyHours.replaceWeek(List.of(new WeeklyRange(DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(17, 0))));

        // 2027-01-04 + 60 days = 2027-03-05; the Monday after that is closed for booking.
        mvc.perform(get("/api/public/availability?service=braids&from=2027-03-01&to=2027-03-08"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.days['2027-03-01']", hasSize(25)))
                .andExpect(jsonPath("$.days['2027-03-08']").isEmpty());
    }

    @Test
    void rejectsMoreThan62DaysInOneCall() throws Exception {
        mvc.perform(get("/api/public/availability?service=braids&from=2027-01-01&to=2027-03-04"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        mvc.perform(get("/api/public/availability?service=braids&from=2027-01-01&to=2027-03-03"))
                .andExpect(status().isOk());
    }

    @Test
    void rejectsBadParameters() throws Exception {
        mvc.perform(get("/api/public/availability?service=braids&from=2027-01-05&to=2027-01-04"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/public/availability?service=braids&from=nonsense&to=2027-01-04"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/public/availability?service=braids"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void anUnknownServiceIsNotFound() throws Exception {
        mvc.perform(get("/api/public/availability?service=nope&from=2027-01-05&to=2027-01-05"))
                .andExpect(status().isNotFound());
    }

    @Test
    void businessDetailsArePublic() throws Exception {
        mvc.perform(get("/api/public/business"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Miss Laura"))
                .andExpect(jsonPath("$.timeZone").value("Europe/Warsaw"))
                .andExpect(jsonPath("$.maxAdvanceDays").value(60));
    }

    @Test
    void slotsAreGeneratedFromTheWeeklyScheduleAdjustedByExceptions() throws Exception {
        // Tuesday 2027-01-05 is a day off, Wednesday gets short hours, Thursday (normally closed) an extra shift.
        exceptions.create(null, LocalDate.of(2027, 1, 5), ExceptionKind.DAY_OFF, null, null, "Holiday");
        exceptions.create(null, LocalDate.of(2027, 1, 6), ExceptionKind.CUSTOM_HOURS, LocalTime.of(10, 0), LocalTime.of(12, 0), null);
        exceptions.create(null, LocalDate.of(2027, 1, 7), ExceptionKind.EXTRA_SHIFT, LocalTime.of(14, 0), LocalTime.of(16, 0), null);

        mvc.perform(get("/api/public/availability?service=braids&from=2027-01-05&to=2027-01-07"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.days['2027-01-05']").isEmpty())
                .andExpect(jsonPath("$.days['2027-01-06']", hasSize(1)))
                .andExpect(jsonPath("$.days['2027-01-06'][0]").value("2027-01-06T09:00:00Z"))
                .andExpect(jsonPath("$.days['2027-01-07']", hasSize(1)))
                .andExpect(jsonPath("$.days['2027-01-07'][0]").value("2027-01-07T13:00:00Z"));
    }
}
