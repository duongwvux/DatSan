package vn.datsan.backend.stats.service;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.common.exception.ApiException;
import vn.datsan.backend.common.exception.BusinessValidationException;
import vn.datsan.backend.common.exception.FieldErrorResponse;
import vn.datsan.backend.common.exception.ResourceNotFoundException;
import vn.datsan.backend.common.web.PageResponse;
import vn.datsan.backend.stats.dto.CommissionStatementResponse;
import vn.datsan.backend.stats.dto.RemitStatementRequest;
import vn.datsan.backend.stats.entity.CommissionRemittance;
import vn.datsan.backend.stats.entity.CommissionStatement;
import vn.datsan.backend.stats.entity.CommissionStatementStatus;
import vn.datsan.backend.stats.repository.CommissionRemittanceRepository;
import vn.datsan.backend.stats.repository.CommissionStatementRepository;
import vn.datsan.backend.user.repository.StoredFileRepository;
import vn.datsan.backend.venue.entity.Venue;
import vn.datsan.backend.venue.service.OwnerVenueService;

/** UC-16 (nên có): Danh sách sao kê hoa hồng theo tháng và ghi nhận nộp phí. */
@Service
@RequiredArgsConstructor
public class OwnerCommissionService {
    private final OwnerVenueService ownerVenues;
    private final CommissionStatementRepository statements;
    private final CommissionRemittanceRepository remittances;
    private final StoredFileRepository files;

    @Transactional(readOnly = true)
    public PageResponse<CommissionStatementResponse> listStatements(UUID ownerAccountId, Pageable pageable) {
        Venue venue = ownerVenues.requireOwnedVenue(ownerAccountId);
        Page<CommissionStatement> page = statements.findByVenueIdOrderByPeriodMonthDesc(venue.getId(), pageable);

        List<UUID> statementIds = page.getContent().stream().map(CommissionStatement::getId).toList();
        Map<UUID, CommissionRemittance> remittanceMap = statementIds.isEmpty()
                ? Map.of()
                : remittances.findByStatementIdIn(statementIds).stream()
                        .collect(Collectors.toMap(CommissionRemittance::getStatementId, r -> r));

        return PageResponse.of(page, s -> toResponse(s, remittanceMap.get(s.getId())));
    }

    @Transactional
    public CommissionStatementResponse remit(
            UUID ownerAccountId,
            UUID statementId,
            RemitStatementRequest request
    ) {
        Venue venue = ownerVenues.requireOwnedVenue(ownerAccountId);
        CommissionStatement statement = statements.findByIdAndVenueId(statementId, venue.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bảng sao kê."));

        if (statement.getStatus() != CommissionStatementStatus.ISSUED) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "STATEMENT_INVALID_STATE",
                    "Sao kê này đã được nộp."
            );
        }

        if (request.amount() != statement.commissionAmountVnd()) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "REMITTANCE_AMOUNT_MISMATCH",
                    "Số tiền nộp phải bằng đúng số phí hoa hồng trên sao kê."
            );
        }

        if (request.proofFileId() != null && !files.existsById(request.proofFileId())) {
            throw new BusinessValidationException(List.of(
                    new FieldErrorResponse("proofFileId", "RESOURCE_NOT_FOUND", "Không tìm thấy tệp chứng từ.")
            ));
        }

        CommissionRemittance remittance = remittances.save(new CommissionRemittance(
                statement.getId(),
                request.amount(),
                request.remittedAt(),
                request.transferReference().trim(),
                request.proofFileId()
        ));
        statement.markRemitted();

        return toResponse(statement, remittance);
    }

    private static CommissionStatementResponse toResponse(
            CommissionStatement statement,
            CommissionRemittance remittance
    ) {
        String month = "%04d-%02d".formatted(
                statement.getPeriodMonth().getYear(),
                statement.getPeriodMonth().getMonthValue()
        );
        CommissionStatementResponse.RemittanceItem remittanceItem = remittance == null
                ? null
                : new CommissionStatementResponse.RemittanceItem(
                        remittance.amountVnd(),
                        remittance.getTransferredAt(),
                        remittance.getReferenceCode()
                );
        return new CommissionStatementResponse(
                statement.getId(),
                month,
                statement.totalReceivedVnd(),
                statement.commissionAmountVnd(),
                statement.getStatus(),
                statement.getIssuedAt(),
                statement.getDueAt(),
                remittanceItem
        );
    }
}
