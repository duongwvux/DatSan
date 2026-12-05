package vn.datsan.backend.payment.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.booking.entity.BookingStatus;
import vn.datsan.backend.booking.service.BookingPaymentService;
import vn.datsan.backend.booking.service.BookingSnapshot;
import vn.datsan.backend.common.exception.ApiException;
import vn.datsan.backend.common.exception.ResourceNotFoundException;
import vn.datsan.backend.payment.dto.PaymentRequestResponse;
import vn.datsan.backend.payment.entity.PaymentRequest;
import vn.datsan.backend.payment.repository.PaymentRequestRepository;

/**
 * Yêu cầu thanh toán và mã VietQR cho đơn thành viên (UC-06, B-02; mục 4.3). Mỗi đơn một yêu cầu,
 * gọi lại nhận đúng yêu cầu cũ; hết 5 phút giữ chỗ thì không phát mã mới.
 */
@Service
@RequiredArgsConstructor
public class PaymentRequestService {
    private final BookingPaymentService bookings;
    private final PaymentRequestRepository requests;
    private final PayoutAccountResolver payoutAccounts;
    private final VietQrService vietQr;
    private final Clock clock;

    public record Result(PaymentRequestResponse response, boolean created) {
    }

    @Transactional
    public Result create(UUID bookingId, UUID memberId) {
        // Khóa đơn để hai request đồng thời không cùng tạo yêu cầu, và để không chồng với webhook.
        BookingSnapshot booking = bookings.lockForPayment(bookingId)
            .filter(found -> isOwnMemberBooking(found, memberId))
            .orElseThrow(PaymentRequestService::bookingNotFound);
        Instant now = clock.instant();

        if (booking.status() == BookingStatus.PAYMENT_GRACE
                || (booking.status() == BookingStatus.HOLD && !booking.isHoldOpen(now))) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "PAYMENT_GRACE_NO_NEW_REQUEST",
                "Đã hết thời gian giữ chỗ, hệ thống không tạo mã thanh toán mới."
            );
        }

        if (booking.status() != BookingStatus.HOLD) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "BOOKING_INVALID_STATE",
                "Đơn không còn ở trạng thái chờ thanh toán."
            );
        }

        PaymentRequest existing = requests.findByBookingId(bookingId).orElse(null);

        if (existing != null) {
            return new Result(PaymentRequestResponse.from(existing, "PENDING"), false);
        }

        if (booking.totalAmount() == null || booking.totalAmount() <= 0) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "BOOKING_INVALID_STATE",
                "Đơn chưa có hóa đơn hợp lệ để thanh toán."
            );
        }

        PayoutAccount payout = payoutAccounts.resolve(booking.venueId())
            .orElseThrow(() -> new ApiException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "SERVICE_UNAVAILABLE",
                "Địa điểm chưa có tài khoản nhận tiền, vui lòng thử lại sau."
            ));
        long amount = booking.totalAmount();

        PaymentRequest request = requests.save(new PaymentRequest(
            booking.id(),
            payout.id(),
            payout.bankBin(),
            payout.bankName(),
            payout.accountNumber(),
            payout.accountHolder(),
            booking.bookingCode(),
            BigDecimal.valueOf(amount),
            vietQr.imageUrl(payout, amount, booking.bookingCode()),
            now,
            booking.holdExpiresAt(),
            booking.graceExpiresAt()
        ));

        return new Result(PaymentRequestResponse.from(request, "PENDING"), true);
    }

    @Transactional(readOnly = true)
    public PaymentRequestResponse current(UUID bookingId, UUID memberId) {
        BookingSnapshot booking = bookings.find(bookingId)
            .filter(found -> isOwnMemberBooking(found, memberId))
            .orElseThrow(PaymentRequestService::bookingNotFound);
        PaymentRequest request = requests.findByBookingId(bookingId)
            .orElseThrow(() -> new ResourceNotFoundException("Đơn chưa có yêu cầu thanh toán."));

        return PaymentRequestResponse.from(request, statusOf(booking, clock.instant()));
    }

    private static String statusOf(BookingSnapshot booking, Instant now) {
        if (booking.paidAt() != null) {
            return "PAID";
        }
        return booking.acceptsPayment(now) ? "PENDING" : "EXPIRED";
    }

    /** Đơn của người khác trả 404 như không tồn tại (mục 8). */
    private static boolean isOwnMemberBooking(BookingSnapshot booking, UUID memberId) {
        return booking.isMemberBooking() && memberId.equals(booking.memberAccountId());
    }

    private static ResourceNotFoundException bookingNotFound() {
        return new ResourceNotFoundException("Không tìm thấy đơn đặt sân.");
    }
}
