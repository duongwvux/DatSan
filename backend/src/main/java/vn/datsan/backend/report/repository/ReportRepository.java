package vn.datsan.backend.report.repository;

import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import vn.datsan.backend.report.entity.Report;
import vn.datsan.backend.report.entity.ReportStatus;

public interface ReportRepository extends JpaRepository<Report, UUID> {

    Page<Report> findByReporterAccountIdOrderByCreatedAtDesc(UUID reporterAccountId, Pageable pageable);

    Page<Report> findAllByOrderByCreatedAtDesc(Pageable pageable);

    /** Báo cáo cũ nhất lên trước để quản trị viên xử lý theo thứ tự gửi. */
    Page<Report> findByStatusOrderByCreatedAtAsc(ReportStatus status, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Report r where r.id = :id")
    Optional<Report> findForUpdateById(@Param("id") UUID id);
}
