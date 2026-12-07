package vn.datsan.backend.payment.service;

import static vn.datsan.backend.notification.service.MessageFormats.dateTime;
import static vn.datsan.backend.notification.service.MessageFormats.slot;
import static vn.datsan.backend.notification.service.MessageFormats.vnd;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import vn.datsan.backend.booking.service.BookingPaymentService;
import vn.datsan.backend.booking.service.BookingSnapshot;
import vn.datsan.backend.common.exception.ApiException;
import vn.datsan.backend.notification.entity.NotificationType;
import vn.datsan.backend.notification.service.MessageFormats;
import vn.datsan.backend.notification.service.NotificationService;
import vn.datsan.backend.payment.config.PaymentProperties;
import vn.datsan.backend.payment.dto.SepayWebhookPayload;
import vn.datsan.backend.payment.entity.OwnerReceipt;
import vn.datsan.backend.payment.entity.PaymentRequest;
import vn.datsan.backend.payment.entity.PaymentReviewReason;
import vn.datsan.backend.payment.entity.PaymentTransaction;
import vn.datsan.backend.payment.entity.PaymentTransactionStatus;
import vn.datsan.backend.payment.repository.OwnerReceiptRepository;
import vn.datsan.backend.payment.repository.PaymentRequestRepository;
import vn.datsan.backend.payment.repository.PaymentTransactionRepository;

/**
 * Đối soát giao dịch từ webhook SePay (B-11; mục 4.3, Q04, Q05):
 * xác thực → lưu giao dịch (chống trùng theo mã giao dịch) → khóa đơn → nếu đúng mã đơn, đủ 100%
 * và còn hạn thì ghi giao dịch thành công, tiền thực nhận, chuyển PAID trong cùng transaction.
 * Mọi trường hợp lệch được lưu REQUIRES_REVIEW và không đổi trạng thái đơn.
 */
@Service
public class SepayWebhookService {
    public static final String PROVIDER = "SEPAY";

    private static final Logger log = LoggerFactory.getLogger(SepayWebhookService.class);
    private static final String API_KEY_SCHEME = "apikey ";
    private static final DateTimeFormatter SEPAY_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public enum Outcome {
        /** Đơn đã chuyển PAID. */
        PAID,
        /** Đã lưu giao dịch cần xem lại; trạng thái đơn không đổi. */
        REQUIRES_REVIEW,
        /** Webhook gửi lặp của giao dịch đã ghi nhận; không có tác dụng phụ. */
        DUPLICATE_WEBHOOK,
        /** Không phải tiền vào; bỏ qua. */
        IGNORED
    }

    private final PaymentProperties properties;
    private final BookingCodeMatcher matcher;
    private final BookingPaymentService bookings;
    private final PaymentRequestRepository requests;
    private final PaymentTransactionRepository transactions;
    private final OwnerReceiptRepository receipts;
    private final NotificationService notifications;
    private final TransactionTemplate transaction;
    private final Clock clock;

    public SepayWebhookService(
            PaymentProperties properties,
            BookingCodeMatcher matcher,
            BookingPaymentService bookings,
            PaymentRequestRepository requests,
            PaymentTransactionRepository transactions,
            OwnerReceiptRepository receipts,
            NotificationService notifications,
            PlatformTransactionManager transactionManager,
            Clock clock
    ) {
        this.properties = properties;
        this.matcher = matcher;
        this.bookings = bookings;
        this.requests = requests;
        this.transactions = transactions;
        this.receipts = receipts;
        this.notifications = notifications;
        this.transaction = new TransactionTemplate(transactionManager);
        this.clock = clock;
    }

    /**
     * Kiểm tra header {@code Authorization: Apikey <key>} theo kiểu chứng thực "API Key" của SePay.
     * So sánh thời gian hằng để không lộ key qua thời gian phản hồi.
     */
    public boolean isAuthorized(String authorization) {
        String expected = properties.sepay().apiKey();

        if (expected == null || expected.isBlank() || authorization == null) {
            return false;
        }

        String header = authorization.trim();

        if (!header.toLowerCase(Locale.ROOT).startsWith(API_KEY_SCHEME)) {
            return false;
        }

        byte[] given = header.substring(API_KEY_SCHEME.length()).trim().getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(given, expected.trim().getBytes(StandardCharsets.UTF_8));
    }

    public Outcome handle(SepayWebhookPayload payload) {
        if (payload.id() == null || payload.transferAmount() == null || payload.transferAmount().signum() <= 0) {
            throw new ApiException(
                HttpStatus.BAD_REQUEST,
                "VALIDATION_FAILED",
                "Webhook thiếu mã giao dịch hoặc số tiền."
            );
        }

        if (!"in".equalsIgnoreCase(payload.transferType())) {
            return Outcome.IGNORED;
        }

        String reference = String.valueOf(payload.id());

        try {
            return transaction.execute(status -> process(payload, reference));
        } catch (DataIntegrityViolationException ex) {
            // Hai webhook cùng mã giao dịch đến đồng thời: bản đến sau vướng ràng buộc duy nhất.
            if (transactions.findByProviderAndGatewayTransactionRef(PROVIDER, reference).isPresent()) {
                return Outcome.DUPLICATE_WEBHOOK;
            }
            throw ex;
        }
    }

