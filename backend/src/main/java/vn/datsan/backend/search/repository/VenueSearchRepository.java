package vn.datsan.backend.search.repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.search.dto.SportResponse;
import vn.datsan.backend.search.dto.VenueSearchCriteria;

/**
 * Đọc địa điểm, sân con, môn và giờ mở cửa cho trang công khai. Các bảng này thuộc module venue
 * (TV4) và review; module search chỉ đọc, không ghi.
 */
@Repository
@RequiredArgsConstructor
public class VenueSearchRepository {
    private static final double EARTH_RADIUS_KM = 6371.0;

    /**
     * Giá thấp nhất mỗi giờ. Bảng giá {@code court_price_rules} chưa có trên nhánh chính nên tạm
     * là 0; khi có thì thay bằng truy vấn con trên bảng giá, các bộ lọc và sắp xếp giữ nguyên.
     */
    private static final String MIN_PRICE_PER_HOUR = "0";

    private static final String RATINGS = """
            select c.venue_id, round(avg(cast(r.rating as decimal(5, 2))), 1) as rating_average,
                   count(*) as rating_count
            from reviews r
            join bookings b on b.id = r.booking_id
            join courts c on c.id = b.court_id
            group by c.venue_id
            """;

    /**
     * Khoảng cách theo công thức haversine (km); null khi địa điểm chưa có tọa độ. {@code least} chặn
     * sai số làm đối số asin vượt 1, nhưng bỏ qua NULL nên phải loại địa điểm thiếu tọa độ trước.
     */
    private static final String DISTANCE = """
            case when v.latitude is null or v.longitude is null then null
            else %s * 2 * asin(least(1.0, sqrt(
                power(sin(radians(cast(v.latitude as double precision) - :lat) / 2), 2)
                + cos(radians(:lat)) * cos(radians(cast(v.latitude as double precision)))
                  * power(sin(radians(cast(v.longitude as double precision) - :lng) / 2), 2))))
            end""".formatted(EARTH_RADIUS_KM);

    private final JdbcClient jdbc;

    public record VenueRow(
            UUID id,
            String name,
            String address,
            String district,
            BigDecimal latitude,
            BigDecimal longitude,
            BigDecimal ratingAverage,
            long ratingCount,
            long minPricePerHour,
            Double distanceKm
    ) {
    }

    public record VenueInfo(String description, String ownerName, String contactPhone, Instant createdAt) {
    }

    public record CourtRow(UUID id, String name, UUID sportId, String sportName) {
    }

    public record HoursRow(UUID courtId, int weekday, LocalTime opensAt, LocalTime closesAt, boolean closed) {
    }

    public List<VenueRow> search(VenueSearchCriteria criteria, Pageable page) {
        Query query = where(criteria);
        query.params.put("limit", page.getPageSize());
        query.params.put("offset", page.getOffset());
        return jdbc.sql(select(criteria.hasLocation()) + query.sql + " order by " + orderBy(page.getSort())
                        + " limit :limit offset :offset")
                .params(query.params)
                .query(VenueSearchRepository::mapVenue)
                .list();
    }

    public long count(VenueSearchCriteria criteria) {
        Query query = where(criteria);
        return jdbc.sql("select count(*) from venues v left join (" + RATINGS + ") rt on rt.venue_id = v.id"
                        + query.sql)
                .params(query.params)
                .query(Long.class)
                .single();
    }

    /** Địa điểm đang công khai ({@code ACTIVE}); địa điểm ẩn coi như không tồn tại. */
    public Optional<VenueRow> findPublic(UUID venueId) {
        return jdbc.sql(select(false) + " where v.status = 'ACTIVE' and v.id = :id")
                .param("id", venueId)
                .query(VenueSearchRepository::mapVenue)
                .optional();
    }

    public boolean existsPublic(UUID venueId) {
        return jdbc.sql("select count(*) from venues where id = :id and status = 'ACTIVE'")
                .param("id", venueId)
                .query(Long.class)
                .single() > 0;
    }

