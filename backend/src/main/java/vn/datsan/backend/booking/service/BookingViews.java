package vn.datsan.backend.booking.service;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.*;
import java.util.*;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import vn.datsan.backend.common.exception.ApiException;
import org.springframework.http.HttpStatus;
import vn.datsan.backend.booking.entity.*;
import vn.datsan.backend.common.exception.ResourceNotFoundException;
import vn.datsan.backend.common.web.*;
import vn.datsan.backend.payment.dto.RefundResponse;
import vn.datsan.backend.payment.entity.*;
import vn.datsan.backend.review.service.ReviewService;

@Service
@RequiredArgsConstructor
public class BookingViews {
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final Clock clock;
    private final EntityManager entityManager;
    private final BookingHoldExpiry expiry;
    private final ReviewService reviews;
    private static final String MEMBER_SCOPE = " where b.member_account_id=? and b.booking_type='MEMBER_BOOKING'";
    private static final String FROM = """
             from bookings b join courts c on c.id=b.court_id join venues v on v.id=c.venue_id
            """;
    private static final String DETAILS = """
            select b.*, c.court_name, v.id as venue_id, v.name as venue_name, v.address, s.name as sport,
                u.full_name, u.phone, g.guest_full_name, g.guest_phone, g.guest_date_of_birth,
                i.subtotal, i.total_amount, i.discount_amount, i.pricing_snapshot,
                coalesce((select sum(o.amount_received) from owner_receipts o where o.booking_id=b.id),0) as received,
                r.id as refund_id,r.reason_code as refund_reason,r.status as refund_status,r.amount_due,r.amount_refunded,
                r.due_at,r.owner_confirmed_at,r.member_confirmed_at,r.escalated_at,r.funds_returned_at,r.transfer_reference
            """ + FROM + """
             left join sports s on s.id=c.sport_id left join users u on u.id=b.member_account_id
             left join booking_guest_details g on g.booking_id=b.id left join booking_invoices i on i.booking_id=b.id
             left join refunds r on r.booking_id=b.id
            """;

    JsonNode one(UUID owner, UUID id) {
        // Receipts and refunds use JPA; this JDBC projection must see those writes before commit.
        entityManager.flush();
        return jdbc.query(DETAILS + " where v.owner_account_id=? and b.id=?", this::ownerView, owner, id)
                .stream().findFirst().orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn."));
    }

    @Transactional(readOnly=true)
    public PageResponse<JsonNode> list(UUID owner, BookingStatus status, BookingType type, LocalDate from,
                                       LocalDate to, int page, int size) {
        var paging = PageParams.of(page, size);
        var where = new StringBuilder(" where v.owner_account_id=?");
        var args = new ArrayList<Object>();
        args.add(owner);
        if (status != null) { where.append(" and b.status=?"); args.add(status.name()); }
        if (type != null) { where.append(" and b.booking_type=?"); args.add(type.name()); }
        if (from != null) {
            where.append(" and b.starts_at>=?");
            args.add(from.atStartOfDay(BookingCheckout.ZONE).toOffsetDateTime());
        }
        if (to != null) {
            where.append(" and b.starts_at<?");
            args.add(to.plusDays(1).atStartOfDay(BookingCheckout.ZONE).toOffsetDateTime());
        }
        long total = jdbc.queryForObject("select count(*)" + FROM + where, Long.class, args.toArray());
        args.add(size);
        args.add(paging.getOffset());
        var items = jdbc.query(DETAILS + where +
                " order by case when b.status='PAID' then 0 else 1 end,b.starts_at desc,b.id limit ? offset ?",
                this::ownerView, args.toArray());
        return PageResponse.of(items, page, size, total);
    }

    @Transactional
    public PageResponse<JsonNode> memberList(UUID member, String group, int page, int size) {
        var paging = PageParams.of(page, size);
        var now = clock.instant();
        var args = new ArrayList<Object>();
        args.add(member);
        String filter = switch (group) {
            case "upcoming" -> "b.status in ('HOLD','PAYMENT_GRACE','PAID') or (b.status='CONFIRMED' and b.ends_at>?)";
            case "played" -> "b.status in ('COMPLETED','NO_SHOW') or (b.status='CONFIRMED' and b.ends_at<=?)";
            case "cancelled" -> "b.status in ('CANCELLED','REFUNDED','EXPIRED')";
            default -> throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_QUERY_PARAMETER", "Nhóm lịch đặt không hợp lệ.");
        };
        if (!group.equals("cancelled")) args.add(now.atOffset(ZoneOffset.UTC));
        expiry.refreshMember(member, now);
        String where = MEMBER_SCOPE + " and (" + filter + ")";
        long total = jdbc.queryForObject("select count(*)" + FROM + where, Long.class, args.toArray());
        String order = group.equals("upcoming") ? "asc" : "desc";
        args.add(size);
        args.add(paging.getOffset());
        List<JsonNode> items = jdbc.query(DETAILS + where + " order by b.starts_at " + order + ", b.id limit ? offset ?",
                this::bookingView, args.toArray());
        return PageResponse.of(items, page, size, total);
    }

