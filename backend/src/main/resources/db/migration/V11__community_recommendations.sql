CREATE TABLE community_recommendations (
    id                       uuid PRIMARY KEY,
    submitter_id             uuid        NOT NULL REFERENCES users ON DELETE CASCADE,
    name                     varchar(100) NOT NULL,
    description              varchar(1000),
    category_id              uuid        NOT NULL REFERENCES categories,
    suburb                   varchar(80) NOT NULL,
    contact_phone            varchar(20),
    contact_permission       boolean     NOT NULL DEFAULT false,
    contact_permission_at    timestamptz,
    photo_key                varchar(200),
    photo_thumb_key          varchar(200),
    status                   varchar(40) NOT NULL
        CHECK (status IN ('SUBMITTED', 'UNDER_REVIEW', 'AWAITING_OWNER_CONFIRMATION', 'OWNER_CONFIRMED', 'REJECTED')),
    possible_duplicate       boolean     NOT NULL DEFAULT false,
    business_id              uuid UNIQUE REFERENCES businesses ON DELETE SET NULL,
    created_at               timestamptz NOT NULL,
    updated_at               timestamptz NOT NULL,
    CHECK (contact_phone IS NULL OR contact_permission),
    CHECK ((contact_permission AND contact_permission_at IS NOT NULL)
        OR (NOT contact_permission AND contact_permission_at IS NULL))
);

CREATE INDEX community_recommendations_submitter_idx
    ON community_recommendations (submitter_id, created_at DESC);
CREATE INDEX community_recommendations_status_idx
    ON community_recommendations (status, created_at);
CREATE INDEX community_recommendations_name_trgm_idx
    ON community_recommendations USING gin (name gin_trgm_ops);
CREATE UNIQUE INDEX community_recommendations_submitter_name_area_idx
    ON community_recommendations (submitter_id, lower(name), lower(suburb))
    WHERE status <> 'REJECTED';

CREATE TABLE recommendation_claim_invitations (
    id                 uuid PRIMARY KEY,
    recommendation_id  uuid        NOT NULL REFERENCES community_recommendations ON DELETE CASCADE,
    phone              varchar(20) NOT NULL,
    token_hash         varchar(64) NOT NULL UNIQUE,
    expires_at         timestamptz NOT NULL,
    consumed_at        timestamptz,
    created_at         timestamptz NOT NULL
);
CREATE INDEX recommendation_claim_invites_idx
    ON recommendation_claim_invitations (recommendation_id, expires_at DESC);
