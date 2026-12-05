package vn.datsan.backend.payment.service;

import static vn.datsan.backend.notification.service.MessageFormats.dateTime;
import static vn.datsan.backend.notification.service.MessageFormats.vnd;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.booking.service.BookingPaymentService;
import vn.datsan.backend.booking.service.BookingSnapshot;
import vn.datsan.backend.common.exception.ApiException;
import vn.datsan.backend.common.exception.BusinessValidationException;
import vn.datsan.backend.common.exception.FieldErrorResponse;
import vn.datsan.backend.common.exception.ResourceNotFoundException;
import vn.datsan.backend.common.web.PageResponse;
import vn.datsan.backend.notification.entity.NotificationType;
import vn.datsan.backend.notification.service.NotificationService;
import vn.datsan.backend.payment.dto.CompleteRefundRequest;
import vn.datsan.backend.payment.dto.RefundListItemResponse;
import vn.datsan.backend.payment.dto.RefundResolutionRequest;
import vn.datsan.backend.payment.dto.RefundResponse;
import vn.datsan.backend.payment.entity.Refund;
import vn.datsan.backend.payment.entity.RefundReason;
import vn.datsan.backend.payment.entity.RefundStatus;
import vn.datsan.backend.payment.entity.ReceiptSource;
import vn.datsan.backend.payment.repository.OwnerReceiptRepository;
import vn.datsan.backend.payment.repository.RefundQueryRepository;
import vn.datsan.backend.payment.repository.RefundRepository;

/**
 * Hoàn tiền (B-04, B-09, B-10; mục 3.3, 4.5). Chủ sân chuyển trả ngoài hệ thống rồi xác nhận,
 * thành viên xác nhận đã nhận; đủ hai xác nhận thì khoản hoàn COMPLETED và đơn REFUNDED.
 * Quá hạn thì tác vụ A4 chuyển quản trị viên; quản trị viên chỉ ghi kết quả xử lý.
 */
@Service
@RequiredArgsConstructor
public class RefundService {
    /** Cho phép lệch đồng hồ nhỏ khi chủ sân khai báo thời điểm đã hoàn. */
    private static final Duration CLOCK_SKEW = Duration.ofMinutes(5);

    private final BookingPaymentService bookings;
    private final RefundRepository refunds;
    private final RefundQueryRepository refundQueries;
    private final OwnerReceiptRepository receipts;
    private final NotificationService notifications;
    private final Clock clock;

    /* ======================= Hợp đồng cho module booking (TV2) ======================= */

    /**
     * Mở khoản hoàn 100% khi đơn thành viên đã thanh toán bị hủy (T12, T13, T14, T15, T16). Gọi trong
     * cùng transaction với bước chuyển sang CANCELLED. Số tiền bằng tổng tiền đã nhận qua cổng thanh
     * toán; hạn 24 giờ nếu thành viên hủy, 12 giờ với các lý do khác. Gọi lại trả khoản hoàn cũ.
     */
    @Transactional
    public RefundResponse open(UUID bookingId, RefundReason reason) {
        Optional<Refund> existing = refunds.findByBookingId(bookingId);

        if (existing.isPresent()) {
            return RefundResponse.from(existing.get());
        }

        BookingSnapshot booking = bookings.find(bookingId).orElseThrow();

        if (!booking.isMemberBooking()) {
            throw new IllegalStateException("Use recordGuestRefund for guest booking " + bookingId);
        }

        BigDecimal paid = receipts.sumByBookingAndSource(bookingId, ReceiptSource.GATEWAY_TRANSFER);

        if (paid.signum() <= 0) {
            throw new IllegalStateException("Booking " + bookingId + " has no gateway payment to refund");
        }

        Refund refund = refunds.save(Refund.openForMember(bookingId, reason, paid, clock.instant()));
        notifyOpened(booking, refund);
        return RefundResponse.from(refund);
    }

    /**
     * T23 + Q14: chủ sân hủy đơn đặt hộ Guest đã thu tiền. Số đã hoàn phải bằng số đã thu
     * (tiền thực nhận do chủ sân khai báo); khoản hoàn được tạo thẳng ở COMPLETED.
     */
    @Transactional
    public RefundResponse recordGuestRefund(UUID bookingId, long refundedAmount, Instant refundedAt, UUID proofFileId) {
        BookingSnapshot booking = bookings.find(bookingId).orElseThrow();

        if (!booking.isGuestBooking()) {
            throw new IllegalStateException("Booking " + bookingId + " is not a guest booking");
        }

        if (refunds.findByBookingId(bookingId).isPresent()) {
            throw invalidState("Đơn này đã có khoản hoàn tiền.");
        }

        BigDecimal collected = receipts.sumByBookingAndSource(bookingId, ReceiptSource.OWNER_RECORDED);

        if (collected.signum() <= 0) {
            throw invalidState("Đơn chưa ghi nhận khoản thu nào nên không cần hoàn tiền.");
        }

        if (collected.compareTo(BigDecimal.valueOf(refundedAmount)) != 0) {
            throw amountMismatch();
        }

        Instant now = clock.instant();
        requireNotFuture(refundedAt, now);

        return RefundResponse.from(refunds.save(
            Refund.completedForGuest(bookingId, collected, refundedAt, proofFileId, now)));
    }

