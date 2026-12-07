package vn.datsan.backend.booking.service;

import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import vn.datsan.backend.booking.dto.OwnerBookingRequests.*;
import vn.datsan.backend.booking.entity.BookingStatus;
import vn.datsan.backend.booking.event.BookingStatusChanged;
import vn.datsan.backend.booking.repository.BookingSnapshotRepository;
import vn.datsan.backend.common.exception.*;
import vn.datsan.backend.payment.entity.RefundReason;
import vn.datsan.backend.payment.service.*;
import static org.springframework.http.HttpStatus.*;
import static vn.datsan.backend.booking.entity.BookingStatus.*;

@Service
@Transactional
@RequiredArgsConstructor
public class OwnerBookingService {
    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final BookingCheckout checkout;
    private final OwnerBookingRequestsStore requests;
    private final OwnerBookingViews views;
    private final BookingSnapshotRepository snapshots;
    private final OwnerReceiptService receipts;
    private final RefundService refunds;
    private final ApplicationEventPublisher events;

    public JsonNode createGuest(UUID owner, UUID key, CreateGuest request) {
        if (key == null) throw new ApiException(BAD_REQUEST,"VALIDATION_FAILED","Thiếu Idempotency-Key.");
        return requests.execute(owner, "guest-bookings", key, request, () -> {
            checkout.lockCourt(request.courtId());
            Instant now = clock.instant();
            var price = checkout.select(owner,request.slot(),now,true,true).price();
            UUID id = UUID.randomUUID();
            String code = "DS" + id.toString().replace("-","").toUpperCase(Locale.ROOT);
            jdbc.update("""
                    insert into bookings(id,booking_code,court_id,discount_code_id,created_by_account_id,
                    booking_type,status,starts_at,ends_at,created_at,confirmed_at,note)
                    values(?,?,?,?,?,'OWNER_GUEST_BOOKING','CONFIRMED',?,?,?,?,?)
                    """, id,code,request.courtId(),price.discountId(),owner,utc(request.startAt()),
                    utc(request.endAt()),utc(now),utc(now),request.note());
            var guest = request.guest();
            jdbc.update("""
                    insert into booking_guest_details(booking_id,guest_full_name,guest_date_of_birth,guest_phone)
                    values(?,?,?,?)
                    """, id,guest.fullName().strip(),guest.dateOfBirth(),guest.phone().strip());
            checkout.saveInvoice(id,price.invoice(),utc(now));
            if (request.actualReceived() != null)
                receipts.setGuestReceivedAmount(id,owner,request.actualReceived(),now);
            var booking = snapshots.findById(id).orElseThrow();
            record(booking,null,CONFIRMED,owner,"GUEST_CREATED",null,now);
            return views.one(owner,id);
        });
    }

    public JsonNode approve(UUID owner, UUID id) {
        var booking = lockOwned(owner,id);
        requireState(booking,PAID);
        var member = booking.memberAccountId();
        jdbc.queryForObject("select id from users where id=? for update",UUID.class,member);
        var now = clock.instant();
        if (booking.approvalDeadline() == null || !now.isBefore(booking.approvalDeadline()))
            throw new ApiException(CONFLICT,"APPROVAL_DEADLINE_PASSED","Đã tới hạn duyệt đơn.");
        var created = jdbc.queryForObject("select created_at from bookings where id=?",OffsetDateTime.class,id);
        var day = created.atZoneSameInstant(BookingCheckout.ZONE).toLocalDate().atStartOfDay(BookingCheckout.ZONE);
        int count = jdbc.queryForObject("""
                select count(*) from bookings where member_account_id=? and status='CONFIRMED'
                and booking_type='MEMBER_BOOKING' and created_at>=? and created_at<?
                """,Integer.class,member,day.toOffsetDateTime(),day.plusDays(1).toOffsetDateTime());
        if (count >= 2)
            throw new ApiException(CONFLICT,"CONFIRMED_QUOTA_EXCEEDED","Thành viên đã đủ hai đơn xác nhận trong ngày tạo.");
        jdbc.update("update bookings set status='CONFIRMED',confirmed_at=? where id=?",utc(now),id);
        record(booking,PAID,CONFIRMED,owner,"OWNER_APPROVED",null,now);
        return views.one(owner,id);
    }

    public JsonNode reject(UUID owner, UUID id, String reason) {
        var booking = lockOwned(owner,id);
        requireState(booking,PAID);
        cancelMember(booking,owner,RefundReason.OWNER_REJECTED,reason);
        return views.one(owner,id);
    }

    public JsonNode cancel(UUID owner, UUID id, UUID key, Cancel request) {
        if (key != null)
            return requests.execute(owner,"bookings/"+id+"/cancellations",key,request,
                    () -> cancelLocked(owner,id,true,request));
        return cancelLocked(owner,id,false,request);
    }