    @Transactional
    public JsonNode memberDetail(UUID member, UUID id) {
        expiry.refreshMemberBooking(member, id, clock.instant());
        entityManager.flush(); // Include a refund just opened through JPA in this transaction.
        var booking = jdbc.query(DETAILS + MEMBER_SCOPE + " and b.id=?", this::bookingView, member, id)
                .stream().findFirst().orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn."));
        var history = jdbc.query("""
                select to_status, changed_at, note from booking_status_events
                where booking_id=? order by changed_at, id
                """, (r, index) -> json.createObjectNode().put("status", r.getString("to_status"))
                        .putPOJO("occurredAt", time(r, "changed_at")).put("note", r.getString("note")), id);
        booking.set("statusHistory", json.valueToTree(history));
        return booking;
    }

    private JsonNode ownerView(ResultSet r, int index) throws SQLException {
        var row = bookingView(r, index);
        row.put("actualReceived", r.getLong("received"))
                .putPOJO("resultDeadline", time(r, "ends_at").plus(Duration.ofDays(1)));
        if (BookingType.MEMBER_BOOKING.name().equals(r.getString("booking_type"))) {
            row.putObject("member").put("fullName", r.getString("full_name")).put("phone", r.getString("phone"))
                .putNull("accountCode");
            row.putNull("guest");
        } else {
            row.putNull("member");
            row.putObject("guest").put("fullName",r.getString("guest_full_name")).put("phone",r.getString("guest_phone"))
                .put("dateOfBirth",r.getString("guest_date_of_birth"));
        }
        return row;
    }

    private ObjectNode bookingView(ResultSet r, int index) throws SQLException {
        var row = json.createObjectNode();
        var id = r.getObject("id", UUID.class);
        var type = BookingType.valueOf(r.getString("booking_type"));
        row.put("id", id.toString()).put("bookingType",type.name()).put("bookingCode", r.getString("booking_code"))
            .put("courtId", r.getString("court_id")).put("status", r.getString("status"))
            .put("note", r.getString("note")).put("cancelReason", r.getString("cancellation_reason"));
        row.putObject("place").put("venueId", r.getString("venue_id")).put("venueName", r.getString("venue_name"))
            .put("venueAddress", r.getString("address")).put("courtName", r.getString("court_name")).put("sportName", r.getString("sport"));
        var created = time(r,"created_at");
        var hold = Booking.holdExpiry(type, time(r,"hold_started_at"), created);
        var deadline = time(r,"ends_at").plus(Duration.ofDays(1));
        row.putPOJO("createdAt",created).putPOJO("holdExpiresAt",hold)
            .putPOJO("graceExpiresAt",Booking.graceExpiry(time(r,"grace_deadline"),hold))
            .putPOJO("paidAt",time(r,"paid_at")).putPOJO("approvalDeadline",time(r,"approval_deadline"))
            .putPOJO("startAt",time(r,"starts_at")).putPOJO("endAt",time(r,"ends_at"))
            .putPOJO("confirmedAt",time(r,"confirmed_at")).putPOJO("cancelledAt",time(r,"cancelled_at"))
            .put("resultOverdue","CONFIRMED".equals(r.getString("status"))
                    && clock.instant().isAfter(deadline))
            .putPOJO("review", reviews.findForBooking(id).orElse(null));
        String snapshot = r.getString("pricing_snapshot");
        var invoice = row.putObject("invoice");
        if (snapshot != null && json.readTree(snapshot) instanceof tools.jackson.databind.node.ObjectNode object)
            invoice.setAll(object);
        invoice.put("subtotalAmount",r.getLong("subtotal")).put("totalAmount",r.getLong("total_amount"))
            .put("discountAmount",r.getLong("discount_amount")).put("currency","VND");
        if (!invoice.has("discountCode")) invoice.putNull("discountCode");
        UUID refund = r.getObject("refund_id",UUID.class);
        if (refund == null) row.putNull("refund");
        else {
            var state = RefundStatus.valueOf(r.getString("refund_status"));
            row.putPOJO("refund",new RefundResponse(refund,id,RefundReason.valueOf(r.getString("refund_reason")),
                    r.getLong("amount_due"),state,time(r,"due_at"),time(r,"owner_confirmed_at"),
                    time(r,"member_confirmed_at"),time(r,"escalated_at"),
                    state == RefundStatus.PENDING ? null : r.getLong("amount_refunded"),
                    time(r,"funds_returned_at"),r.getString("transfer_reference")));
        }
        return row;
    }

    private static Instant time(ResultSet r, String name) throws SQLException {
        var value = r.getObject(name,OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }
}