    public Optional<VenueInfo> findInfo(UUID venueId) {
        return jdbc.sql("""
                select v.description, v.contact_phone, v.created_at, u.full_name
                from venues v join users u on u.id = v.owner_account_id
                where v.id = :id
                """)
                .param("id", venueId)
                .query((rs, row) -> new VenueInfo(rs.getString("description"), rs.getString("full_name"),
                        rs.getString("contact_phone"), instant(rs, "created_at")))
                .optional();
    }

    /** Môn của các sân con đang hoạt động, theo từng địa điểm. */
    public Map<UUID, List<SportResponse>> sportsOf(Collection<UUID> venueIds) {
        Map<UUID, List<SportResponse>> result = new HashMap<>();
        if (venueIds.isEmpty()) {
            return result;
        }
        jdbc.sql("""
                select distinct c.venue_id, s.id, s.name
                from courts c join sports s on s.id = c.sport_id
                where c.status = 'ACTIVE' and c.venue_id in (:ids)
                order by s.name, s.id
                """)
                .param("ids", venueIds)
                .query(rs -> {
                    result.computeIfAbsent(rs.getObject("venue_id", UUID.class), id -> new ArrayList<>())
                            .add(new SportResponse(rs.getObject("id", UUID.class), rs.getString("name")));
                });
        return result;
    }

    /**
     * URL ảnh của từng địa điểm theo thứ tự chủ sân sắp xếp, ảnh đầu là ảnh bìa. Chỉ lấy tệp công khai
     * {@code VENUE_IMAGE}: {@code storage_key} của tệp riêng tư chứa khóa truy cập, không được trả ra.
     */
    public Map<UUID, List<String>> imageUrlsOf(Collection<UUID> venueIds) {
        Map<UUID, List<String>> result = new HashMap<>();
        if (venueIds.isEmpty()) {
            return result;
        }
        jdbc.sql("""
                select m.venue_id, f.storage_key
                from venue_media m join files f on f.id = m.file_id
                where f.purpose = 'VENUE_IMAGE' and m.venue_id in (:ids)
                order by m.display_order, f.id
                """)
                .param("ids", venueIds)
                .query(rs -> {
                    result.computeIfAbsent(rs.getObject("venue_id", UUID.class), id -> new ArrayList<>())
                            .add(rs.getString("storage_key"));
                });
        return result;
    }

    public List<CourtRow> activeCourts(UUID venueId) {
        return jdbc.sql("""
                select c.id, c.court_name, c.sport_id, s.name as sport_name
                from courts c join sports s on s.id = c.sport_id
                where c.venue_id = :id and c.status = 'ACTIVE'
                order by c.court_name, c.id
                """)
                .param("id", venueId)
                .query((rs, row) -> new CourtRow(rs.getObject("id", UUID.class), rs.getString("court_name"),
                        rs.getObject("sport_id", UUID.class), rs.getString("sport_name")))
                .list();
    }

    public List<HoursRow> openingHours(Collection<UUID> courtIds) {
        if (courtIds.isEmpty()) {
            return List.of();
        }
        return jdbc.sql("""
                select court_id, weekday, opens_at, closes_at, is_closed
                from court_opening_hours
                where court_id in (:ids)
                order by weekday
                """)
                .param("ids", courtIds)
                .query((rs, row) -> new HoursRow(rs.getObject("court_id", UUID.class), rs.getInt("weekday"),
                        rs.getObject("opens_at", LocalTime.class), rs.getObject("closes_at", LocalTime.class),
                        rs.getBoolean("is_closed")))
                .list();
    }

    public List<SportResponse> sports(Pageable page) {
        return jdbc.sql("select id, name from sports order by name, id limit :limit offset :offset")
                .param("limit", page.getPageSize())
                .param("offset", page.getOffset())
                .query((rs, row) -> new SportResponse(rs.getObject("id", UUID.class), rs.getString("name")))
                .list();
    }

