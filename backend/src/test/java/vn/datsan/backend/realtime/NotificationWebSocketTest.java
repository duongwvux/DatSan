package vn.datsan.backend.realtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.lang.reflect.Type;
import java.util.UUID;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.datsan.backend.auth.service.SessionService;
import vn.datsan.backend.notification.dto.NotificationResponse;
import vn.datsan.backend.notification.entity.NotificationType;
import vn.datsan.backend.notification.service.NotificationService;
import vn.datsan.backend.payment.PaymentFixture;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class NotificationWebSocketTest {
    private static final String QUEUE = "/user/queue/notifications";

    @LocalServerPort int port;
    @Autowired SessionService sessions;
    @Autowired JdbcTemplate jdbc;
    @Autowired SimpUserRegistry subscribers;
    @Autowired TransactionTemplate transactions;
    @Autowired NotificationService notifications;
    @Autowired ObjectMapper json;

    @Test
    void bellReceivesOnlyCommittedNotificationsOfItsOwnAccount() throws Exception {
        PaymentFixture data = new PaymentFixture(jdbc);
        UUID alice = data.user("Alice", "MEMBER");
        UUID bob = data.user("Bob", "MEMBER");

        var headers = new StompHeaders();
        headers.set("Authorization", "Bearer " + sessions.create(alice).accessToken());
        var client = new WebSocketStompClient(new StandardWebSocketClient());
        var handshake = new WebSocketHttpHeaders();
        handshake.setOrigin("http://localhost:5173");
        var session = client.connectAsync("ws://localhost:" + port + "/ws", handshake, headers,
                new StompSessionHandlerAdapter() {}).get(10, TimeUnit.SECONDS);
        try {
            var received = new LinkedBlockingQueue<byte[]>();
            session.subscribe(QUEUE, new StompFrameHandler() {
                public Type getPayloadType(StompHeaders frame) { return byte[].class; }
                public void handleFrame(StompHeaders frame, Object payload) { received.add((byte[]) payload); }
            });
            await().until(() -> !subscribers.findSubscriptions(s -> QUEUE.equals(s.getDestination())
                    && alice.toString().equals(s.getSession().getUser().getName())).isEmpty());

            transactions.executeWithoutResult(tx -> {
                notifications.notify(alice, NotificationType.SYSTEM, "Bị rollback", "Không được gửi", null, null);
                tx.setRollbackOnly();
            });
            notifications.notify(bob, NotificationType.SYSTEM, "Của Bob", "Không gửi cho Alice", null, null);
            NotificationResponse sent = notifications.notify(
                alice, NotificationType.BOOKING_CONFIRMED, "Chủ sân đã xác nhận", "Đơn DS-1", "/me/bookings/x", null);

            byte[] body = received.poll(5, TimeUnit.SECONDS);
            assertThat(body).isNotNull();
            JsonNode event = json.readTree(body);
            assertThat(event.get("eventId").asString()).isNotBlank();
            assertThat(event.get("notification")).isEqualTo(json.valueToTree(sent));
            assertThat(received.poll(500, TimeUnit.MILLISECONDS)).isNull();
        } finally {
            session.disconnect();
            client.stop();
            jdbc.update("delete from notifications where recipient_account_id in (?, ?)", alice, bob);
        }
    }
}
