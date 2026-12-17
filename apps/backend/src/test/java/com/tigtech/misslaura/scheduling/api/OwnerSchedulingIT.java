package com.tigtech.misslaura.scheduling.api;

import com.tigtech.misslaura.support.Users;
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
@Transactional
class OwnerSchedulingIT {

    @Autowired
    MockMvc mvc;

    @Test
    void weeklyHoursAreReplacedAsAWholeWithSeveralRangesPerDay() throws Exception {
        mvc.perform(put("/api/owner/weekly-hours").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"ranges": [
                                  {"dayOfWeek": 2, "startTime": "14:00", "endTime": "18:00"},
                                  {"dayOfWeek": 2, "startTime": "09:00", "endTime": "13:00"},
                                  {"dayOfWeek": 1, "startTime": "10:00", "endTime": "16:00"}]}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ranges", hasSize(3)))
                .andExpect(jsonPath("$.ranges[0].dayOfWeek").value(1))
                .andExpect(jsonPath("$.ranges[1].startTime").value("09:00"))
                .andExpect(jsonPath("$.ranges[2].startTime").value("14:00"));

        mvc.perform(put("/api/owner/weekly-hours").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ranges\": [{\"dayOfWeek\": 5, \"startTime\": \"09:00\", \"endTime\": \"12:00\"}]}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/owner/weekly-hours").with(Users.owner()))
                .andExpect(jsonPath("$.ranges", hasSize(1)))
                .andExpect(jsonPath("$.ranges[0].dayOfWeek").value(5));
    }

    @Test
    void overlappingOrBackwardsRangesAreRejected() throws Exception {
        mvc.perform(put("/api/owner/weekly-hours").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"ranges": [
                                  {"dayOfWeek": 2, "startTime": "09:00", "endTime": "13:00"},
                                  {"dayOfWeek": 2, "startTime": "12:00", "endTime": "18:00"}]}"""))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/owner/weekly-hours").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ranges\": [{\"dayOfWeek\": 2, \"startTime\": \"13:00\", \"endTime\": \"09:00\"}]}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/owner/weekly-hours").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ranges\": [{\"dayOfWeek\": 9, \"startTime\": \"09:00\", \"endTime\": \"13:00\"}]}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/owner/weekly-hours").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ranges\": [{\"dayOfWeek\": 2, \"startTime\": \"nine\", \"endTime\": \"13:00\"}]}"))
                .andExpect(status().isBadRequest());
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
                .andExpect(jsonPath("$.cancellationNoticeHours").value(24));

        mvc.perform(put("/api/owner/settings").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"businessName": "Miss Laura Braids", "timeZone": "Europe/Warsaw", "slotIntervalMinutes": 30,
                                 "minNoticeMinutes": 60, "maxAdvanceDays": 90, "bufferMinutes": 15, "cancellationNoticeHours": 48,
                                 "bookingIntro": "Book your braids", "contactPhone": "+48 600 100 200", "instagramHandle": "misslaura"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slotIntervalMinutes").value(30));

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

    @Test
    void availabilityExceptionsAreCreatedListedForARangeAndDeleted() throws Exception {
        mvc.perform(get("/api/owner/staff").with(Users.owner()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        String created = mvc.perform(post("/api/owner/availability-exceptions").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"date\": \"2027-01-11\", \"kind\": \"CUSTOM_HOURS\", \"startTime\": \"10:00\", \"endTime\": \"14:00\", \"reason\": \"Short day\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.kind").value("CUSTOM_HOURS"))
                .andExpect(jsonPath("$.startTime").value("10:00"))
                .andExpect(jsonPath("$.reason").value("Short day"))
                .andReturn().getResponse().getContentAsString();
        String id = created.replaceAll(".*\"id\":\"([^\"]+)\".*", "$1");
        mvc.perform(post("/api/owner/availability-exceptions").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"date\": \"2027-01-17\", \"kind\": \"DAY_OFF\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.startTime").doesNotExist());

        mvc.perform(get("/api/owner/availability-exceptions?from=2027-01-10&to=2027-01-12").with(Users.owner()))
                .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/owner/availability-exceptions?from=2027-01-01&to=2027-01-31").with(Users.owner()))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].date").value("2027-01-11"))
                .andExpect(jsonPath("$[1].kind").value("DAY_OFF"));

        mvc.perform(delete("/api/owner/availability-exceptions/" + id).with(Users.owner())).andExpect(status().isNoContent());
        mvc.perform(delete("/api/owner/availability-exceptions/" + id).with(Users.owner())).andExpect(status().isNotFound());
        mvc.perform(get("/api/owner/availability-exceptions?from=2027-01-01&to=2027-01-31").with(Users.owner()))
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void invalidAvailabilityExceptionsAreRejected() throws Exception {
        String url = "/api/owner/availability-exceptions";
        mvc.perform(post(url).with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"date\": \"2027-01-11\", \"kind\": \"EXTRA_SHIFT\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post(url).with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"date\": \"2027-01-11\", \"kind\": \"EXTRA_SHIFT\", \"startTime\": \"14:00\", \"endTime\": \"10:00\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post(url).with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"date\": \"2027-01-11\", \"kind\": \"DAY_OFF\", \"startTime\": \"10:00\", \"endTime\": \"14:00\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post(url).with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"date\": \"2027-01-11\", \"kind\": \"EXTRA_SHIFT\", \"startTime\": \"ten\", \"endTime\": \"14:00\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post(url).with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"date\": \"2027-01-11\", \"kind\": \"HOLIDAY\"}"))
                .andExpect(status().isBadRequest());

        String shift = "{\"date\": \"2027-01-11\", \"kind\": \"EXTRA_SHIFT\", \"startTime\": \"%s\", \"endTime\": \"%s\"}";
        mvc.perform(post(url).with(Users.owner()).contentType(MediaType.APPLICATION_JSON).content(shift.formatted("10:00", "12:00")))
                .andExpect(status().isCreated());
        mvc.perform(post(url).with(Users.owner()).contentType(MediaType.APPLICATION_JSON).content(shift.formatted("11:00", "13:00")))
                .andExpect(status().isConflict());

        String dayOff = "{\"date\": \"2027-01-12\", \"kind\": \"DAY_OFF\"}";
        mvc.perform(post(url).with(Users.owner()).contentType(MediaType.APPLICATION_JSON).content(dayOff))
                .andExpect(status().isCreated());
        mvc.perform(post(url).with(Users.owner()).contentType(MediaType.APPLICATION_JSON).content(dayOff))
                .andExpect(status().isConflict());

        mvc.perform(get(url + "?from=2027-02-01&to=2027-01-01").with(Users.owner())).andExpect(status().isBadRequest());
        mvc.perform(get(url + "?staffId=" + java.util.UUID.randomUUID() + "&from=2027-01-01&to=2027-01-31").with(Users.owner()))
                .andExpect(status().isNotFound());
    }
}
