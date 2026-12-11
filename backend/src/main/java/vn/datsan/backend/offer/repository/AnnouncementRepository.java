package vn.datsan.backend.offer.repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import vn.datsan.backend.offer.entity.Announcement;
import vn.datsan.backend.offer.entity.ContentStatus;

public interface AnnouncementRepository extends JpaRepository<Announcement, UUID> {

    Page<Announcement> findByVenueId(UUID venueId, Pageable pageable);

    Page<Announcement> findByStatus(ContentStatus status, Pageable pageable);

    /** Trang nổi bật: đã duyệt, còn hạn hiển thị, của địa điểm đang công khai; mới duyệt lên trước. */
    @Query(value = """
            select a from Announcement a, Venue v
            where v.id = a.venueId and v.status = vn.datsan.backend.venue.entity.VenueStatus.ACTIVE
              and a.status = vn.datsan.backend.offer.entity.ContentStatus.APPROVED and a.visibleUntil > :now
            order by a.approvedAt desc, a.id
            """,
            countQuery = """
            select count(a) from Announcement a, Venue v
            where v.id = a.venueId and v.status = vn.datsan.backend.venue.entity.VenueStatus.ACTIVE
              and a.status = vn.datsan.backend.offer.entity.ContentStatus.APPROVED and a.visibleUntil > :now
            """)
    Page<Announcement> findVisible(@Param("now") Instant now, Pageable pageable);

    @Query(value = """
            select a from Announcement a, Venue v
            where v.id = a.venueId and v.status = vn.datsan.backend.venue.entity.VenueStatus.ACTIVE
              and a.venueId = :venueId
              and a.status = vn.datsan.backend.offer.entity.ContentStatus.APPROVED and a.visibleUntil > :now
            order by a.approvedAt desc, a.id
            """,
            countQuery = """
            select count(a) from Announcement a, Venue v
            where v.id = a.venueId and v.status = vn.datsan.backend.venue.entity.VenueStatus.ACTIVE
              and a.venueId = :venueId
              and a.status = vn.datsan.backend.offer.entity.ContentStatus.APPROVED and a.visibleUntil > :now
            """)
    Page<Announcement> findVisibleByVenue(
            @Param("venueId") UUID venueId, @Param("now") Instant now, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Announcement a where a.id = :id")
    Optional<Announcement> findForUpdateById(@Param("id") UUID id);
}
