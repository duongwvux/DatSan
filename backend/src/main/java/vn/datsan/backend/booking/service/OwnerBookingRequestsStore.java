package vn.datsan.backend.booking.service;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import lombok.RequiredArgsConstructor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.datsan.backend.common.exception.ApiException;
import static org.springframework.http.HttpStatus.CONFLICT;

@Component
@RequiredArgsConstructor
class OwnerBookingRequestsStore {
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    JsonNode execute(UUID actor, String route, UUID key, Object request, Supplier<JsonNode> action) {
        boolean postgres = Boolean.TRUE.equals(jdbc.execute((ConnectionCallback<Boolean>) connection ->
                "PostgreSQL".equals(connection.getMetaData().getDatabaseProductName())));
        if (postgres) {
            var scope = UUID.nameUUIDFromBytes((actor + "/" + route + "/" + key).getBytes(StandardCharsets.UTF_8));
            if (!jdbc.queryForObject("select pg_try_advisory_xact_lock(?)", Boolean.class, scope.getMostSignificantBits()))
                throw new ApiException(CONFLICT,"REQUEST_IN_PROGRESS","Yêu cầu đang được xử lý.");
        } else {
            jdbc.queryForObject("select id from users where id=? for update", UUID.class, actor);
        }
        String body = json.writeValueAsString(request);
        var saved = jdbc.query("""
                select request_body,response_body from owner_booking_requests where owner_id=? and route=? and request_key=?
                """, (rs,i) -> {
            if (!body.equals(rs.getString(1)))
                throw new ApiException(CONFLICT,"IDEMPOTENCY_KEY_REUSED","Khóa đã dùng cho nội dung khác.");
            return json.readTree(rs.getString(2));
        }, actor, route, key);
        if (!saved.isEmpty()) return saved.getFirst();
        var response = action.get();
        jdbc.update("""
                insert into owner_booking_requests(owner_id,route,request_key,request_body,response_body) values(?,?,?,?,?)
                """,actor,route,key,body,json.writeValueAsString(response));
        return response;
    }
}