    /** Để BookingResponse.refund trả khoản hoàn của đơn, null nếu không có (mục 3.3). */
    @Transactional(readOnly = true)
    public Optional<RefundResponse> findByBooking(UUID bookingId) {
        return refunds.findByBookingId(bookingId).map(RefundResponse::from);
    }

    /* ======================= API ======================= */

    /**
     * Chủ sân xác nhận đã chuyển trả (PENDING → OWNER_CONFIRMED). Gửi lại cùng Idempotency-Key với
     * cùng nội dung nhận lại đúng kết quả; cùng key khác nội dung trả 409 IDEMPOTENCY_KEY_REUSED.
     */
    @Transactional
    public RefundListItemResponse ownerComplete(
            UUID ownerId,
            UUID refundId,
            CompleteRefundRequest request,
            UUID idempotencyKey
    ) {
        Refund refund = refunds.lockById(refundId).orElseThrow(RefundService::refundNotFound);
        BookingSnapshot booking = bookings.find(refund.getBookingId()).orElseThrow(RefundService::refundNotFound);

        if (!ownerId.equals(booking.ownerAccountId())) {
            throw refundNotFound();
        }

        Instant refundedAt = request.refundedAt().toInstant();

        if (idempotencyKey.equals(refund.getOwnerConfirmationKey())) {
            if (!sameConfirmation(refund, request, refundedAt)) {
                throw new ApiException(
                    HttpStatus.CONFLICT,
                    "IDEMPOTENCY_KEY_REUSED",
                    "Idempotency-Key đã dùng cho một yêu cầu khác."
                );
            }
            return item(refundId);
        }

        if (refund.getStatus() != RefundStatus.PENDING) {
            throw invalidState("Khoản hoàn này đã được xác nhận.");
        }

        if (refund.getAmountDue().compareTo(BigDecimal.valueOf(request.refundedAmount())) != 0) {
            throw amountMismatch();
        }

        Instant now = clock.instant();
        requireNotFuture(refundedAt, now);

        refund.confirmByOwner(
            refund.getAmountDue(),
            refundedAt,
            request.transferReference().trim(),
            request.proofFileId(),
            blankToNull(request.note()),
            idempotencyKey,
            now
        );
        refunds.flush();

        notifications.notify(
            booking.memberAccountId(),
            NotificationType.REFUND_UPDATED,
            "Chủ sân đã hoàn tiền",
            "Đơn " + booking.bookingCode() + ": chủ sân báo đã chuyển " + vnd(refund.getAmountDue().longValueExact())
                + " (mã tham chiếu " + refund.getTransferReference() + "). Hãy kiểm tra tài khoản và xác nhận đã nhận tiền.",
            "/me/bookings/" + booking.id(),
            booking.id()
        );

        return item(refundId);
    }