    private JsonNode cancelLocked(UUID owner, UUID id, boolean keyed, Cancel request) {
        var booking = lockOwned(owner,id);
        requireState(booking,CONFIRMED);
        if (booking.isMemberBooking()) {
            cancelMember(booking,owner,RefundReason.OWNER_CANCELLED,request.reason());
        } else {
            var now = clock.instant();
            if (!now.isBefore(booking.startsAt()))
                throw new ApiException(CONFLICT,"GUEST_BOOKING_ALREADY_STARTED","Đơn đặt hộ đã tới giờ chơi.");
            BookingStatus next = CANCELLED;
            if (receipts.totalReceived(id) > 0) {
                if (!keyed) throw new ApiException(BAD_REQUEST,"VALIDATION_FAILED","Thiếu Idempotency-Key.");
                var proof = request.refund();
                if (proof == null) throw new ApiException(CONFLICT,"REFUND_AMOUNT_MISMATCH","Cần thông tin hoàn tiền.");
                refunds.recordGuestRefund(id,proof.refundedAmount(),proof.refundedAt(),proof.proofFileId());
                next = REFUNDED;
            }
            setCancelled(booking,next,owner,"OWNER_CANCELLED",request.reason(),now);
        }
        return views.one(owner,id);
    }

    public void expireApproval(UUID id) {
        var booking = lock(id);
        if (booking.status() == PAID && booking.approvalDeadline() != null &&
                !clock.instant().isBefore(booking.approvalDeadline()))
            cancelMember(booking,null,RefundReason.APPROVAL_TIMEOUT,"Quá hạn duyệt đơn.");
    }

    private void cancelMember(BookingSnapshot booking, UUID actor, RefundReason reason, String note) {
        setCancelled(booking,CANCELLED,actor,reason.name(),note,clock.instant());
        refunds.open(booking.id(),reason);
    }

    private void setCancelled(BookingSnapshot booking, BookingStatus next, UUID actor, String reason, String note, Instant now) {
        jdbc.update("update bookings set status=?,cancelled_at=?,cancellation_reason=? where id=?",
                next.name(),utc(now),note,booking.id());
        record(booking,booking.status(),next,actor,reason,note,now);
    }

    public JsonNode receipt(UUID owner, UUID id, long amount) {
        var booking = lockOwned(owner,id);
        requireState(booking,CONFIRMED);
        if (!booking.isGuestBooking()) throw invalidState();
        receipts.setGuestReceivedAmount(id,owner,amount,clock.instant());
        return views.one(owner,id);
    }

    public JsonNode result(UUID owner, UUID id, Result request) {
        var booking = lockOwned(owner,id);
        requireState(booking,CONFIRMED);
        var now = clock.instant();
        if (now.isBefore(booking.endsAt()) || now.isAfter(booking.endsAt().plus(Duration.ofDays(1))))
            throw new ApiException(CONFLICT,"RESULT_WINDOW_CLOSED","Chỉ chốt trong 24 giờ sau giờ kết thúc.");
        boolean attended = request.attendance() == Attendance.ATTENDED;
        var next = booking.isGuestBooking() || attended ? COMPLETED : NO_SHOW;
        if (request.actualReceived() != null) {
            if (!booking.isGuestBooking()) throw new ApiException(BAD_REQUEST,"VALIDATION_FAILED","Chỉ khai báo tiền cho đơn đặt hộ.");
            receipts.setGuestReceivedAmount(id,owner,request.actualReceived(),now);
        }
        jdbc.update("update bookings set status=?,guest_attended=?,result_recorded_at=? where id=?",
                next.name(),attended,utc(now),id);
        record(booking,CONFIRMED,next,owner,"RESULT_RECORDED",null,now);
        return views.one(owner,id);
    }

    private BookingSnapshot lockOwned(UUID owner, UUID id) {
        var booking = lock(id);
        if (!owner.equals(booking.ownerAccountId())) throw notFound();
        return booking;
    }

    private BookingSnapshot lock(UUID id) {
        if (jdbc.queryForList("select id from bookings where id=? for update",UUID.class,id).isEmpty())
            throw notFound();
        return snapshots.findById(id).orElseThrow(OwnerBookingService::notFound);
    }

    private void record(BookingSnapshot b, BookingStatus from, BookingStatus to, UUID actor,
                        String reason, String note, Instant now) {
        jdbc.update("""
                insert into booking_status_events(id,booking_id,from_status,to_status,reason_code,note,changed_by_account_id,changed_at)
                values(?,?,?,?,?,?,?,?)
                """,UUID.randomUUID(),b.id(),from == null ? null : from.name(),to.name(),reason,note,actor,utc(now));
        events.publishEvent(new BookingStatusChanged(UUID.randomUUID(),b.id(),b.bookingCode(),b.bookingType(),
                b.courtId(),b.memberAccountId(),from,to,reason,actor,b.startsAt(),b.endsAt(),now));
    }

    private static void requireState(BookingSnapshot b, BookingStatus expected) {
        if (b.status() != expected) throw invalidState();
    }

    private static ApiException invalidState() {
        return new ApiException(CONFLICT,"BOOKING_INVALID_STATE","Trạng thái đơn không cho phép thao tác này.");
    }

    private static ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("Không tìm thấy đơn.");
    }

    private static OffsetDateTime utc(Instant at) { return at.atOffset(ZoneOffset.UTC); }
}