    private Outcome process(SepayWebhookPayload payload, String reference) {
        if (transactions.findByProviderAndGatewayTransactionRef(PROVIDER, reference).isPresent()) {
            return Outcome.DUPLICATE_WEBHOOK;
        }

        Instant receivedAt = clock.instant();
        Optional<BookingSnapshot> locked = matcher.match(payload.code(), payload.content(), receivedAt)
            .flatMap(bookings::lockForPayment);

        if (locked.isEmpty()) {
            save(payload, reference, null, null, PaymentReviewReason.UNMATCHED_BOOKING, receivedAt);
            return Outcome.REQUIRES_REVIEW;
        }

        BookingSnapshot booking = locked.get();
        PaymentRequest request = requests.findByBookingId(booking.id()).orElse(null);
        PaymentReviewReason reason = review(booking, request, payload, receivedAt);
        PaymentTransaction saved = save(payload, reference, booking, request, reason, receivedAt);

        if (reason != null) {
            log.warn(
                "SePay transaction needs review: ref={}, bookingId={}, reason={}",
                reference,
                booking.id(),
                reason
            );
            return Outcome.REQUIRES_REVIEW;
        }

        receipts.save(OwnerReceipt.fromGateway(saved));
        BookingSnapshot paid = bookings.markPaid(booking.id(), receivedAt);
        notifyPaid(paid);
        return Outcome.PAID;
    }

    /** Null nghĩa là giao dịch hợp lệ để chuyển PAID. */
    private PaymentReviewReason review(
            BookingSnapshot booking,
            PaymentRequest request,
            SepayWebhookPayload payload,
            Instant receivedAt
    ) {
        if (!booking.isMemberBooking() || booking.totalAmount() == null) {
            return PaymentReviewReason.UNMATCHED_BOOKING;
        }

        if (request != null && !paidToRequestAccount(request, payload)) {
            return PaymentReviewReason.UNMATCHED_BOOKING;
        }

        if (booking.paidAt() != null
                || transactions.existsByBookingIdAndStatus(booking.id(), PaymentTransactionStatus.SUCCEEDED)) {
            return PaymentReviewReason.DUPLICATE_PAYMENT;
        }

        // Q05: so thời điểm backend nhận webhook với hạn đối soát, kể cả khi tác vụ A1/A2 chưa chạy.
        if (!booking.acceptsPayment(receivedAt)) {
            return PaymentReviewReason.LATE_PAYMENT;
        }

        int compared = payload.transferAmount().compareTo(BigDecimal.valueOf(booking.totalAmount()));

        if (compared < 0) {
            return PaymentReviewReason.UNDERPAID;
        }

        return compared > 0 ? PaymentReviewReason.OVERPAID : null;
    }

    /** SePay có thể báo số tài khoản chính hoặc tài khoản định danh (subAccount). */
    private static boolean paidToRequestAccount(PaymentRequest request, SepayWebhookPayload payload) {
        if (isBlank(payload.accountNumber()) && isBlank(payload.subAccount())) {
            return true;
        }
        String expected = request.getAccountNumber().trim();
        return expected.equals(trim(payload.accountNumber())) || expected.equals(trim(payload.subAccount()));
    }

    private PaymentTransaction save(
            SepayWebhookPayload payload,
            String reference,
            BookingSnapshot booking,
            PaymentRequest request,
            PaymentReviewReason reason,
            Instant receivedAt
    ) {
        return transactions.saveAndFlush(new PaymentTransaction(
            PROVIDER,
            reference,
            request == null ? null : request.getId(),
            booking == null ? null : booking.id(),
            payload.transferAmount(),
            reason,
            payload.accountNumber(),
            payload.content(),
            payload.referenceCode(),
            parseSepayTime(payload.transactionDate()),
            receivedAt
        ));
    }

    private void notifyPaid(BookingSnapshot booking) {
        String where = booking.courtName() + ", " + slot(booking.startsAt(), booking.endsAt());
        String deadline = booking.approvalDeadline() == null ? "" : dateTime(booking.approvalDeadline());

        notifications.notify(
            booking.memberAccountId(),
            NotificationType.BOOKING_PAID,
            "Thanh toán thành công",
            "Đơn " + booking.bookingCode() + " đã thanh toán " + vnd(booking.totalAmount())
                + ", đang chờ chủ sân xác nhận trước " + deadline + ".",
            "/me/bookings/" + booking.id(),
            booking.id()
        );

        if (booking.ownerAccountId() != null) {
            notifications.notify(
                booking.ownerAccountId(),
                NotificationType.BOOKING_PENDING_APPROVAL,
                "Có đơn chờ duyệt",
                "Đơn " + booking.bookingCode() + " (" + where + ") vừa thanh toán. Hãy duyệt trước "
                    + deadline + ", quá hạn đơn tự hủy và phải hoàn tiền.",
                "/owner/bookings",
                booking.id()
            );
        }
    }

    /** Giờ SePay gửi là giờ Việt Nam, không kèm múi giờ. Sai định dạng thì bỏ qua. */
    private static Instant parseSepayTime(String value) {
        if (isBlank(value)) {
            return null;
        }
        try {
            return LocalDateTime.parse(value.trim(), SEPAY_TIME).atZone(MessageFormats.VIETNAM).toInstant();
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }
}
