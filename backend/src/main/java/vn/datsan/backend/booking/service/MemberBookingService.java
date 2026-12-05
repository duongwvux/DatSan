package vn.datsan.backend.booking.service;

import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import vn.datsan.backend.realtime.CourtAvailabilityChanged;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.datsan.backend.booking.dto.CreateBookingRequest;
import vn.datsan.backend.common.exception.*;
import vn.datsan.backend.user.entity.Role;
import vn.datsan.backend.user.repository.UserRepository;
import vn.datsan.backend.venue.repository.CourtScheduleRepository;
import vn.datsan.backend.venue.service.PricingService;
import static org.springframework.http.HttpStatus.*;

@Service
@RequiredArgsConstructor
public class MemberBookingService {
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final ObjectMapper json;
    private final UserRepository users;
    private final CourtScheduleRepository schedule;
    private final PricingService pricing;
    private final BookingHoldExpiry expiry;
    private final ApplicationEventPublisher events;

    record Place(UUID venueId, String venueName, String venueAddress, String courtName, String sportName) {}
    private record Selection(Place place, PricingService.Price price) {}

    @Transactional
    public Map<String,Object> quote(UUID member, CreateBookingRequest request) {
        checkMember(member);
        Instant now = clock.instant();
        var selected = select(member, request, now, false);
        var midnight = now.atZone(ZONE).toLocalDate().atStartOfDay(ZONE);
        int confirmed = jdbc.queryForObject("""
                select count(*) from bookings where member_account_id=? and status='CONFIRMED'
                and booking_type='MEMBER_BOOKING' and created_at>=? and created_at<?
                """, Integer.class, member, midnight.toOffsetDateTime(), midnight.plusDays(1).toOffsetDateTime());
        return Map.of("courtId", request.courtId(), "startAt", request.startAt(), "endAt", request.endAt(),
                "invoice", selected.price().invoice(), "quotaWarning", confirmed >= 2);
    }

