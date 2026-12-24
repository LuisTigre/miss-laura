package com.tigtech.misslaura.scheduling.api;

import com.tigtech.misslaura.support.BookingFixture;
import com.tigtech.misslaura.support.Users;
import org.springframework.context.annotation.Import;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(BookingFixture.class)
@Transactional
class OwnerSchedulingIT {

    @Autowired
    MockMvc mvc;
    @Autowired
    BookingFixture fixture;

    private String groupId() {
        return fixture.group().id().toString();
    }

    @Test
    void fixedSlotsAreReplacedAsAWholePerGroup() throws Exception {
        String group = groupId();
        mvc.perform(put("/api/owner/groups/" + group + "/slots").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"slots": [
                                  {"dayOfWeek": 2, "startTime": "15:00", "endTime": "19:00"},
                                  {"dayOfWeek": 2, "startTime": "10:00", "endTime": "14:00"},
                                  {"dayOfWeek": 1, "startTime": "10:00", "endTime": "16:00"}]}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slots", hasSize(3)))
                .andExpect(jsonPath("$.slots[0].dayOfWeek").value(1))
                .andExpect(jsonPath("$.slots[1].startTime").value("10:00"))
                .andExpect(jsonPath("$.slots[1].endTime").value("14:00"))
                .andExpect(jsonPath("$.slots[2].startTime").value("15:00"))
                .andExpect(jsonPath("$.slots[2].endTime").value("19:00"));

        mvc.perform(put("/api/owner/groups/" + group + "/slots").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"slots\": [{\"dayOfWeek\": 5, \"startTime\": \"11:00\", \"endTime\": \"13:00\"}]}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/owner/groups/" + group + "/slots").with(Users.owner()))
                .andExpect(jsonPath("$.slots", hasSize(1)))
                .andExpect(jsonPath("$.slots[0].dayOfWeek").value(5));
    }

    @Test
    void invalidSlotsAndWindowsAreRejected() throws Exception {
        String group = groupId();
        mvc.perform(put("/api/owner/groups/" + group + "/slots").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"slots\": [{\"dayOfWeek\": 9, \"startTime\": \"10:00\", \"endTime\": \"12:00\"}]}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/owner/groups/" + group + "/slots").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"slots\": [{\"dayOfWeek\": 2, \"startTime\": \"ten\", \"endTime\": \"12:00\"}]}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/owner/groups/" + group + "/slots").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"slots\": [{\"dayOfWeek\": 2, \"startTime\": \"10:00\"}]}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/owner/groups/" + group + "/slots").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"slots\": [{\"dayOfWeek\": 2, \"startTime\": \"14:00\", \"endTime\": \"10:00\"}]}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/owner/groups/" + group + "/slots").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"slots": [
                                  {"dayOfWeek": 2, "startTime": "10:00", "endTime": "16:00"},
                                  {"dayOfWeek": 2, "startTime": "15:00", "endTime": "19:00"}]}"""))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/owner/groups/" + group + "/open-windows").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"windows": [
                                  {"dayOfWeek": 2, "startTime": "09:00", "endTime": "13:00"},
                                  {"dayOfWeek": 2, "startTime": "12:00", "endTime": "18:00"}]}"""))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/owner/groups/" + group + "/open-windows").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"windows\": [{\"dayOfWeek\": 2, \"startTime\": \"13:00\", \"endTime\": \"09:00\"}]}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/owner/groups/00000000-0000-0000-0000-000000000000/slots").with(Users.owner())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"slots\": []}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void openWindowsAllowSeveralRangesPerDay() throws Exception {
        String group = groupId();
        mvc.perform(put("/api/owner/groups/" + group + "/open-windows").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"windows": [
                                  {"dayOfWeek": 2, "startTime": "14:00", "endTime": "18:00"},
                                  {"dayOfWeek": 2, "startTime": "09:00", "endTime": "13:00"}]}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.windows", hasSize(2)))
                .andExpect(jsonPath("$.windows[0].startTime").value("09:00"));
        mvc.perform(get("/api/owner/groups/" + group + "/open-windows").with(Users.owner()))
                .andExpect(jsonPath("$.windows", hasSize(2)));
    }

    @Test
    void dateOverridesAreUpsertedListedAndDeleted() throws Exception {
        String group = groupId();
        mvc.perform(put("/api/owner/slot-overrides").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"date\": \"2027-01-05\", \"groupId\": \"" + group + "\", \"closed\": false, \"startTimes\": [\"10:00\", \"15:00\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.startTimes", hasSize(2)));
        String replaced = mvc.perform(put("/api/owner/slot-overrides").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"date\": \"2027-01-05\", \"groupId\": \"" + group + "\", \"closed\": true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.closed").value(true))
                .andReturn().getResponse().getContentAsString();
        mvc.perform(put("/api/owner/slot-overrides").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"date\": \"2027-01-05\", \"closed\": true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.groupId").doesNotExist());

        mvc.perform(get("/api/owner/slot-overrides?from=2027-01-01&to=2027-01-31&groupId=" + group).with(Users.owner()))
                .andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(get("/api/owner/slot-overrides?from=2027-02-01&to=2027-02-28").with(Users.owner()))
                .andExpect(jsonPath("$", hasSize(0)));

        String id = replaced.replaceAll(".*\"id\":\"([^\"]+)\".*", "$1");
        mvc.perform(delete("/api/owner/slot-overrides/" + id).with(Users.owner())).andExpect(status().isNoContent());
        mvc.perform(delete("/api/owner/slot-overrides/" + id).with(Users.owner())).andExpect(status().isNotFound());
    }

    @Test
    void anOpenDayNeedsAtLeastOneStartTime() throws Exception {
        mvc.perform(put("/api/owner/slot-overrides").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"date\": \"2027-01-05\", \"closed\": false, \"startTimes\": []}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void calendarsAreListedWithTheGroupsTheyServeAndCannotBeArchivedWhileInUse() throws Exception {
        var calendar = fixture.calendar();
        fixture.group();

        mvc.perform(get("/api/owner/calendars").with(Users.owner()))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].groups", hasSize(1)));

        String created = mvc.perform(post("/api/owner/calendars").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Team B\", \"color\": \"#0f766e\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.groups", hasSize(0)))
                .andReturn().getResponse().getContentAsString();
        String teamB = created.replaceAll(".*\"id\":\"([^\"]+)\".*", "$1");

        mvc.perform(put("/api/owner/calendars/" + calendar.id()).with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Miss Laura\", \"active\": false}"))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/owner/calendars/" + teamB).with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Team B\", \"active\": false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
    }

    @Test
    void timeBlocksCanBeCreatedListedForARangeAndDeleted() throws Exception {
        String created = mvc.perform(post("/api/owner/time-blocks").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"startAt\": \"2027-01-10T00:00:00Z\", \"endAt\": \"2027-01-11T00:00:00Z\", \"reason\": \"Day off\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reason").value("Day off"))
                .andReturn().getResponse().getContentAsString();
        String id = created.replaceAll(".*\"id\":\"([^\"]+)\".*", "$1");

        mvc.perform(get("/api/owner/time-blocks?from=2027-01-09T00:00:00Z&to=2027-01-10T12:00:00Z").with(Users.owner()))
                .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/owner/time-blocks?from=2027-01-11T00:00:00Z&to=2027-01-12T00:00:00Z").with(Users.owner()))
                .andExpect(jsonPath("$", hasSize(0)));

        mvc.perform(delete("/api/owner/time-blocks/" + id).with(Users.owner())).andExpect(status().isNoContent());
        mvc.perform(delete("/api/owner/time-blocks/" + id).with(Users.owner())).andExpect(status().isNotFound());
    }

    @Test
    void aTimeBlockMustEndAfterItStarts() throws Exception {
        mvc.perform(post("/api/owner/time-blocks").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"startAt\": \"2027-01-10T10:00:00Z\", \"endAt\": \"2027-01-10T10:00:00Z\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/owner/time-blocks").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"startAt\": \"2027-01-10T10:00:00Z\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void settingsAreReadAndUpdatedAndShownOnThePublicPage() throws Exception {
        mvc.perform(get("/api/owner/settings").with(Users.owner()))
                .andExpect(jsonPath("$.slotIntervalMinutes").value(15))
                .andExpect(jsonPath("$.minNoticeMinutes").value(720))
                .andExpect(jsonPath("$.maxAdvanceDays").value(60))
                .andExpect(jsonPath("$.bufferMinutes").value(0))
                .andExpect(jsonPath("$.cancellationNoticeHours").value(24))
                .andExpect(jsonPath("$.showPrices").value(true))
                .andExpect(jsonPath("$.serviceSelection").value("TIME_ONLY"))
                .andExpect(jsonPath("$.timeOnlyDurationMinutes").value(360));

        mvc.perform(put("/api/owner/settings").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"businessName": "Miss Laura Braids", "timeZone": "Europe/Warsaw", "slotIntervalMinutes": 30,
                                 "minNoticeMinutes": 60, "maxAdvanceDays": 90, "bufferMinutes": 15, "cancellationNoticeHours": 48,
                                 "bookingIntro": "Book your braids", "contactPhone": "+48 600 100 200", "instagramHandle": "misslaura",
                                 "showPrices": false, "serviceSelection": "CLIENT_CHOOSES", "timeOnlyDurationMinutes": 90}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slotIntervalMinutes").value(30))
                .andExpect(jsonPath("$.showPrices").value(false))
                .andExpect(jsonPath("$.serviceSelection").value("CLIENT_CHOOSES"))
                .andExpect(jsonPath("$.timeOnlyDurationMinutes").value(90));

        mvc.perform(get("/api/public/business"))
                .andExpect(jsonPath("$.name").value("Miss Laura Braids"))
                .andExpect(jsonPath("$.intro").value("Book your braids"))
                .andExpect(jsonPath("$.contactPhone").value("+48 600 100 200"))
                .andExpect(jsonPath("$.maxAdvanceDays").value(90))
                .andExpect(jsonPath("$.cancellationNoticeHours").value(48));
    }

    @Test
    void settingsAreValidated() throws Exception {
        String base = """
                {"businessName": "%s", "timeZone": "%s", "slotIntervalMinutes": %d, "minNoticeMinutes": 0,
                 "maxAdvanceDays": 60, "bufferMinutes": 0, "cancellationNoticeHours": 24}""";
        mvc.perform(put("/api/owner/settings").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content(base.formatted("", "Europe/Warsaw", 15)))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/owner/settings").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content(base.formatted("Laura", "Mars/Olympus", 15)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Unknown time zone."));
        mvc.perform(put("/api/owner/settings").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content(base.formatted("Laura", "Europe/Warsaw", 1)))
                .andExpect(status().isBadRequest());
    }
}
