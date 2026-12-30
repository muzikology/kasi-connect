CREATE TABLE promotions (
    id          uuid PRIMARY KEY,
    business_id uuid NOT NULL REFERENCES businesses ON DELETE CASCADE,
    title       varchar(120) NOT NULL CHECK (length(trim(title)) BETWEEN 1 AND 120),
    description varchar(500) CHECK (description IS NULL OR length(trim(description)) BETWEEN 1 AND 500),
    starts_at   timestamptz NOT NULL,
    ends_at     timestamptz NOT NULL,
    ended_at    timestamptz,
    created_at  timestamptz NOT NULL,
    updated_at  timestamptz NOT NULL,
    CHECK (ends_at > starts_at),
    CHECK (ends_at <= starts_at + interval '30 days')
);

CREATE INDEX promotions_business_created_idx ON promotions (business_id, created_at DESC);
CREATE INDEX promotions_active_business_idx ON promotions (business_id, ends_at)
    WHERE ended_at IS NULL;
