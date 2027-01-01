CREATE TABLE events (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    organizer_id uuid         NOT NULL,
    name         varchar(200) NOT NULL,
    starts_at    timestamptz  NOT NULL,
    venue        varchar(200) NOT NULL,
    capacity     integer      NOT NULL,
    price_cents  bigint       NOT NULL,
    status       varchar(20)  NOT NULL DEFAULT 'DRAFT',
    created_at   timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT fk_events_organizer FOREIGN KEY (organizer_id) REFERENCES accounts (id),
    CONSTRAINT ck_events_capacity CHECK (capacity >= 1),
    CONSTRAINT ck_events_price CHECK (price_cents > 0),
    CONSTRAINT ck_events_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'CANCELLED'))
);

CREATE INDEX ix_events_organizer ON events (organizer_id, starts_at);
