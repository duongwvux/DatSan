package vn.datsan.backend.realtime;

import java.util.Set;
import java.util.regex.Pattern;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import vn.datsan.backend.auth.config.AuthProperties;
import vn.datsan.backend.auth.security.SessionJwtAuthenticationConverter;

@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {
    private static final Pattern COURT_TOPIC = Pattern.compile(
            "/topic/courts/[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}/(?:availability/)?[0-9]{4}-[0-9]{2}-[0-9]{2}");
    private static final Set<String> USER_QUEUES = Set.of(
            "/user/queue/bookings", "/user/queue/owner-bookings", "/user/queue/notifications");

    private final AuthProperties auth;
    private final JwtDecoder decoder;
    private final SessionJwtAuthenticationConverter sessions;

    @Override
    public void registerStompEndpoints(StompEndpointRegistry endpoints) {
        endpoints.addEndpoint("/ws").setAllowedOrigins(auth.allowedOrigins().toArray(String[]::new));
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic", "/queue");
        registry.setPreservePublishOrder(true);
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration channel) {
        channel.interceptors(new ChannelInterceptor() {
            @Override
            public Message<?> preSend(Message<?> message, MessageChannel channel) {
                var frame = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
                if (frame == null || frame.getCommand() == null) return message;
                switch (frame.getCommand()) {
                    case CONNECT, STOMP -> {
                        String bearer = frame.getFirstNativeHeader(HttpHeaders.AUTHORIZATION);
                        if (bearer == null || !bearer.startsWith("Bearer ")) {
                            throw new AccessDeniedException("Access token required");
                        }
                        frame.setUser(sessions.convert(decoder.decode(bearer.substring(7))));
                        frame.removeNativeHeader(HttpHeaders.AUTHORIZATION);
                    }
                    case SUBSCRIBE -> {
                        String topic = frame.getDestination();
                        if (frame.getUser() == null || topic == null ||
                                !(COURT_TOPIC.matcher(topic).matches() || USER_QUEUES.contains(topic))) {
                            throw new AccessDeniedException("Subscription denied");
                        }
                    }
                    case DISCONNECT, UNSUBSCRIBE, ACK, NACK -> { }
                    default -> throw new AccessDeniedException("Unsupported client command");
                }
                return message;
            }
        });
    }
}
