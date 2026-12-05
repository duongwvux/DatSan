package vn.datsan.backend.payment.service;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.booking.service.BookingPaymentService;
import vn.datsan.backend.payment.config.PaymentProperties;
import vn.datsan.backend.payment.entity.PaymentRequest;
import vn.datsan.backend.payment.repository.PaymentRequestRepository;

/**
 * Tìm đơn từ nội dung chuyển khoản. Ngân hàng thường thêm tiền tố, đổi chữ hoa, bỏ dấu cách hoặc
 * dấu gạch, nên khớp theo hai bước:
 * <ol>
 *   <li>tách nội dung thành các từ chữ-số và tra đúng mã đơn;</li>
 *   <li>không thấy thì bỏ hết ký tự không phải chữ-số rồi tìm mã của các yêu cầu thanh toán gần đây
 *       nằm bên trong.</li>
 * </ol>
 * Chỉ trả kết quả khi khớp đúng một đơn; nhiều đơn cùng khớp coi như không khớp.
 */
@Component
@RequiredArgsConstructor
public class BookingCodeMatcher {
    private static final int MIN_CODE_LENGTH = 4;

    private final BookingPaymentService bookings;
    private final PaymentRequestRepository requests;
    private final PaymentProperties properties;

    public Optional<UUID> match(String code, String content, Instant now) {
        Set<String> tokens = new LinkedHashSet<>();
        Stream.of(code, content).forEach(text -> tokens.addAll(tokens(text)));

        List<UUID> exact = bookings.findIdsByBookingCodes(tokens);

        if (exact.size() == 1) {
            return Optional.of(exact.get(0));
        }

        if (exact.size() > 1) {
            return Optional.empty();
        }

        String squashed = squash((code == null ? "" : code) + " " + (content == null ? "" : content));

        if (squashed.isEmpty()) {
            return Optional.empty();
        }

        List<UUID> fuzzy = requests.findByCreatedAtAfter(now.minus(properties.matchLookback())).stream()
            .filter(request -> {
                String reference = squash(request.getTransferReference());
                return reference.length() >= MIN_CODE_LENGTH && squashed.contains(reference);
            })
            .map(PaymentRequest::getBookingId)
            .distinct()
            .toList();

        return fuzzy.size() == 1 ? Optional.of(fuzzy.get(0)) : Optional.empty();
    }

    private static Set<String> tokens(String text) {
        Set<String> result = new LinkedHashSet<>();

        if (text == null) {
            return result;
        }

        for (String token : text.toUpperCase(Locale.ROOT).split("[^A-Z0-9]+")) {
            if (token.length() >= MIN_CODE_LENGTH) {
                result.add(token);
            }
        }

        return result;
    }

    private static String squash(String text) {
        return text == null ? "" : text.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
    }
}