    /** Thành viên xác nhận đã nhận tiền (T20): khoản hoàn COMPLETED, đơn CANCELLED → REFUNDED. */
    @Transactional
    public RefundResponse memberConfirm(UUID memberId, UUID refundId) {
        Refund refund = refunds.lockById(refundId).orElseThrow(RefundService::refundNotFound);
        BookingSnapshot booking = bookings.find(refund.getBookingId()).orElseThrow(RefundService::refundNotFound);

        if (!memberId.equals(booking.memberAccountId())) {
            throw refundNotFound();
        }

        if (refund.getStatus() == RefundStatus.PENDING) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "REFUND_NOT_OWNER_CONFIRMED",
                "Chủ sân chưa xác nhận đã hoàn tiền."
            );
        }

        if (refund.getStatus() == RefundStatus.COMPLETED) {
            throw invalidState("Bạn đã xác nhận nhận tiền cho khoản hoàn này.");
        }

        Instant now = clock.instant();
        refund.confirmByMember(now);
        bookings.markRefunded(booking.id(), memberId, now);

        if (booking.ownerAccountId() != null) {
            notifications.notify(
                booking.ownerAccountId(),
                NotificationType.REFUND_UPDATED,
                "Hoàn tiền hoàn tất",
                "Thành viên đã xác nhận nhận đủ tiền hoàn của đơn " + booking.bookingCode() + ".",
                "/owner/refunds",
                booking.id()
            );
        }

        return RefundResponse.from(refund);
    }

    @Transactional(readOnly = true)
    public PageResponse<RefundListItemResponse> ownerList(UUID ownerId, RefundStatus status, int page, int size) {
        return refundQueries.findForOwner(ownerId, status, page, size);
    }

    @Transactional(readOnly = true)
    public PageResponse<RefundListItemResponse> adminList(boolean escalatedOnly, int page, int size) {
        return refundQueries.findForAdmin(escalatedOnly, page, size);
    }

    /**
     * Quản trị viên ghi kết quả xử lý khoản hoàn quá hạn. Không xác nhận thay chủ sân hay thành
     * viên, nên không đổi trạng thái khoản hoàn hay đơn (mục 4.5, AT-UCS-40).
     */
    @Transactional
    public RefundListItemResponse adminResolve(UUID adminId, UUID refundId, RefundResolutionRequest request) {
        Refund refund = refunds.lockById(refundId).orElseThrow(RefundService::refundNotFound);

        if (refund.getEscalatedAt() == null) {
            throw invalidState("Khoản hoàn chưa quá hạn nên chưa cần quản trị viên xử lý.");
        }

        refund.recordResolution(adminId, request.note().trim(), request.contactedParties(), clock.instant());
        refunds.flush();
        return item(refundId);
    }

    /**
     * A4: khoản hoàn chưa COMPLETED và đã quá {@code dueAt} thì ghi escalatedAt và báo quản trị viên
     * (hạn xử lý escalatedAt + 48h). Mỗi khoản chỉ chuyển một lần nên chạy lặp vẫn an toàn.
     */
    @Transactional
    public int escalateOverdue(Instant now) {
        int escalated = 0;

        for (Refund refund : refunds.lockOverdueForEscalation(now)) {
            if (!refund.escalate(now)) {
                continue;
            }
            escalated++;

            String code = bookings.find(refund.getBookingId()).map(BookingSnapshot::bookingCode).orElse("");
            notifications.notifyAdmins(
                NotificationType.REFUND_ESCALATED,
                "Khoản hoàn tiền quá hạn",
                "Đơn " + code + ": khoản hoàn " + vnd(refund.getAmountDue().longValueExact())
                    + " đã quá hạn. Cần xử lý trước "
                    + dateTime(now.plus(RefundQueryRepository.ADMIN_RESOLUTION_WINDOW)) + ".",
                "/admin/refunds",
                refund.getBookingId()
            );
        }

        return escalated;
    }

    /* ======================= Nội bộ ======================= */

    private void notifyOpened(BookingSnapshot booking, Refund refund) {
        String amount = vnd(refund.getAmountDue().longValueExact());
        String due = dateTime(refund.getDueAt());
        RefundReason reason = refund.getReason();

        String memberTitle = switch (reason) {
            case MEMBER_CANCELLED -> "Đã hủy đơn";
            case OWNER_REJECTED -> "Chủ sân từ chối đơn";
            case OWNER_CANCELLED -> "Chủ sân hủy đơn";
            case APPROVAL_TIMEOUT -> "Đơn bị hủy do quá hạn duyệt";
        };

        notifications.notify(
            booking.memberAccountId(),
            reason == RefundReason.OWNER_REJECTED ? NotificationType.BOOKING_REJECTED : NotificationType.BOOKING_CANCELLED,
            memberTitle,
            "Đơn " + booking.bookingCode() + " đã hủy. Bạn sẽ được chủ sân hoàn " + amount + " trước " + due + ".",
            "/me/bookings/" + booking.id(),
            booking.id()
        );

        if (booking.ownerAccountId() != null) {
            notifications.notify(
                booking.ownerAccountId(),
                NotificationType.REFUND_UPDATED,
                "Cần hoàn tiền cho đơn " + booking.bookingCode(),
                "Hãy chuyển trả " + amount + " cho thành viên trước " + due
                    + " rồi xác nhận trên hệ thống. Quá hạn khoản hoàn sẽ chuyển quản trị viên xử lý.",
                "/owner/refunds",
                booking.id()
            );
        }
    }

    private RefundListItemResponse item(UUID refundId) {
        return refundQueries.findItem(refundId).orElseThrow(RefundService::refundNotFound);
    }

    private static boolean sameConfirmation(Refund refund, CompleteRefundRequest request, Instant refundedAt) {
        return refund.getAmountRefunded().compareTo(BigDecimal.valueOf(request.refundedAmount())) == 0
            && refundedAt.equals(refund.getFundsReturnedAt())
            && Objects.equals(request.transferReference().trim(), refund.getTransferReference());
    }

    private static void requireNotFuture(Instant refundedAt, Instant now) {
        if (refundedAt.isAfter(now.plus(CLOCK_SKEW))) {
            throw new BusinessValidationException(List.of(new FieldErrorResponse(
                "refundedAt", "INVALID_DATE", "Thời điểm đã hoàn không được ở tương lai.")));
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static ApiException amountMismatch() {
        return new ApiException(
            HttpStatus.CONFLICT,
            "REFUND_AMOUNT_MISMATCH",
            "Số tiền đã hoàn phải bằng số tiền cần hoàn."
        );
    }

    private static ApiException invalidState(String message) {
        return new ApiException(HttpStatus.CONFLICT, "BOOKING_INVALID_STATE", message);
    }

    private static ResourceNotFoundException refundNotFound() {
        return new ResourceNotFoundException("Không tìm thấy khoản hoàn tiền.");
    }
}
