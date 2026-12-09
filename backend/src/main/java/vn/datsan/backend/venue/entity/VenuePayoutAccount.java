package vn.datsan.backend.venue.entity;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "venue_payout_accounts")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class VenuePayoutAccount {

    @Id
    private UUID id;

    @Column(name = "venue_id", nullable = false)
    private UUID venueId;

    @Column(name = "bank_bin", nullable = false, length = 10)
    private String bankBin;

    @Column(name = "bank_name", nullable = false, length = 150)
    private String bankName;

    @Column(name = "account_holder_name", nullable = false, length = 180)
    private String accountHolderName;

    @Column(name = "account_number", nullable = false, length = 40)
    private String accountNumber;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public VenuePayoutAccount(
            UUID venueId,
            String bankBin,
            String bankName,
            String accountHolderName,
            String accountNumber,
            Instant createdAt
    ) {
        this.id = UUID.randomUUID();
        this.venueId = Objects.requireNonNull(venueId);
        this.bankBin = Objects.requireNonNull(bankBin);
        this.bankName = Objects.requireNonNull(bankName);
        this.accountHolderName = Objects.requireNonNull(accountHolderName);
        this.accountNumber = Objects.requireNonNull(accountNumber);
        this.active = true;
        this.createdAt = Objects.requireNonNull(createdAt);
    }

    public void deactivate() {
        this.active = false;
    }

    public String maskedAccountNumber() {
        if (accountNumber.length() <= 4) {
            return "•••• " + accountNumber;
        }
        return "•••• " + accountNumber.substring(accountNumber.length() - 4);
    }
}
