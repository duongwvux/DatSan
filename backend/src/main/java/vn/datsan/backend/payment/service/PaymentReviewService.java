package vn.datsan.backend.payment.service;

import static vn.datsan.backend.notification.service.MessageFormats.vnd;

import java.time.Clock;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.common.exception.ApiException;
import vn.datsan.backend.common.exception.ResourceNotFoundException;
import vn.datsan.backend.common.web.PageResponse;
import vn.datsan.backend.notification.entity.NotificationType;
import vn.datsan.backend.notification.service.NotificationService;
import vn.datsan.backend.payment.dto.PaymentReviewRefundRequest;
import vn.datsan.backend.payment.dto.PaymentReviewResponse;
import vn.datsan.backend.payment.entity.PaymentTransaction;
import vn.datsan.backend.payment.entity.PaymentTransactionStatus;
import vn.datsan.backend.payment.repository.PaymentReviewQueryRepository;
import vn.datsan.backend.payment.repository.PaymentTransactionRepository;

/**
 * Khoản thanh toán cần hoàn (Q04): khách đã bị trừ tiền nhưng đơn không chuyển PAID vì tiền về sau hạn
 * giữ chỗ hoặc đơn đã được thanh toán trước đó. Tiền nằm ở tài khoản merchant của nền tảng nên quản trị
 * viên hoàn lại cho khách (ngoài hệ thống, hoặc trên trang quản trị VNPAY) rồi ghi nhận ở đây.
 */
@Service
@RequiredArgsConstructor
public class PaymentReviewService {
    private final PaymentTransactionRepository transactions;
    private final PaymentReviewQueryRepository queries;
    private final NotificationService notifications;
    private final Clock clock;

    @Transactional(readOnly = true)
    public PageResponse<PaymentReviewResponse> list(boolean refunded, int page, int size) {
        return queries.find(refunded, page, size);
    }

    @Transactional
    public PaymentReviewResponse markRefunded(UUID adminId, UUID transactionId, PaymentReviewRefundRequest request) {
        PaymentTransaction transaction = transactions.lockById(transactionId)
            .filter(found -> found.getStatus() == PaymentTransactionStatus.REQUIRES_REVIEW)
            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khoản thanh toán cần hoàn."));

        if (transaction.isRefunded()) {
            throw new ApiException(HttpStatus.CONFLICT, "PAYMENT_ALREADY_REFUNDED", "Khoản này đã được ghi nhận hoàn tiền.");
        }

        transaction.markRefunded(adminId, request.note().trim(), clock.instant());
        transactions.flush();
        PaymentReviewResponse item = queries.findItem(transactionId).orElseThrow();

        queries.findMemberAccountId(transactionId).ifPresent(member -> notifications.notify(
            member,
            NotificationType.REFUND_UPDATED,
            "Đã hoàn tiền",
            "Khoản " + vnd(item.amount()) + " bạn đã thanh toán cho đơn " + item.bookingCode()
                + " đã được hoàn lại. Ghi chú: " + item.refund().note(),
            "/me/bookings/" + item.bookingId(),
            item.bookingId()
        ));
        return item;
    }
}
