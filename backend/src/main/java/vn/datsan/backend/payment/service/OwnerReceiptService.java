package vn.datsan.backend.payment.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.payment.entity.OwnerReceipt;
import vn.datsan.backend.payment.entity.ReceiptSource;
import vn.datsan.backend.payment.repository.OwnerReceiptRepository;

/**
 * Tiền chủ sân thực nhận (mục 3.3). Đơn thành viên sinh tự động từ webhook; đơn đặt hộ Guest do
 * chủ sân khai báo qua các API của module booking/venue, các API đó gọi service này.
 */
@Service
@RequiredArgsConstructor
public class OwnerReceiptService {
    private final OwnerReceiptRepository receipts;

    /**
     * Đặt số tiền đã thu của đơn đặt hộ Guest (tạo đơn với actualReceived, PUT
     * /owner/bookings/{id}/receipt, chốt kết quả T19). Ghi đè lần khai báo trước; 0 nghĩa là chưa thu.
     * Bên gọi chịu trách nhiệm kiểm tra đơn thuộc địa điểm của chủ sân.
     */
    @Transactional
    public long setGuestReceivedAmount(UUID bookingId, UUID ownerAccountId, long amount, Instant receivedAt) {
        if (amount < 0) {
            throw new IllegalArgumentException("Received amount must not be negative");
        }

        receipts.deleteByBookingAndSource(bookingId, ReceiptSource.OWNER_RECORDED);

        if (amount > 0) {
            receipts.save(OwnerReceipt.recordedByOwner(
                bookingId, ownerAccountId, BigDecimal.valueOf(amount), receivedAt, null));
        }

        return amount;
    }

    /** Tổng tiền thực nhận của đơn (VND), cho OwnerBookingResponse.actualReceived và thống kê. */
    @Transactional(readOnly = true)
    public long totalReceived(UUID bookingId) {
        return receipts.sumByBooking(bookingId).longValueExact();
    }
}
