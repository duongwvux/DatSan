package vn.datsan.backend.venue.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import static org.springframework.http.HttpStatus.CONFLICT;
import vn.datsan.backend.common.exception.ApiException;

@Service
@RequiredArgsConstructor
public class PricingService {
    private final JdbcTemplate jdbc;
    public record Line(Instant startAt, Instant endAt, String label, BigDecimal pricePerHour, BigDecimal amount) {}
    public record Invoice(BigDecimal subtotalAmount, BigDecimal discountAmount, BigDecimal totalAmount,
                          String currency, String discountCode, List<Line> lines) {}
    public record Price(UUID discountId, Invoice invoice) {}
    private record Discount(UUID id, BigDecimal percent) {}

    public Price price(UUID court, ZonedDateTime start, ZonedDateTime end, String code, Instant now, boolean reserve) {
        var lines = new ArrayList<Line>();
        BigDecimal subtotal = BigDecimal.ZERO;
        for (var t = start; t.isBefore(end); t = t.plusMinutes(30)) {
            var rates = jdbc.queryForList("""
                    select price_per_30min from court_price_rules
                    where court_id=? and is_active and (weekday is null or weekday=?)
                    and from_time<=? and to_time>=? and (valid_from is null or valid_from<=?)
                    and (valid_until is null or valid_until>=?)
                    """, BigDecimal.class, court, t.getDayOfWeek().getValue(), t.toLocalTime(),
                    t.plusMinutes(30).toLocalTime(), t.toLocalDate(), t.toLocalDate());
            if (rates.size() != 1) throw new ApiException(CONFLICT, "COURT_UNAVAILABLE", "Khung giờ chưa có giá xác định.");
            var amount = rates.getFirst();
            lines.add(new Line(t.toInstant(), t.plusMinutes(30).toInstant(), "Giá sân", amount.multiply(BigDecimal.TWO), amount));
            subtotal = subtotal.add(amount);
        }
        Discount discount = null;
        if (code != null && !code.isBlank()) {
            var discounts = jdbc.query("""
                    select d.id, d.discount_percent from discount_codes d
                    join discount_code_courts m on m.discount_code_id=d.id
                    join courts c on c.id=m.court_id and c.venue_id=d.venue_id
                    where c.id=? and d.code=? and d.approval_status='APPROVED'
                    and d.valid_from<=? and d.valid_until>?
                    """ + (reserve ? " for update" : ""), (r,i) -> new Discount(r.getObject(1, UUID.class), r.getBigDecimal(2)),
                    court, code, now.atOffset(ZoneOffset.UTC), now.atOffset(ZoneOffset.UTC));
            if (discounts.isEmpty() || jdbc.queryForObject(
                    "select count(*) from bookings where discount_code_id=? and status<>'EXPIRED'",
                    Integer.class, discounts.getFirst().id()) > 0)
                throw new ApiException(CONFLICT, "DISCOUNT_CODE_INVALID", "Mã giảm giá không còn khả dụng.");
            discount = discounts.getFirst();
        }
        var reduction = discount == null ? BigDecimal.ZERO :
                subtotal.multiply(discount.percent()).movePointLeft(2).setScale(0, RoundingMode.HALF_UP);
        return new Price(discount == null ? null : discount.id(), new Invoice(subtotal, reduction,
                subtotal.subtract(reduction), "VND", discount == null ? null : code, lines));
    }
}