    @Transactional
    public JsonNode create(UUID member, UUID key, CreateBookingRequest request) {
        checkMember(member);
        boolean postgres = Boolean.TRUE.equals(jdbc.execute((ConnectionCallback<Boolean>) c ->
                "PostgreSQL".equals(c.getMetaData().getDatabaseProductName())));
        // A transaction-scoped lock also protects the first request, before a replay row exists.
        if (postgres) {
            UUID scope = UUID.nameUUIDFromBytes((member + "/" + key).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            if (!jdbc.queryForObject("select pg_try_advisory_xact_lock(?)", Boolean.class, scope.getMostSignificantBits()))
                throw new ApiException(CONFLICT, "REQUEST_IN_PROGRESS", "Yêu cầu đang được xử lý.");
        } else {
            jdbc.queryForObject("select id from users where id=? for update", UUID.class, member);
        }
        String body = json.writeValueAsString(request);
        var replay = jdbc.query("""
                select request_body,response_body from booking_create_requests where member_id=? and request_key=?
                """, (r,i) -> {
                    if (!body.equals(r.getString(1)))
                        throw new ApiException(CONFLICT, "IDEMPOTENCY_KEY_REUSED", "Khóa đã dùng cho nội dung khác.");
                    return json.readTree(r.getString(2));
                }, member, key);
        if (!replay.isEmpty()) return replay.getFirst();

        if (jdbc.queryForList("select id from courts where id=? for update", UUID.class, request.courtId()).isEmpty())
            throw new ResourceNotFoundException("Không tìm thấy sân con.");
        Instant now = clock.instant();
        var selected = select(member, request, now, true);
        UUID id = UUID.randomUUID();
        String code = "DS" + id.toString().replace("-", "").toUpperCase(Locale.ROOT);
        var invoice = selected.price().invoice();
        var created = now.atOffset(ZoneOffset.UTC);
        var grace = created.plus(BookingHoldExpiry.HOLD).plus(BookingHoldExpiry.GRACE);
        try {
            jdbc.update("""
                insert into bookings(id,booking_code,court_id,discount_code_id,booking_type,member_account_id,
                created_by_account_id,status,starts_at,ends_at,created_at,hold_started_at,grace_deadline,note)
                values(?,?,?,?,'MEMBER_BOOKING',?,?,'HOLD',?,?,?,?,?,?)
                """, id, code, request.courtId(), selected.price().discountId(), member, member,
                request.startAt().atOffset(ZoneOffset.UTC), request.endAt().atOffset(ZoneOffset.UTC),
                created, created, grace, request.note());
        } catch (org.springframework.dao.DataIntegrityViolationException ex) {
            if (ex.getMostSpecificCause() instanceof java.sql.SQLException sql && "23P01".equals(sql.getSQLState()))
                throw new ApiException(CONFLICT, "BOOKING_SLOT_TAKEN", "Khung giờ đã có người đặt.");
            throw ex;
        }
        String snapshotValue = postgres ? "cast(? as jsonb)" : "? format json";
        jdbc.update("""
                insert into booking_invoices(id,booking_id,subtotal,discount_amount,total_amount,currency,issued_at,pricing_snapshot)
                values(?,?,?,?,?,'VND',?,
                """ + snapshotValue + ")", UUID.randomUUID(), id, invoice.subtotalAmount(), invoice.discountAmount(),
                invoice.totalAmount(), created, json.writeValueAsString(invoice));
        jdbc.update("""
                insert into booking_status_events(id,booking_id,to_status,changed_by_account_id,changed_at)
                values(?,?,'HOLD',?,?)
                """, UUID.randomUUID(), id, member, created);
        var response = json.createObjectNode();
        response.put("id", id.toString()).put("bookingCode", code).put("bookingType","MEMBER_BOOKING")
                .put("courtId",request.courtId().toString()).put("status","HOLD").put("note",request.note())
                .put("startAt",request.startAt().toString()).put("endAt",request.endAt().toString())
                .put("createdAt",now.toString()).put("holdExpiresAt",now.plus(BookingHoldExpiry.HOLD).toString())
                .put("graceExpiresAt",grace.toInstant().toString()).put("resultOverdue",false);
        for (String field : List.of("paidAt","approvalDeadline","confirmedAt","cancelledAt","cancelReason","refund","review"))
            response.putNull(field);
        response.set("invoice", json.valueToTree(invoice));
        response.set("place", json.valueToTree(selected.place()));
        jdbc.update("insert into booking_create_requests(member_id,request_key,request_body,response_body) values(?,?,?,?)",
                member, key, body, response.toString());
        events.publishEvent(new CourtAvailabilityChanged(request.courtId(), request.startAt(), request.endAt(), false));
        return response;
    }

    private void checkMember(UUID member) {
        var user = users.findById(member).orElseThrow(() -> new ApiException(UNAUTHORIZED,"INVALID_TOKEN","Tài khoản không tồn tại."));
        if (!user.isActive()) throw new ApiException(FORBIDDEN,"ACCOUNT_LOCKED","Tài khoản đã bị khóa.");
        if (!user.isEmailVerified()) throw new ApiException(FORBIDDEN,"EMAIL_NOT_VERIFIED","Cần xác thực email trước khi đặt sân.");
        if (!user.getRoles().contains(Role.PLAYER) && !user.getRoles().contains(Role.OWNER))
            throw new ApiException(FORBIDDEN,"ACCESS_DENIED","Tài khoản không có quyền đặt sân.");
    }

    private Selection select(UUID member, CreateBookingRequest r, Instant now, boolean reserve) {
        var start = r.startAt().atZone(ZONE);
        var end = r.endAt().atZone(ZONE);
        Duration duration = Duration.between(start, end);
        if (!aligned(start))
            throw invalid("startAt", "INVALID_DURATION", "Giờ bắt đầu phải theo bước 30 phút.");
        if (!aligned(end) || duration.compareTo(Duration.ofHours(1)) < 0 ||
                duration.compareTo(Duration.ofHours(4)) > 0)
            throw invalid("endAt", "INVALID_DURATION", "Chọn từ 1 đến 4 giờ theo bước 30 phút.");
        if (r.startAt().isBefore(now.plus(Duration.ofHours(3))) || r.startAt().isAfter(now.plus(Duration.ofDays(30))))
            throw invalid("startAt", "BOOKING_WINDOW_INVALID", "Cần đặt trước từ 3 giờ đến 30 ngày.");
        var places = jdbc.query("""
                select v.id,v.name,v.address,c.court_name,s.name,v.owner_account_id,c.status,v.status
                from courts c join venues v on v.id=c.venue_id join sports s on s.id=c.sport_id where c.id=?
                """, (rs,i) -> {
                    if (member.equals(rs.getObject(6,UUID.class)))
                        throw new ApiException(FORBIDDEN,"ACCESS_DENIED","Chủ sân chỉ được tự đặt tại địa điểm khác.");
                    if (!"ACTIVE".equals(rs.getString(7)) || !"ACTIVE".equals(rs.getString(8)))
                        throw new ApiException(CONFLICT,"COURT_UNAVAILABLE","Sân chưa mở đặt lịch.");
                    return new Place(rs.getObject(1,UUID.class),rs.getString(2),rs.getString(3),rs.getString(4),rs.getString(5));
                }, r.courtId());
        if (places.isEmpty()) throw new ResourceNotFoundException("Không tìm thấy sân con.");
        var place = places.getFirst();
        if (jdbc.queryForObject("select count(*) from blacklist_entries where venue_id=? and member_account_id=? and unblocked_at is null",
                Integer.class, place.venueId(),member)>0)
            throw new ApiException(FORBIDDEN,"MEMBER_BLACKLISTED","Thành viên bị chặn tại địa điểm này.");
        var hours = schedule.hoursForDay(r.courtId(),start.getDayOfWeek().getValue()).orElseThrow();
        if (!hours.open() || !start.toLocalDate().equals(end.toLocalDate()) ||
                start.toLocalTime().isBefore(hours.opensAt()) || end.toLocalTime().isAfter(hours.closesAt()))
            throw invalid("startAt","OUTSIDE_OPENING_HOURS","Khoảng đặt nằm ngoài giờ mở cửa.");
        if (!schedule.overlappingBlocks(r.courtId(),r.startAt(),r.endAt()).isEmpty())
            throw new ApiException(CONFLICT,"COURT_UNAVAILABLE","Chủ sân đã chặn khung giờ.");
        expiry.refreshCourt(r.courtId(), r.discountCode(), now);
        if (jdbc.queryForObject("""
                select count(*) from bookings where court_id=? and starts_at<? and ends_at>?
                and status in ('HOLD','PAYMENT_GRACE','PAID','CONFIRMED')
                """, Integer.class,r.courtId(),end.toOffsetDateTime(),start.toOffsetDateTime())>0)
            throw new ApiException(CONFLICT,"BOOKING_SLOT_TAKEN","Khung giờ đã có người đặt.");
        return new Selection(place,pricing.price(r.courtId(),start,end,r.discountCode(),now,reserve));
    }

    private static boolean aligned(ZonedDateTime t) {
        return t.getMinute()%30 == 0 && t.getSecond()==0 && t.getNano()==0;
    }

    private static BusinessValidationException invalid(String field, String code, String message) {
        return new BusinessValidationException(List.of(new FieldErrorResponse(field, code, message)));
    }
}
