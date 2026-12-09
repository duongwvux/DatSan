package vn.datsan.backend.payment.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.common.web.PageResponse;
import vn.datsan.backend.payment.dto.PaymentReviewResponse;
import vn.datsan.backend.payment.entity.PaymentReviewReason;

/**
 * Danh sách khoản thanh toán cần hoàn (REQUIRES_REVIEW) cho quản trị viên: ghép giao dịch với đơn, sân và
 * thành viên. Chỉ đọc; ghi qua {@link PaymentTransactionRepository}.
 */
@Repository
@RequiredArgsConstructor
public class PaymentReviewQueryRepository {
    private static final String COLUMNS = """
        select t.id, t.booking_id, t.amount, t.review_reason, t.provider, t.gateway_transaction_ref,
               t.bank_code, t.bank_transaction_no, t.gateway_occurred_at, t.received_at,
               t.refunded_at, t.refund_note,
               b.booking_code, b.status as booking_status, b.starts_at, b.member_account_id,
               c.court_name, v.name as venue_name,
               m.full_name as member_name, m.email as member_email, m.phone as member_phone
        """;
    private static final String FROM = """
        from payment_transactions t
        join bookings b on b.id = t.booking_id
        join courts c on c.id = b.court_id
        join venues v on v.id = c.venue_id
        left join users m on m.id = b.member_account_id
        where t.status = 'REQUIRES_REVIEW'
        """;

    private final JdbcTemplate jdbc;

    /** Chưa hoàn: cũ nhất lên trước để không bỏ sót. Đã hoàn: mới hoàn lên trước. */
    public PageResponse<PaymentReviewResponse> find(boolean refunded, int page, int size) {
        String where = refunded ? " and t.refunded_at is not null" : " and t.refunded_at is null";
        String order = refunded ? " order by t.refunded_at desc, t.id" : " order by t.received_at, t.id";
        Long total = jdbc.queryForObject("select count(*) " + FROM + where, Long.class);
        List<PaymentReviewResponse> items = jdbc.query(
            COLUMNS + FROM + where + order + " limit ? offset ?",
            PaymentReviewQueryRepository::map,
            size,
            (long) page * size
        );

        return PageResponse.of(items, page, size, total == null ? 0 : total);
    }

    public Optional<PaymentReviewResponse> findItem(UUID transactionId) {
        return jdbc.query(COLUMNS + FROM + " and t.id = ?", PaymentReviewQueryRepository::map, transactionId)
            .stream()
            .findFirst();
    }

    /** Thành viên của đơn, để báo khi đã hoàn tiền. */
    public Optional<UUID> findMemberAccountId(UUID transactionId) {
        return jdbc.query("""
            select b.member_account_id from payment_transactions t join bookings b on b.id = t.booking_id
            where t.id = ?
            """, (rs, row) -> rs.getObject(1, UUID.class), transactionId)
            .stream()
            .filter(id -> id != null)
            .findFirst();
    }

    private static PaymentReviewResponse map(ResultSet rs, int row) throws SQLException {
        Instant refundedAt = instant(rs, "refunded_at");

        return new PaymentReviewResponse(
            rs.getObject("id", UUID.class),
            rs.getObject("booking_id", UUID.class),
            rs.getString("booking_code"),
            rs.getString("booking_status"),
            rs.getString("venue_name"),
            rs.getString("court_name"),
            instant(rs, "starts_at"),
            new PaymentReviewResponse.Member(
                rs.getString("member_name"), rs.getString("member_email"), rs.getString("member_phone")),
            rs.getBigDecimal("amount").longValueExact(),
            PaymentReviewReason.valueOf(rs.getString("review_reason")),
            rs.getString("provider"),
            rs.getString("gateway_transaction_ref"),
            rs.getString("bank_code"),
            rs.getString("bank_transaction_no"),
            instant(rs, "gateway_occurred_at"),
            instant(rs, "received_at"),
            refundedAt == null ? null : new PaymentReviewResponse.Refund(rs.getString("refund_note"), refundedAt)
        );
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }
}
