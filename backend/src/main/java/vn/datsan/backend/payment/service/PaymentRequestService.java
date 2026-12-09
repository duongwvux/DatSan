package vn.datsan.backend.payment.service;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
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
import vn.datsan.backend.payment.config.PaymentProperties;
import vn.datsan.backend.payment.dto.PaymentRequestResponse;
import vn.datsan.backend.payment.entity.PaymentRequest;
import vn.datsan.backend.payment.repository.PaymentRequestRepository;
import vn.datsan.backend.payment.repository.PaymentTransactionRepository;

/**
 * Tạo link thanh toán VNPAY cho đơn thành viên (UC-06, B-02; mục 4.3). Mỗi lần gọi là một lần thanh
 * toán mới với mã giao dịch riêng, để lần trước bị hủy thì thanh toán lại được; hết 5 phút giữ chỗ
 * thì không tạo link mới.
 */
@Service
@RequiredArgsConstructor
public class PaymentRequestService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String SUFFIX_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final BookingPaymentService bookings;
    private final PaymentRequestRepository requests;
    private final PaymentTransactionRepository transactions;
    private final VnpayGateway vnpay;
    private final PaymentProperties properties;
    private final Clock clock;

    @Transactional
    public PaymentRequestResponse create(UUID bookingId, UUID memberId, String clientIp) {
        // Khóa đơn để không chồng với lúc ghi nhận kết quả thanh toán hay tác vụ hết hạn.
        BookingSnapshot booking = bookings.lockForPayment(bookingId)
            .filter(found -> isOwnMemberBooking(found, memberId))
            .orElseThrow(PaymentRequestService::bookingNotFound);
        Instant now = clock.instant();

        if (booking.status() == BookingStatus.PAYMENT_GRACE
                || (booking.status() == BookingStatus.HOLD && !booking.isHoldOpen(now))) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "PAYMENT_GRACE_NO_NEW_REQUEST",
                "Đã hết thời gian giữ chỗ, hệ thống không tạo yêu cầu thanh toán mới."
            );
        }

        if (booking.status() != BookingStatus.HOLD) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "BOOKING_INVALID_STATE",
                "Đơn không còn ở trạng thái chờ thanh toán."
            );
        }

        if (booking.totalAmount() == null || booking.totalAmount() <= 0) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "BOOKING_INVALID_STATE",
                "Đơn chưa có hóa đơn hợp lệ để thanh toán."
            );
        }

        if (!properties.vnpay().isConfigured()) {
            throw new ApiException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "SERVICE_UNAVAILABLE",
                "Cổng thanh toán chưa sẵn sàng, vui lòng thử lại sau."
            );
        }

        // VNPAY chỉ nhận chữ và số trong mã giao dịch, nội dung thanh toán không dấu.
        String code = booking.bookingCode().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        String txnRef = code + randomSuffix();
        String orderInfo = "Thanh toan don dat san " + code;
        long amount = booking.totalAmount();
        String paymentUrl = vnpay.payUrl(new VnpayGateway.PayRequest(
            txnRef, amount, orderInfo, clientIp, now, booking.holdExpiresAt()));

        PaymentRequest request = requests.save(new PaymentRequest(
            UUID.randomUUID(),
            booking.id(),
            VnpayGateway.PROVIDER,
            txnRef,
            BigDecimal.valueOf(amount),
            orderInfo,
            paymentUrl,
            clientIp,
            now,
            booking.holdExpiresAt()
        ));

        return PaymentRequestResponse.from(request, now);
    }

    /** Lần thanh toán gần nhất của đơn, để giao diện báo kết quả khi người dùng quay về từ VNPAY. */
    @Transactional(readOnly = true)
    public PaymentRequestResponse current(UUID bookingId, UUID memberId) {
        bookings.find(bookingId)
            .filter(found -> isOwnMemberBooking(found, memberId))
            .orElseThrow(PaymentRequestService::bookingNotFound);
        PaymentRequest request = requests.findFirstByBookingIdOrderByCreatedAtDesc(bookingId)
            .orElseThrow(() -> new ResourceNotFoundException("Đơn chưa có yêu cầu thanh toán."));

        return PaymentRequestResponse.from(
            request, transactions.findByPaymentRequestId(request.getId()).orElse(null), clock.instant());
    }

    /** Đơn của người khác trả 404 như không tồn tại (mục 8). */
    private static boolean isOwnMemberBooking(BookingSnapshot booking, UUID memberId) {
        return booking.isMemberBooking() && memberId.equals(booking.memberAccountId());
    }

    private static ResourceNotFoundException bookingNotFound() {
        return new ResourceNotFoundException("Không tìm thấy đơn đặt sân.");
    }

    private static String randomSuffix() {
        StringBuilder suffix = new StringBuilder(8);
        for (int i = 0; i < 8; i++) {
            suffix.append(SUFFIX_ALPHABET.charAt(RANDOM.nextInt(SUFFIX_ALPHABET.length())));
        }
        return suffix.toString();
    }
}
