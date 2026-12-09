package vn.datsan.backend.payment.service;

import static vn.datsan.backend.notification.service.MessageFormats.dateTime;
import static vn.datsan.backend.notification.service.MessageFormats.slot;
import static vn.datsan.backend.notification.service.MessageFormats.vnd;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import vn.datsan.backend.booking.service.BookingPaymentService;
import vn.datsan.backend.booking.service.BookingSnapshot;
import vn.datsan.backend.notification.entity.NotificationType;
import vn.datsan.backend.notification.service.NotificationService;
import vn.datsan.backend.payment.entity.OwnerReceipt;
import vn.datsan.backend.payment.entity.PaymentRequest;
import vn.datsan.backend.payment.entity.PaymentReviewReason;
import vn.datsan.backend.payment.entity.PaymentTransaction;
import vn.datsan.backend.payment.entity.PaymentTransactionStatus;
import vn.datsan.backend.payment.repository.OwnerReceiptRepository;
import vn.datsan.backend.payment.repository.PaymentRequestRepository;
import vn.datsan.backend.payment.repository.PaymentTransactionRepository;

/**
 * Ghi nhận kết quả thanh toán VNPAY (B-11; mục 4.3, Q05). Cùng một xử lý cho IPN (VNPAY gọi
 * server-to-server) và Return URL (trình duyệt quay về), vì cả hai đều là dữ liệu VNPAY đã ký:
 * kiểm tra chữ ký → khóa yêu cầu thanh toán → kiểm tra số tiền → ghi kết quả đúng một lần. Trừ tiền
 * thành công và còn hạn thì lưu giao dịch, tiền thực nhận và chuyển đơn PAID trong cùng transaction.
 *
 * <p>Mã phản hồi theo quy định IPN của VNPAY: 00 đã ghi nhận, 01 không tìm thấy đơn, 02 đơn đã ghi
 * nhận trước đó, 04 sai số tiền, 97 sai chữ ký, 99 lỗi khác (VNPAY sẽ gọi lại).
 */
@Service
public class VnpayResultService {
    private static final Logger log = LoggerFactory.getLogger(VnpayResultService.class);

    public enum Outcome {
        /** Đơn đã chuyển PAID. */
        PAID,
        /** Giao dịch không thành công (khách hủy, thẻ lỗi…); đơn vẫn chờ thanh toán. */
        FAILED,
        /** Đã trừ tiền nhưng đơn hết hạn hoặc đã thanh toán trước đó: lưu để hoàn tiền. */
        REQUIRES_REVIEW,
        /** Kết quả này đã được ghi nhận (IPN và Return URL cùng báo, hoặc VNPAY gọi lại). */
        ALREADY_CONFIRMED,
        /** Dữ liệu không hợp lệ (sai chữ ký, không có đơn, sai số tiền) hoặc lỗi hệ thống. */
        REJECTED
    }

    /**
     * @param rspCode   {@code RspCode} trả cho VNPAY
     * @param bookingId đơn của yêu cầu thanh toán, nếu tìm được
     */
    public record Result(String rspCode, String message, Outcome outcome, UUID bookingId) {
    }

    private final VnpayGateway gateway;
    private final BookingPaymentService bookings;
    private final PaymentRequestRepository requests;
    private final PaymentTransactionRepository transactions;
    private final OwnerReceiptRepository receipts;
    private final NotificationService notifications;
    private final TransactionTemplate transaction;
    private final Clock clock;

    public VnpayResultService(
            VnpayGateway gateway,
            BookingPaymentService bookings,
            PaymentRequestRepository requests,
            PaymentTransactionRepository transactions,
            OwnerReceiptRepository receipts,
            NotificationService notifications,
            PlatformTransactionManager transactionManager,
            Clock clock
    ) {
        this.gateway = gateway;
        this.bookings = bookings;
        this.requests = requests;
        this.transactions = transactions;
        this.receipts = receipts;
        this.notifications = notifications;
        this.transaction = new TransactionTemplate(transactionManager);
        this.clock = clock;
    }

    public Result handle(Map<String, String> params) {
        if (!gateway.verify(params)) {
            log.warn("Rejected VNPAY result with invalid signature: txnRef={}", params.get("vnp_TxnRef"));
            return new Result("97", "Invalid Checksum", Outcome.REJECTED, null);
        }

        try {
            return transaction.execute(status -> process(params));
        } catch (RuntimeException ex) {
            log.error("Failed to record VNPAY result: txnRef={}", params.get("vnp_TxnRef"), ex);
            return new Result("99", "Unknown error", Outcome.REJECTED, null);
        }
    }

