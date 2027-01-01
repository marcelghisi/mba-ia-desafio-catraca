CREATE TABLE tickets (
    id                uuid PRIMARY KEY,
    event_id          uuid        NOT NULL,
    buyer_account_id  uuid,
    code              varchar(8)  NOT NULL,
    status            varchar(20) NOT NULL DEFAULT 'PENDING',
    price_paid_cents  bigint      NOT NULL,
    checked_in        boolean     NOT NULL DEFAULT false,
    gateway_answer    varchar(20) NOT NULL,
    gateway_answer_at timestamptz NOT NULL,
    created_at        timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT fk_tickets_event FOREIGN KEY (event_id) REFERENCES events (id),
    CONSTRAINT fk_tickets_buyer FOREIGN KEY (buyer_account_id) REFERENCES accounts (id),
    CONSTRAINT uq_tickets_code UNIQUE (code),
    CONSTRAINT ck_tickets_status CHECK (status IN ('PENDING', 'CONFIRMED', 'DECLINED', 'CANCELLED', 'REFUNDED')),
    CONSTRAINT ck_tickets_price CHECK (price_paid_cents > 0),
    CONSTRAINT ck_tickets_gateway_answer CHECK (gateway_answer IN ('CONFIRMED', 'DECLINED'))
);

CREATE INDEX ix_tickets_occupied ON tickets (event_id) WHERE status IN ('PENDING', 'CONFIRMED');
CREATE INDEX ix_tickets_awaiting_gateway ON tickets (gateway_answer_at) WHERE status = 'PENDING';
CREATE INDEX ix_tickets_buyer ON tickets (buyer_account_id, created_at);
