package vn.datsan.backend.realtime;

import java.lang.reflect.Type;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.simp.stomp.*;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.messaging.WebSocketStompClient;
import tools.jackson.databind.ObjectMapper;
import vn.datsan.backend.auth.service.SessionService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class CourtAvailabilityWebSocketTest {
    @LocalServerPort int port;
    @Autowired SessionService sessions;
    @Autowired JdbcTemplate jdbc;
    @Autowired SimpUserRegistry subscribers;
    @Autowired ApplicationEventPublisher events;
    @Autowired TransactionTemplate transactions;
    @Autowired ObjectMapper json;

    @Test
    void authenticatedSubscriberReceivesOnlyCommittedChangesForLocalCourtDate() throws Exception {
        UUID member = UUID.randomUUID();
        String email = member + "@example.org";
        jdbc.update("""
                insert into users(id,full_name,email,normalized_email,status,created_at,updated_at)
                values(?,'Viewer',?,?,'ACTIVE',now(),now())
                """, member, email, email);
        var headers = new StompHeaders();
        headers.set("Authorization", "Bearer " + sessions.create(member).accessToken());
        var client = new WebSocketStompClient(new StandardWebSocketClient());
        var handshake = new WebSocketHttpHeaders();
        handshake.setOrigin("http://localhost:5173");
        var session = client.connectAsync("ws://localhost:" + port + "/ws", handshake, headers,
                new StompSessionHandlerAdapter() {}).get(10, TimeUnit.SECONDS);
        try {
            var court = UUID.randomUUID();
            String topic = "/topic/courts/" + court + "/availability/2026-12-06";
            var received = new LinkedBlockingQueue<byte[]>();
            session.subscribe(topic, new StompFrameHandler() {
                public Type getPayloadType(StompHeaders headers) { return byte[].class; }
                public void handleFrame(StompHeaders headers, Object payload) { received.add((byte[]) payload); }
            });
            await().until(() -> !subscribers.findSubscriptions(s -> topic.equals(s.getDestination())).isEmpty());
            var start = Instant.parse("2026-12-05T23:00:00Z");
            var end = start.plusSeconds(3600);
            transactions.executeWithoutResult(tx -> {
                events.publishEvent(new CourtAvailabilityChanged(court, start, end, true));
                tx.setRollbackOnly();
            });
            var change = new CourtAvailabilityChanged(court, start, end, false);
            transactions.executeWithoutResult(tx -> events.publishEvent(change));
            var body = received.poll(5, TimeUnit.SECONDS);
            assertThat(body).isNotNull();
            assertThat(json.readTree(body)).isEqualTo(json.valueToTree(change));
        } finally {
            session.disconnect();
            client.stop();
        }
    }
}