    private Result process(Map<String, String> params) {
        PaymentRequest request = requests.lockByTxnRef(VnpayGateway.PROVIDER, params.get("vnp_TxnRef")).orElse(null);

        if (request == null) {
            return new Result("01", "Order not found", Outcome.REJECTED, null);
        }

        if (!amountMatches(request.getAmountDue(), params.get("vnp_Amount"))) {
            log.warn("VNPAY amount mismatch: txnRef={}, amount={}", request.getTxnRef(), params.get("vnp_Amount"));
            return new Result("04", "Invalid amount", Outcome.REJECTED, request.getBookingId());
        }

        if (!request.isPending()) {
            return new Result("02", "Order already confirmed", Outcome.ALREADY_CONFIRMED, request.getBookingId());
        }

        Instant receivedAt = clock.instant();
        String responseCode = params.get("vnp_ResponseCode");

        if (!VnpayResponseCodes.SUCCESS.equals(responseCode)
                || !VnpayResponseCodes.SUCCESS.equals(params.get("vnp_TransactionStatus"))) {
            request.fail(truncate(responseCode, 10), receivedAt);
            return confirmed(Outcome.FAILED, request);
        }

        request.succeed(responseCode, receivedAt);
        BookingSnapshot booking = bookings.lockForPayment(request.getBookingId()).orElseThrow();
        PaymentReviewReason reason = review(booking, receivedAt);
        PaymentTransaction saved = transactions.saveAndFlush(new PaymentTransaction(
            VnpayGateway.PROVIDER,
            blankToDefault(params.get("vnp_TransactionNo"), request.getTxnRef()),
            request.getId(),
            booking.id(),
            request.getAmountDue(),
            reason,
            params.get("vnp_BankCode"),
            params.get("vnp_BankTranNo"),
            VnpayGateway.parseTime(params.get("vnp_PayDate")),
            receivedAt
        ));

        if (reason != null) {
            log.warn("VNPAY payment needs refund: txnRef={}, bookingId={}, reason={}",
                request.getTxnRef(), booking.id(), reason);
            notifyRefundNeeded(booking, reason, request.getAmountDue().longValueExact());
            return confirmed(Outcome.REQUIRES_REVIEW, request);
        }

        receipts.save(OwnerReceipt.fromGateway(saved));
        notifyPaid(bookings.markPaid(booking.id(), receivedAt));
        return confirmed(Outcome.PAID, request);
    }

    /** Null nghĩa là giao dịch hợp lệ để chuyển PAID. */
    private PaymentReviewReason review(BookingSnapshot booking, Instant receivedAt) {
        if (booking.paidAt() != null
                || transactions.existsByBookingIdAndStatus(booking.id(), PaymentTransactionStatus.SUCCEEDED)) {
            return PaymentReviewReason.DUPLICATE_PAYMENT;
        }

        // Q05: so thời điểm backend nhận kết quả với hạn đối soát, kể cả khi tác vụ A1/A2 chưa chạy.
        return booking.acceptsPayment(receivedAt) ? null : PaymentReviewReason.LATE_PAYMENT;
    }

    /** {@code vnp_Amount} tính theo đơn vị 1/100 đồng. */
    private static boolean amountMatches(BigDecimal amountDue, String vnpAmount) {
        try {
            return new BigDecimal(vnpAmount).compareTo(amountDue.movePointRight(2)) == 0;
        } catch (NumberFormatException | NullPointerException ex) {
            return false;
        }
    }

    private static Result confirmed(Outcome outcome, PaymentRequest request) {
        return new Result("00", "Confirm Success", outcome, request.getBookingId());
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

    /** Khách đã bị trừ tiền mà đơn không đổi: báo khách sẽ được hoàn, báo quản trị viên đi hoàn. */
    private void notifyRefundNeeded(BookingSnapshot booking, PaymentReviewReason reason, long amount) {
        String why = reason == PaymentReviewReason.DUPLICATE_PAYMENT
            ? "Đơn " + booking.bookingCode() + " đã được thanh toán trước đó"
            : "Khoản thanh toán cho đơn " + booking.bookingCode() + " về sau khi đơn hết hạn giữ chỗ";

        if (booking.memberAccountId() != null) {
            notifications.notify(
                booking.memberAccountId(),
                NotificationType.REFUND_UPDATED,
                "Khoản thanh toán sẽ được hoàn lại",
                why + ", nên " + vnd(amount) + " vừa trả không được ghi nhận cho đơn. Quản trị viên sẽ hoàn lại tiền cho bạn.",
                "/me/bookings/" + booking.id(),
                booking.id()
            );
        }

        notifications.notifyAdmins(
            NotificationType.SYSTEM,
            "Có khoản thanh toán cần hoàn",
            why + ". Cần hoàn " + vnd(amount) + " cho khách rồi ghi nhận trong mục hoàn thanh toán.",
            "/admin/payment-reviews",
            booking.id()
        );
    }

    private static String blankToDefault(String value, String fallback) {
        return value == null || value.isBlank() || "0".equals(value.trim()) ? fallback : value.trim();
    }

    private static String truncate(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }
}
