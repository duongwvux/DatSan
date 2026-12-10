CREATE UNIQUE INDEX uq_venue_payout_accounts_active
    ON venue_payout_accounts (venue_id)
    WHERE is_active = TRUE;

CREATE UNIQUE INDEX uq_blacklist_entries_active
    ON blacklist_entries (venue_id, member_account_id)
    WHERE unblocked_at IS NULL;
