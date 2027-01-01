ALTER TABLE tickets
    ADD COLUMN buyer_email varchar(254),
    ADD CONSTRAINT ck_tickets_buyer CHECK (num_nonnulls(buyer_account_id, buyer_email) = 1);
