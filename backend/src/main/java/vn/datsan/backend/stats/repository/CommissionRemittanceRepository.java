package vn.datsan.backend.stats.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import vn.datsan.backend.stats.entity.CommissionRemittance;

public interface CommissionRemittanceRepository extends JpaRepository<CommissionRemittance, UUID> {

    Optional<CommissionRemittance> findByStatementId(UUID statementId);

    List<CommissionRemittance> findByStatementIdIn(Collection<UUID> statementIds);
}
