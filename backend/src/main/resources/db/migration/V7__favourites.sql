CREATE TABLE favourites (
    user_id     uuid NOT NULL REFERENCES users ON DELETE CASCADE,
    business_id uuid NOT NULL REFERENCES businesses ON DELETE CASCADE,
    created_at  timestamptz NOT NULL,
    PRIMARY KEY (user_id, business_id)
);

CREATE INDEX favourites_user_created_idx ON favourites (user_id, created_at DESC);
