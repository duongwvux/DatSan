package vn.datsan.backend.payment.dto;

import java.time.Instant;
import java.util.UUID;

import vn.datsan.backend.payment.entity.Refund;
import vn.datsan.backend.payment.entity.RefundReason;
import vn.datsan.backend.payment.entity.RefundStatus;

/** RefundResponse (mục 7.2), khớp {@code Refund} của frontend; nằm trong BookingResponse.refund. */
public record RefundResponse(
        UUID id,
        UUID bookingId,
        RefundReason reason,
        long amountDue,
        RefundStatus status,
        Instant dueAt,
        Instant ownerConfirmedAt,
        Instant memberConfirmedAt,
        Instant escalatedAt,
        Long refundedAmount,
        Instant refundedAt,
        String transferReference
) {

    public static RefundResponse from(Refund refund) {
        boolean confirmed = refund.getStatus() != RefundStatus.PENDING;

        return new RefundResponse(
            refund.getId(),
            refund.getBookingId(),
            refund.getReason(),
            refund.getAmountDue().longValueExact(),
            refund.getStatus(),
            refund.getDueAt(),
            refund.getOwnerConfirmedAt(),
            refund.getMemberConfirmedAt(),
            refund.getEscalatedAt(),
            confirmed ? refund.getAmountRefunded().longValueExact() : null,
            refund.getFundsReturnedAt(),
            refund.getTransferReference()
        );
    }
}
