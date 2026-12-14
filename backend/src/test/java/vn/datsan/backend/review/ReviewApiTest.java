package vn.datsan.backend.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static vn.datsan.backend.payment.PaymentFixture.as;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;

import jakarta.persistence.EntityManager;

import vn.datsan.backend.review.service.ReviewService;
import vn.datsan.backend.search.SearchFixture;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ReviewApiTest {
    private static final String CREATE = "/api/v1/bookings/{id}/reviews";
    private static final String UPDATE = "/api/v1/reviews/{id}";
    private static final String LIST = "/api/v1/venues/{id}/reviews";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ReviewService reviews;
    @Autowired EntityManager entities;

    SearchFixture data;
    UUID venue;
    UUID court;
    UUID alice;
    UUID bob;

    @BeforeEach
    void setUp() {
        data = new SearchFixture(jdbc);
        venue = data.venue("Sân đánh giá", "Đống Đa", 21.0, 105.8, "ACTIVE");
        court = data.court(venue, data.sport("Cầu lông " + UUID.randomUUID()), "Sân 3", "ACTIVE");
        alice = data.user("Alice");
        bob = data.user("Bob");
    }

    @Test
    void memberReviewsOwnCompletedBookingOnce() throws Exception {
        UUID booking = data.booking(court, alice, "COMPLETED");

        String body = mvc.perform(json(post(CREATE, booking), "{\"rating\":4,\"content\":\"  Sân sạch, đèn sáng  \"}")
                        .with(as(alice)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.startsWith("/api/v1/reviews/")))
                .andExpect(jsonPath("$.bookingId").value(booking.toString()))
                .andExpect(jsonPath("$.venueId").value(venue.toString()))
                .andExpect(jsonPath("$.authorName").value("Alice"))
                .andExpect(jsonPath("$.courtName").value("Sân 3"))
                .andExpect(jsonPath("$.rating").value(4))
                .andExpect(jsonPath("$.content").value("Sân sạch, đèn sáng"))
                .andExpect(jsonPath("$.imageUrls", hasSize(0)))
                .andExpect(jsonPath("$.updatedAt").isEmpty())
                .andReturn().getResponse().getContentAsString();
        String reviewId = JsonPath.read(body, "$.id");
        Instant createdAt = Instant.parse(JsonPath.read(body, "$.createdAt"));
        Instant editableUntil = Instant.parse(JsonPath.read(body, "$.editableUntil"));
        assertThat(Duration.between(createdAt, editableUntil)).isEqualTo(Duration.ofDays(7));

        mvc.perform(json(post(CREATE, booking), "{\"rating\":5}").with(as(alice)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("REVIEW_ALREADY_EXISTS"));

        // F42: chủ sân nhận một thông báo, lần gửi trùng không tạo thêm.
        entities.flush(); // thông báo lưu qua JPA, đọc lại bằng JDBC trong cùng transaction test
        UUID owner = jdbc.queryForObject("select owner_account_id from venues where id = ?", UUID.class, venue);
        assertThat(jdbc.queryForList("""
                select notification_type || ' ' || link from notifications
                where recipient_account_id = ? and booking_id = ?
                """, String.class, owner, booking))
                .containsExactly("REVIEW_CREATED /venues/" + venue);

        // Công khai, kèm điểm trung bình ở trang sân.
        mvc.perform(get(LIST, venue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(reviewId))
                .andExpect(jsonPath("$.items[0].authorName").value("Alice"));
        mvc.perform(get("/api/v1/venues/{id}", venue))
                .andExpect(jsonPath("$.ratingAverage").value(4.0))
                .andExpect(jsonPath("$.ratingCount").value(1));

        assertThat(reviews.findForBooking(booking)).hasValueSatisfying(review -> {
            assertThat(review.id()).hasToString(reviewId);
            assertThat(review.rating()).isEqualTo(4);
            assertThat(review.editableUntil()).isEqualTo(editableUntil);
        });
        assertThat(reviews.findForBooking(UUID.randomUUID())).isEmpty();
    }

    @Test
    void onlyOwnerOfCompletedMemberBookingCanReview() throws Exception {
        UUID completed = data.booking(court, alice, "COMPLETED");
        String valid = "{\"rating\":5,\"content\":\"Tốt\"}";

        mvc.perform(json(post(CREATE, completed), valid)).andExpect(status().isUnauthorized());
        mvc.perform(json(post(CREATE, completed), valid).with(as(bob)))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mvc.perform(json(post(CREATE, UUID.randomUUID()), valid).with(as(alice)))
                .andExpect(status().isNotFound());
        for (String state : new String[]{"CONFIRMED", "NO_SHOW", "CANCELLED"}) {
            mvc.perform(json(post(CREATE, data.booking(court, alice, state)), valid).with(as(alice)))
                    .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("BOOKING_INVALID_STATE"));
        }

        for (String invalid : new String[]{"{}", "{\"rating\":0}", "{\"rating\":6}",
                "{\"rating\":3,\"content\":\"" + "x".repeat(2001) + "\"}"}) {
            mvc.perform(json(post(CREATE, completed), invalid).with(as(alice)))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
        mvc.perform(json(post(CREATE, completed), "{\"rating\":5,\"imageUploadIds\":[\"" + UUID.randomUUID() + "\"]}")
                        .with(as(alice)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("imageUploadIds"))
                .andExpect(jsonPath("$.errors[0].code").value("UPLOAD_NOT_FOUND"));
        mvc.perform(json(post(CREATE, completed), "{\"rating\":5,\"imageUploadIds\":[]}").with(as(alice)))
                .andExpect(status().isCreated());
    }

    @Test
    void authorEditsWithinSevenDays() throws Exception {
        UUID booking = data.booking(court, alice, "COMPLETED");
        UUID review = data.review(booking, alice, 2, Instant.now().minus(Duration.ofDays(6)));

        mvc.perform(json(patch(UPDATE, review), "{\"rating\":5}").with(as(bob)))
                .andExpect(status().isNotFound());
        mvc.perform(json(patch(UPDATE, review), "{\"rating\":5}").with(as(alice)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rating").value(5))
                .andExpect(jsonPath("$.content").value("Sân đẹp"))
                .andExpect(jsonPath("$.updatedAt").isNotEmpty());
        mvc.perform(json(patch(UPDATE, review), "{\"content\":\" Đã sửa \"}").with(as(alice)))
                .andExpect(jsonPath("$.rating").value(5))
                .andExpect(jsonPath("$.content").value("Đã sửa"));
        mvc.perform(json(patch(UPDATE, review), "{\"rating\":9}").with(as(alice)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        UUID expired = data.review(data.booking(court, alice, "COMPLETED"), alice, 2,
                Instant.now().minus(Duration.ofDays(7)).minusSeconds(1));
        mvc.perform(json(patch(UPDATE, expired), "{\"rating\":1}").with(as(alice)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("REVIEW_EDIT_WINDOW_CLOSED"));
    }

    @Test
    void listsVenueReviewsNewestFirstWithPaging() throws Exception {
        Instant now = Instant.now();
        UUID older = data.review(data.booking(court, alice, "COMPLETED"), alice, 5, now.minusSeconds(3600));
        UUID newer = data.review(data.booking(court, bob, "COMPLETED"), bob, 1, now);

        mvc.perform(get(LIST, venue).param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(newer.toString(), older.toString())))
                .andExpect(jsonPath("$.items[0].courtName").value("Sân 3"))
                .andExpect(jsonPath("$.items[0].venueId").value(venue.toString()));
        mvc.perform(get(LIST, venue).param("sort", "rating,desc").param("size", "1"))
                .andExpect(jsonPath("$.items[*].id").value(contains(older.toString())))
                .andExpect(jsonPath("$.totalPages").value(2));
        mvc.perform(get(LIST, venue).param("sort", "authorName,asc"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_QUERY_PARAMETER"));

        UUID hidden = data.venue("Sân ẩn", "Đống Đa", null, null, "HIDDEN");
        mvc.perform(get(LIST, hidden)).andExpect(status().isNotFound());
        mvc.perform(get(LIST, UUID.randomUUID())).andExpect(status().isNotFound());
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
