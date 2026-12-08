package vn.datsan.backend.notification;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static vn.datsan.backend.payment.PaymentFixture.as;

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
import org.springframework.transaction.annotation.Transactional;

import vn.datsan.backend.notification.dto.NotificationResponse;
import vn.datsan.backend.notification.entity.NotificationType;
import vn.datsan.backend.notification.service.NotificationService;
import vn.datsan.backend.payment.PaymentFixture;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class NotificationApiTest {
    private static final String URL = "/api/v1/notifications";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired NotificationService notifications;

    UUID alice;
    UUID bob;

    @BeforeEach
    void setUp() {
        PaymentFixture data = new PaymentFixture(jdbc);
        alice = data.user("Alice", "MEMBER");
        bob = data.user("Bob", "MEMBER");
    }

    @Test
    void listsOwnNotificationsNewestFirstWithUnreadCount() throws Exception {
        notifications.notify(alice, NotificationType.SYSTEM, "Một", "Nội dung 1", null, null);
        jdbc.update("update notifications set created_at = created_at - interval '2' minute where recipient_account_id = ?", alice);
        notifications.notify(alice, NotificationType.BOOKING_PAID, "Hai", "Nội dung 2", "/me/bookings/x", null);
        NotificationResponse newest = notifications.notify(
            alice, NotificationType.REFUND_UPDATED, "Ba", "Nội dung 3", null, null);
        notifications.notify(bob, NotificationType.SYSTEM, "Của Bob", "Không hiện cho Alice", null, null);

        mvc.perform(get(URL).param("page", "0").param("size", "2").param("sort", "createdAt,desc").with(as(alice)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items", hasSize(2)))
            .andExpect(jsonPath("$.totalElements").value(3))
            .andExpect(jsonPath("$.totalPages").value(2))
            .andExpect(jsonPath("$.unreadCount").value(3))
            .andExpect(jsonPath("$.items[0].title").value("Ba"))
            .andExpect(jsonPath("$.items[0].body").value("Nội dung 3"))
            .andExpect(jsonPath("$.items[0].type").value("REFUND_UPDATED"))
            .andExpect(jsonPath("$.items[0].read").value(false))
            .andExpect(jsonPath("$.items[?(@.title == 'Của Bob')]").isEmpty());

        mvc.perform(patch(URL + "/{id}", newest.id()).with(as(alice))
                .contentType(MediaType.APPLICATION_JSON).content("{\"read\":true}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.read").value(true));
        mvc.perform(get(URL).with(as(alice)))
            .andExpect(jsonPath("$.unreadCount").value(2));
    }

    @Test
    void cannotTouchOthersNotificationsOrSendInvalidInput() throws Exception {
        NotificationResponse mine = notifications.notify(alice, NotificationType.SYSTEM, "Tiêu đề", "Nội dung", null, null);

        mvc.perform(get(URL)).andExpect(status().isUnauthorized());
        mvc.perform(patch(URL + "/{id}", mine.id()).with(as(bob))
                .contentType(MediaType.APPLICATION_JSON).content("{\"read\":true}"))
            .andExpect(status().isNotFound());
        mvc.perform(patch(URL + "/{id}", mine.id()).with(as(alice))
                .contentType(MediaType.APPLICATION_JSON).content("{\"read\":false}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mvc.perform(get(URL).param("size", "101").with(as(alice)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("INVALID_QUERY_PARAMETER"));
        mvc.perform(get(URL).param("sort", "title,asc").with(as(alice)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("INVALID_QUERY_PARAMETER"));
    }
}
