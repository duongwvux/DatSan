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
import vn.datsan.backend.booking.entity.BookingStatus;
import vn.datsan.backend.booking.repository.BookingSnapshotRepository;
import vn.datsan.backend.common.exception.*;
import vn.datsan.backend.payment.entity.RefundReason;
import vn.datsan.backend.payment.service.RefundService;
import vn.datsan.backend.user.entity.Role;
import vn.datsan.backend.user.repository.UserRepository;
import static org.springframework.http.HttpStatus.*;

@Service
@RequiredArgsConstructor
public class MemberBookingService {
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final ObjectMapper json;
    private final UserRepository users;
    private final BookingCheckout checkout;
    private final ApplicationEventPublisher events;
    private final BookingHoldExpiry expiry;
    private final BookingSnapshotRepository snapshots;
    private final BookingStateChanges changes;
    private final RefundService refunds;
    private final BookingViews views;

    @Transactional
    public JsonNode cancel(UUID member, UUID id, String reason) {
        var owned = jdbc.queryForList("""
                select id from bookings where id=? and member_account_id=? and booking_type='MEMBER_BOOKING' for update
                """, UUID.class, id, member);
        if (owned.isEmpty()) throw new ResourceNotFoundException("Không tìm thấy đơn.");

        Instant now = clock.instant();
        expiry.refreshMemberBooking(member, id, now);
        var booking = snapshots.findById(id).orElseThrow();
        boolean needsRefund = switch (booking.status()) {
            case HOLD, PAYMENT_GRACE -> false;
            case PAID, CONFIRMED -> true;
            default -> throw new ApiException(CONFLICT, "BOOKING_INVALID_STATE", "Trạng thái đơn không cho phép hủy.");
        };
        if (needsRefund && now.isAfter(booking.startsAt().minus(Duration.ofHours(12)))) {
            throw new ApiException(CONFLICT, "BOOKING_CANCELLATION_WINDOW_CLOSED", "Đã quá mốc 12 giờ trước giờ chơi.");
        }
        String note = reason == null || reason.isBlank() ? null : reason.strip();
        changes.cancel(booking, BookingStatus.CANCELLED, member, RefundReason.MEMBER_CANCELLED.name(), note, now);
        if (needsRefund) refunds.open(id, RefundReason.MEMBER_CANCELLED);
        return views.memberDetail(member, id);
    }


    @Transactional
    public Map<String,Object> quote(UUID member, CreateBookingRequest request) {
        checkMember(member);
        Instant now = clock.instant();
        var selected = checkout.select(member, request, now, false, false);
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

        checkout.lockCourt(request.courtId());
        Instant now = clock.instant();
        var selected = checkout.select(member, request, now, true, false);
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
        checkout.saveInvoice(id, invoice, created);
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
        if (!user.getRoles().contains(Role.MEMBER) && !user.getRoles().contains(Role.OWNER))
            throw new ApiException(FORBIDDEN,"ACCESS_DENIED","Tài khoản không có quyền đặt sân.");
    }
}
