package com.tigtech.misslaura.booking.api;

import com.tigtech.misslaura.booking.application.AppointmentManagementService;
import com.tigtech.misslaura.booking.application.OwnerBookingCommand;
import com.tigtech.misslaura.booking.domain.AppointmentStatus;
import com.tigtech.misslaura.booking.domain.AppointmentView;
import com.tigtech.misslaura.catalog.application.CatalogService;
import com.tigtech.misslaura.catalog.application.ServiceCommand;
import com.tigtech.misslaura.catalog.domain.ServiceView;
import com.tigtech.misslaura.notifications.application.NotificationTestConfig;
import com.tigtech.misslaura.scheduling.application.WeeklyHoursService;
import com.tigtech.misslaura.scheduling.domain.WeeklyRange;
import com.tigtech.misslaura.support.MutableClock;
import com.tigtech.misslaura.support.TestClockConfig;
import com.tigtech.misslaura.support.Users;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestClockConfig.class, NotificationTestConfig.class})
@Transactional
class ReviewIT {

    @Autowired
    MockMvc mvc;
    @Autowired
    CatalogService catalog;
    @Autowired
    WeeklyHoursService weeklyHours;
    @Autowired
    AppointmentManagementService management;
    @Autowired
    MutableClock clock;

    private ServiceView braids;
    private int day;

    @BeforeEach
    void data() {
        clock.set(TestClockConfig.DEFAULT_NOW);
        braids = catalog.create(new ServiceCommand("Braids", "braids", null, 120, 30000, "PLN", "#c2410c", true));
        List<WeeklyRange> week = new ArrayList<>();
        for (DayOfWeek d : DayOfWeek.values()) {
            week.add(new WeeklyRange(d, LocalTime.of(9, 0), LocalTime.of(17, 0)));
        }
        weeklyHours.replaceWeek(week);
        day = 5;
    }

    private AppointmentView booked(String name, boolean completed) {
        AppointmentView a = management.create(new OwnerBookingCommand(braids.id(), Instant.parse("2027-01-%02dT08:00:00Z".formatted(day++)), null,
                name, "+48 600 100 2%02d".formatted(day), name.split(" ")[0].toLowerCase() + "@example.com", null, null, null));
        return completed ? management.changeStatus(a.id(), AppointmentStatus.COMPLETED) : a;
    }

    private String review(String token, int rating, String comment) {
        return """
                {"rating": %d, "comment": %s}
                """.formatted(rating, comment == null ? "null" : "\"" + comment + "\"");
    }

