package vn.datsan.backend.review.service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.booking.entity.BookingStatus;
import vn.datsan.backend.booking.service.BookingPaymentService;
import vn.datsan.backend.booking.service.BookingSnapshot;
import vn.datsan.backend.common.exception.ApiException;
import vn.datsan.backend.common.exception.BusinessValidationException;
import vn.datsan.backend.common.exception.FieldErrorResponse;
import vn.datsan.backend.common.exception.ResourceNotFoundException;
import vn.datsan.backend.common.web.PageResponse;
import vn.datsan.backend.notification.entity.NotificationType;
import vn.datsan.backend.notification.service.NotificationService;
import vn.datsan.backend.review.dto.BookingReviewResponse;
import vn.datsan.backend.review.dto.CreateReviewRequest;
import vn.datsan.backend.review.dto.ReviewResponse;
import vn.datsan.backend.review.dto.UpdateReviewRequest;
import vn.datsan.backend.review.entity.Review;
import vn.datsan.backend.review.repository.ReviewQueryRepository;
import vn.datsan.backend.review.repository.ReviewRepository;
import vn.datsan.backend.search.service.VenueSearchService;

/** UC-08 và Q12: chỉ chủ đơn COMPLETED được đánh giá, mỗi đơn một lần, sửa trong 7 ngày. */
@Service
@RequiredArgsConstructor
public class ReviewService {
    private final ReviewRepository reviews;
    private final ReviewQueryRepository views;
    private final BookingPaymentService bookings;
    private final VenueSearchService venues;
    private final NotificationService notifications;
    private final Clock clock;

    @Transactional
    public ReviewResponse create(UUID memberId, UUID bookingId, CreateReviewRequest request) {
        // Đơn của người khác trả 404 như không tồn tại (mục 8).
        BookingSnapshot booking = bookings.find(bookingId)
                .filter(BookingSnapshot::isMemberBooking)
                .filter(found -> memberId.equals(found.memberAccountId()))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn đặt sân."));
        if (booking.status() != BookingStatus.COMPLETED) {
            throw new ApiException(HttpStatus.CONFLICT, "BOOKING_INVALID_STATE",
                    "Chỉ đánh giá được đơn đã chơi xong.");
        }
        rejectImages(request.imageUploadIds());
        if (reviews.existsByBookingId(bookingId)) {
            throw alreadyReviewed();
        }

        Review review = new Review(bookingId, memberId, request.rating(), clean(request.content()), now());
        try {
            reviews.saveAndFlush(review);
        } catch (DataIntegrityViolationException raced) {
            // Hai request đánh giá cùng một đơn chạy song song: UNIQUE(booking_id) chặn request sau.
            throw alreadyReviewed();
        }
        notifyOwner(booking, review);
        return view(review.getId());
    }

    @Transactional
    public ReviewResponse update(UUID memberId, UUID reviewId, UpdateReviewRequest request) {
        Review review = reviews.lockById(reviewId)
                .filter(found -> memberId.equals(found.getMemberAccountId()))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đánh giá."));
        Instant now = now();
        if (!review.isEditableAt(now)) {
            throw new ApiException(HttpStatus.CONFLICT, "REVIEW_EDIT_WINDOW_CLOSED",
                    "Đã quá 7 ngày kể từ lúc đánh giá nên không sửa được nữa.");
        }
        rejectImages(request.imageUploadIds());

        review.edit(request.rating(), request.content() == null ? null : clean(request.content()), now);
        reviews.flush();
        return view(review.getId());
    }

    @Transactional(readOnly = true)
    public PageResponse<ReviewResponse> listByVenue(UUID venueId, Pageable page) {
        venues.requirePublicVenue(venueId);
        List<ReviewResponse> items = views.findByVenue(venueId, page);
        return PageResponse.of(items, page.getPageNumber(), page.getPageSize(), views.countByVenue(venueId));
    }

    /** Cho module booking gắn vào BookingResponse của thành viên. */
    @Transactional(readOnly = true)
    public Optional<BookingReviewResponse> findForBooking(UUID bookingId) {
        return reviews.findByBookingId(bookingId)
                .map(review -> new BookingReviewResponse(review.getId(), review.getRating(), review.getContent(),
                        review.getCreatedAt(), review.editableUntil()));
    }

    /** F42: báo chủ sân có đánh giá mới, lưu cùng transaction với đánh giá. */
    private void notifyOwner(BookingSnapshot booking, Review review) {
        if (booking.ownerAccountId() == null) {
            return;
        }
        notifications.notify(
                booking.ownerAccountId(),
                NotificationType.REVIEW_CREATED,
                "Có đánh giá mới",
                "Đơn %s (%s – %s) được đánh giá %d/5 sao.".formatted(
                        booking.bookingCode(), booking.venueName(), booking.courtName(), review.getRating()),
                "/venues/" + booking.venueId(),
                booking.id());
    }

    /** Cơ sở dữ liệu lưu tới micro giây; cắt trước để response và entity khớp với bản đã lưu. */
    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    private ReviewResponse view(UUID reviewId) {
        return views.findById(reviewId).orElseThrow();
    }

    /** Backend chưa có API tải tệp nên chưa có mã ảnh nào hợp lệ. */
    private static void rejectImages(List<UUID> imageUploadIds) {
        if (imageUploadIds != null && !imageUploadIds.isEmpty()) {
            throw new BusinessValidationException(List.of(new FieldErrorResponse(
                    "imageUploadIds", "UPLOAD_NOT_FOUND", "Không tìm thấy ảnh đã tải lên.")));
        }
    }

    private static String clean(String content) {
        return content == null ? "" : content.strip();
    }

    private static ApiException alreadyReviewed() {
        return new ApiException(HttpStatus.CONFLICT, "REVIEW_ALREADY_EXISTS", "Bạn đã đánh giá đơn này.");
    }
}
