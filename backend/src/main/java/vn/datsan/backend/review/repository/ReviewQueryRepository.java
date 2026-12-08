package vn.datsan.backend.review.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.review.dto.ReviewResponse;
import vn.datsan.backend.review.entity.Review;

/**
 * Đọc đánh giá kèm tên tác giả, sân con và địa điểm. Các bảng đó thuộc module khác và chưa có
 * entity chung, nên đọc thẳng bằng SQL; chỉ đọc, không ghi.
 */
@Repository
@RequiredArgsConstructor
public class ReviewQueryRepository {
    private static final String SELECT = """
            select r.id, r.booking_id, c.venue_id, u.full_name, c.court_name, r.rating, r.comment,
                   r.created_at, r.updated_at
            from reviews r
            join bookings b on b.id = r.booking_id
            join courts c on c.id = b.court_id
            join users u on u.id = r.member_account_id
            """;

    private final JdbcClient jdbc;

    public Optional<ReviewResponse> findById(UUID reviewId) {
        return jdbc.sql(SELECT + " where r.id = :id")
                .param("id", reviewId)
                .query(ReviewQueryRepository::map)
                .optional();
    }

    public List<ReviewResponse> findByVenue(UUID venueId, Pageable page) {
        return jdbc.sql(SELECT + " where c.venue_id = :venueId order by " + orderBy(page.getSort())
                        + " limit :limit offset :offset")
                .param("venueId", venueId)
                .param("limit", page.getPageSize())
                .param("offset", page.getOffset())
                .query(ReviewQueryRepository::map)
                .list();
    }

    public long countByVenue(UUID venueId) {
        return jdbc.sql("""
                select count(*) from reviews r
                join bookings b on b.id = r.booking_id
                join courts c on c.id = b.court_id
                where c.venue_id = :venueId
                """)
                .param("venueId", venueId)
                .query(Long.class)
                .single();
    }

    /** Chỉ nhận trường đã qua danh sách cho phép ở controller; luôn chốt thứ tự bằng id. */
    private static String orderBy(Sort sort) {
        StringBuilder sql = new StringBuilder();
        for (Sort.Order order : sort) {
            String column = switch (order.getProperty()) {
                case "createdAt" -> "r.created_at";
                case "rating" -> "r.rating";
                default -> throw new IllegalArgumentException("Unsupported sort " + order.getProperty());
            };
            sql.append(column).append(order.isAscending() ? " asc, " : " desc, ");
        }
        return sql.append("r.id asc").toString();
    }

    private static ReviewResponse map(ResultSet rs, int row) throws SQLException {
        Instant createdAt = instant(rs, "created_at");
        return new ReviewResponse(
                rs.getObject("id", UUID.class),
                rs.getObject("booking_id", UUID.class),
                rs.getObject("venue_id", UUID.class),
                rs.getString("full_name"),
                rs.getString("court_name"),
                rs.getInt("rating"),
                rs.getString("comment"),
                List.of(),
                createdAt,
                instant(rs, "updated_at"),
                createdAt.plus(Review.EDIT_WINDOW));
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }
}