    @Test
    void aFinishedVisitCanBeReviewedOnceThroughItsLink() throws Exception {
        AppointmentView visit = booked("Anna Kowalska", true);

        mvc.perform(get("/api/public/reviews/" + visit.cancelToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canReview").value(true))
                .andExpect(jsonPath("$.serviceName").value("Braids"))
                .andExpect(jsonPath("$.clientFirstName").value("Anna"));

        mvc.perform(post("/api/public/reviews/" + visit.cancelToken()).contentType(MediaType.APPLICATION_JSON).content(review(visit.cancelToken(), 5, "  Lovely!  ")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rating").value(5))
                .andExpect(jsonPath("$.comment").value("Lovely!"))
                .andExpect(jsonPath("$.authorName").value("Anna"));

        mvc.perform(post("/api/public/reviews/" + visit.cancelToken()).contentType(MediaType.APPLICATION_JSON).content(review(visit.cancelToken(), 1, null)))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/public/reviews/" + visit.cancelToken()))
                .andExpect(jsonPath("$.canReview").value(false))
                .andExpect(jsonPath("$.existing.rating").value(5));
    }

    @Test
    void aVisitThatHasNotHappenedCannotBeReviewed() throws Exception {
        AppointmentView upcoming = booked("Anna Kowalska", false);

        mvc.perform(get("/api/public/reviews/" + upcoming.cancelToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canReview").value(false))
                .andExpect(jsonPath("$.notReviewableReason").isNotEmpty());
        mvc.perform(post("/api/public/reviews/" + upcoming.cancelToken()).contentType(MediaType.APPLICATION_JSON).content(review(upcoming.cancelToken(), 5, null)))
                .andExpect(status().isConflict());
    }

    @Test
    void anUnknownLinkIsNotFound() throws Exception {
        mvc.perform(get("/api/public/reviews/nope")).andExpect(status().isNotFound());
        mvc.perform(post("/api/public/reviews/nope").contentType(MediaType.APPLICATION_JSON).content(review("nope", 5, null)))
                .andExpect(status().isNotFound());
    }

    @Test
    void theRatingAndTheLengthAreChecked() throws Exception {
        AppointmentView visit = booked("Anna Kowalska", true);

        for (int bad : new int[]{0, 6, -1}) {
            mvc.perform(post("/api/public/reviews/" + visit.cancelToken()).contentType(MediaType.APPLICATION_JSON).content(review(visit.cancelToken(), bad, null)))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(post("/api/public/reviews/" + visit.cancelToken()).contentType(MediaType.APPLICATION_JSON)
                        .content(review(visit.cancelToken(), 4, "x".repeat(1001))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void thePublicListShowsFirstNamesAndTheAverageButNothingPrivate() throws Exception {
        AppointmentView anna = booked("Anna Kowalska", true);
        AppointmentView ewa = booked("Ewa Lis", true);
        mvc.perform(post("/api/public/reviews/" + anna.cancelToken()).contentType(MediaType.APPLICATION_JSON).content(review(null, 5, "Great")));
        clock.set(TestClockConfig.DEFAULT_NOW.plusSeconds(60));
        mvc.perform(post("/api/public/reviews/" + ewa.cancelToken()).contentType(MediaType.APPLICATION_JSON).content(review(null, 4, null)));

        mvc.perform(get("/api/public/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(2))
                .andExpect(jsonPath("$.average").value(4.5))
                .andExpect(jsonPath("$.reviews", hasSize(2)))
                .andExpect(jsonPath("$.reviews[0].authorName").value("Ewa"))
                .andExpect(jsonPath("$.reviews[0].comment").value(nullValue()))
                .andExpect(jsonPath("$.reviews[1].comment").value("Great"))
                .andExpect(jsonPath("$.reviews[0].clientName").doesNotExist())
                .andExpect(jsonPath("$.reviews[0].appointmentId").doesNotExist())
                .andExpect(jsonPath("$.reviews[0].hidden").doesNotExist());
        mvc.perform(get("/api/public/reviews?limit=1")).andExpect(jsonPath("$.reviews", hasSize(1))).andExpect(jsonPath("$.count").value(2));
    }

    @Test
    void withNoReviewsTheAverageIsZero() throws Exception {
        mvc.perform(get("/api/public/reviews"))
                .andExpect(jsonPath("$.count").value(0))
                .andExpect(jsonPath("$.average").value(0.0))
                .andExpect(jsonPath("$.reviews", hasSize(0)));
    }

    @Test
    void theOwnerCanHideAReviewAndItLeavesThePublicPageAndTheAverage() throws Exception {
        AppointmentView anna = booked("Anna Kowalska", true);
        AppointmentView ewa = booked("Ewa Lis", true);
        mvc.perform(post("/api/public/reviews/" + anna.cancelToken()).contentType(MediaType.APPLICATION_JSON).content(review(null, 5, null)));
        mvc.perform(post("/api/public/reviews/" + ewa.cancelToken()).contentType(MediaType.APPLICATION_JSON).content(review(null, 1, "Too slow")));
        String hiddenId = firstIdWithRating(1);

        mvc.perform(put("/api/owner/reviews/" + hiddenId + "/visibility").with(Users.owner()).contentType(MediaType.APPLICATION_JSON).content("{\"hidden\": true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hidden").value(true));

        mvc.perform(get("/api/public/reviews"))
                .andExpect(jsonPath("$.count").value(1))
                .andExpect(jsonPath("$.average").value(5.0))
                .andExpect(jsonPath("$.reviews", hasSize(1)));
        mvc.perform(get("/api/owner/reviews").with(Users.owner()))
                .andExpect(jsonPath("$.visibleCount").value(1))
                .andExpect(jsonPath("$.hiddenCount").value(1))
                .andExpect(jsonPath("$.reviews", hasSize(2)))
                .andExpect(jsonPath("$.reviews[?(@.hidden == true)].clientName").value("Ewa Lis"));

        mvc.perform(put("/api/owner/reviews/" + hiddenId + "/visibility").with(Users.owner()).contentType(MediaType.APPLICATION_JSON).content("{\"hidden\": false}"))
                .andExpect(jsonPath("$.hidden").value(false));
        mvc.perform(get("/api/public/reviews")).andExpect(jsonPath("$.count").value(2)).andExpect(jsonPath("$.average").value(3.0));
    }

    @Test
    void theOwnerReplyShowsPublicallyAndAnEmptyReplyRemovesIt() throws Exception {
        AppointmentView anna = booked("Anna Kowalska", true);
        mvc.perform(post("/api/public/reviews/" + anna.cancelToken()).contentType(MediaType.APPLICATION_JSON).content(review(null, 5, "Great")));
        String id = firstIdWithRating(5);

        mvc.perform(put("/api/owner/reviews/" + id + "/reply").with(Users.owner()).contentType(MediaType.APPLICATION_JSON).content("{\"reply\": \" Thank you, Anna! \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ownerReply").value("Thank you, Anna!"));
        mvc.perform(get("/api/public/reviews")).andExpect(jsonPath("$.reviews[0].ownerReply").value("Thank you, Anna!"))
                .andExpect(jsonPath("$.reviews[0].ownerRepliedAt").isNotEmpty());

        mvc.perform(put("/api/owner/reviews/" + id + "/reply").with(Users.owner()).contentType(MediaType.APPLICATION_JSON).content("{\"reply\": \"  \"}"))
                .andExpect(jsonPath("$.ownerReply").value(nullValue()));
        mvc.perform(put("/api/owner/reviews/" + id + "/reply").with(Users.owner()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"reply\": \"" + "y".repeat(1001) + "\"}")).andExpect(status().isBadRequest());
    }

    @Test
    void ownerActionsOnAnUnknownReviewAreNotFound() throws Exception {
        String id = UUID.randomUUID().toString();
        mvc.perform(put("/api/owner/reviews/" + id + "/visibility").with(Users.owner()).contentType(MediaType.APPLICATION_JSON).content("{\"hidden\": true}"))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/owner/reviews/" + id + "/reply").with(Users.owner()).contentType(MediaType.APPLICATION_JSON).content("{\"reply\": \"hi\"}"))
                .andExpect(status().isNotFound());
    }

    private String firstIdWithRating(int rating) throws Exception {
        String body = mvc.perform(get("/api/owner/reviews").with(Users.owner())).andReturn().getResponse().getContentAsString();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\{\"id\":\"([^\"]+)\"[^{}]*?\"rating\":" + rating + "[,}]").matcher(body);
        if (!m.find()) {
            throw new AssertionError("No review with rating " + rating + " in " + body);
        }
        return m.group(1);
    }
}
