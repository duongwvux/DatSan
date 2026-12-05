package vn.datsan.backend.payment.repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.common.web.PageResponse;
import vn.datsan.backend.payment.dto.RefundListItemResponse;
import vn.datsan.backend.payment.dto.RefundListItemResponse.MemberParty;
import vn.datsan.backend.payment.dto.RefundListItemResponse.OwnerParty;
import vn.datsan.backend.payment.dto.RefundListItemResponse.Resolution;
import vn.datsan.backend.payment.entity.RefundReason;
import vn.datsan.backend.payment.entity.RefundStatus;

/**
 * Danh sách hoàn tiền cho chủ sân và quản trị viên: ghép khoản hoàn với đơn, sân, địa điểm và các
 * bên. Chỉ đọc; số liệu ghi qua {@link RefundRepository}.
 */
@Repository
@RequiredArgsConstructor
public class RefundQueryRepository {
    /** Quản trị viên xử lý trong 48 giờ kể từ khi khoản hoàn bị chuyển lên (Q06). */
    public static final Duration ADMIN_RESOLUTION_WINDOW = Duration.ofHours(48);

    private static final String COLUMNS = """
        select r.id, r.booking_id, r.reason_code, r.amount_due, r.amount_refunded, r.status, r.due_at,
               r.owner_confirmed_at, r.member_confirmed_at, r.escalated_at, r.funds_returned_at,
               r.transfer_reference, r.admin_resolved_at, r.resolution_note, r.resolution_contacted_parties,
               b.booking_code, b.starts_at, c.court_name, v.name as venue_name,
               coalesce(m.full_name, g.guest_full_name) as member_name,
               coalesce(m.phone, g.guest_phone) as member_phone,
               o.full_name as owner_name, o.phone as owner_phone
        """;
    private static final String FROM = """
        from refunds r
        join bookings b on b.id = r.booking_id
        join courts c on c.id = b.court_id
        join venues v on v.id = c.venue_id
        left join users m on m.id = b.member_account_id
        left join booking_guest_details g on g.booking_id = b.id
        left join users o on o.id = v.owner_account_id
        """;

    private final JdbcTemplate jdbc;

    /** Khoản hoàn thuộc địa điểm của chủ sân, hạn gần nhất lên trước. */
    public PageResponse<RefundListItemResponse> findForOwner(UUID ownerId, RefundStatus status, int page, int size) {
        StringBuilder where = new StringBuilder(" where v.owner_account_id = ?");
        List<Object> args = new ArrayList<>(List.of(ownerId));

        if (status != null) {
            where.append(" and r.status = ?");
            args.add(status.name());
        }

        return page(where.toString(), args, " order by r.due_at, r.created_at", page, size);
    }

    /** Toàn hệ thống; khoản chưa xử lý và bị chuyển lên sớm hơn được xếp trước. */
    public PageResponse<RefundListItemResponse> findForAdmin(boolean escalatedOnly, int page, int size) {
        String where = escalatedOnly ? " where r.escalated_at is not null" : "";
        String order = """
             order by case when r.admin_resolved_at is null then 0 else 1 end,
                      r.escalated_at, r.due_at, r.created_at
            """;

        return page(where, new ArrayList<>(), order, page, size);
    }

    public Optional<RefundListItemResponse> findItem(UUID refundId) {
        return jdbc.query(COLUMNS + FROM + " where r.id = ?", RefundQueryRepository::map, refundId)
            .stream()
            .findFirst();
    }

    private PageResponse<RefundListItemResponse> page(
            String where,
            List<Object> args,
            String order,
            int page,
            int size
    ) {
        Long total = jdbc.queryForObject("select count(*) " + FROM + where, Long.class, args.toArray());
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(size);
        pageArgs.add((long) page * size);

        List<RefundListItemResponse> items = jdbc.query(
            COLUMNS + FROM + where + order + " limit ? offset ?",
            RefundQueryRepository::map,
            pageArgs.toArray()
        );

        return PageResponse.of(items, page, size, total == null ? 0 : total);
    }

    private static RefundListItemResponse map(ResultSet rs, int row) throws SQLException {
        RefundStatus status = RefundStatus.valueOf(rs.getString("status"));
        Instant escalatedAt = instant(rs, "escalated_at");
        Instant resolvedAt = instant(rs, "admin_resolved_at");
        String parties = rs.getString("resolution_contacted_parties");

        return new RefundListItemResponse(
            rs.getObject("id", UUID.class),
            rs.getObject("booking_id", UUID.class),
            RefundReason.valueOf(rs.getString("reason_code")),
            money(rs.getBigDecimal("amount_due")),
            status,
            instant(rs, "due_at"),
            instant(rs, "owner_confirmed_at"),
            instant(rs, "member_confirmed_at"),
            escalatedAt,
            status == RefundStatus.PENDING ? null : money(rs.getBigDecimal("amount_refunded")),
            instant(rs, "funds_returned_at"),
            rs.getString("transfer_reference"),
            rs.getString("booking_code"),
            rs.getString("venue_name"),
            rs.getString("court_name"),
            instant(rs, "starts_at"),
            new MemberParty(rs.getString("member_name"), null, rs.getString("member_phone")),
            new OwnerParty(rs.getString("owner_name"), rs.getString("owner_phone")),
            escalatedAt == null ? null : escalatedAt.plus(ADMIN_RESOLUTION_WINDOW),
            resolvedAt == null ? null : new Resolution(
                rs.getString("resolution_note"),
                parties == null || parties.isBlank() ? List.of() : Arrays.asList(parties.split(",")),
                resolvedAt
            )
        );
    }

    private static long money(BigDecimal value) {
        return value.longValueExact();
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }
}