    public long countSports() {
        return jdbc.sql("select count(*) from sports").query(Long.class).single();
    }

    private static String select(boolean withDistance) {
        return """
                select v.id, v.name, v.address, v.district, v.latitude, v.longitude,
                       rt.rating_average as rating_average, coalesce(rt.rating_count, 0) as rating_count,
                       %s as min_price_per_hour, %s as distance_km
                from venues v
                left join (%s) rt on rt.venue_id = v.id
                """.formatted(MIN_PRICE_PER_HOUR, withDistance ? DISTANCE : "cast(null as double precision)",
                RATINGS);
    }

    private record Query(String sql, Map<String, Object> params) {
    }

    private static Query where(VenueSearchCriteria criteria) {
        StringBuilder sql = new StringBuilder(" where v.status = 'ACTIVE'");
        Map<String, Object> params = new LinkedHashMap<>();

        if (criteria.q() != null) {
            sql.append(" and (lower(v.name) like :q escape '\\' or lower(v.address) like :q escape '\\')");
            params.put("q", "%" + escapeLike(criteria.q().toLowerCase(Locale.ROOT)) + "%");
        }
        if (criteria.sportId() != null) {
            sql.append("""
                     and exists (select 1 from courts c
                                 where c.venue_id = v.id and c.status = 'ACTIVE' and c.sport_id = :sportId)""");
            params.put("sportId", criteria.sportId());
        }
        if (criteria.district() != null) {
            sql.append(" and v.district = :district");
            params.put("district", criteria.district());
        }
        if (criteria.minPrice() != null) {
            sql.append(" and ").append(MIN_PRICE_PER_HOUR).append(" >= :minPrice");
            params.put("minPrice", criteria.minPrice());
        }
        if (criteria.maxPrice() != null) {
            sql.append(" and ").append(MIN_PRICE_PER_HOUR).append(" <= :maxPrice");
            params.put("maxPrice", criteria.maxPrice());
        }
        if (criteria.minRating() != null) {
            sql.append(" and coalesce(rt.rating_average, 0) >= :minRating");
            params.put("minRating", criteria.minRating());
        }
        if (Boolean.TRUE.equals(criteria.featured())) {
            // Chưa có cờ "nổi bật" trong dữ liệu địa điểm nên chưa địa điểm nào được đánh dấu.
            sql.append(" and 1 = 0");
        }
        if (criteria.hasLocation()) {
            params.put("lat", criteria.lat());
            params.put("lng", criteria.lng());
        }
        return new Query(sql.toString(), params);
    }

    /** Sắp xếp theo cột của câu select; luôn chốt thứ tự bằng tên và id để phân trang ổn định. */
    private static String orderBy(Sort sort) {
        StringBuilder sql = new StringBuilder();
        for (Sort.Order order : sort) {
            String direction = order.isAscending() ? " asc" : " desc";
            switch (order.getProperty()) {
                case "ratingAverage" -> sql.append("rating_average").append(direction)
                        .append(" nulls last, rating_count").append(direction).append(", ");
                case "minPricePerHour" -> sql.append("min_price_per_hour").append(direction).append(", ");
                case "distance" -> sql.append("distance_km").append(direction).append(" nulls last, ");
                default -> throw new IllegalArgumentException("Unsupported sort " + order.getProperty());
            }
        }
        return sql.append("v.name asc, v.id asc").toString();
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static VenueRow mapVenue(ResultSet rs, int row) throws SQLException {
        double distance = rs.getDouble("distance_km");
        Double distanceKm = rs.wasNull() ? null : distance;
        return new VenueRow(
                rs.getObject("id", UUID.class),
                rs.getString("name"),
                rs.getString("address"),
                rs.getString("district"),
                rs.getBigDecimal("latitude"),
                rs.getBigDecimal("longitude"),
                rs.getBigDecimal("rating_average"),
                rs.getLong("rating_count"),
                rs.getLong("min_price_per_hour"),
                distanceKm);
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }
}
