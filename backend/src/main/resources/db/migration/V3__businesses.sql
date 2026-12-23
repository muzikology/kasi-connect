CREATE TABLE categories (
    id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    parent_id  uuid REFERENCES categories,
    name       varchar(80) NOT NULL,
    slug       varchar(80) NOT NULL UNIQUE,
    sort_order integer     NOT NULL DEFAULT 0
);

CREATE TABLE businesses (
    id                   uuid PRIMARY KEY,
    owner_id             uuid REFERENCES users ON DELETE CASCADE,
    owner_phone          varchar(20)  NOT NULL,
    agent_id             uuid REFERENCES users ON DELETE SET NULL,
    name                 varchar(100) NOT NULL,
    description          varchar(1000),
    phone                varchar(20),
    whatsapp             varchar(20),
    status               varchar(20)  NOT NULL
        CHECK (status IN ('DRAFT', 'PENDING_REVIEW', 'PUBLISHED', 'REJECTED', 'SUSPENDED')),
    offers_delivery      boolean      NOT NULL,
    offers_collection    boolean      NOT NULL,
    home_based           boolean      NOT NULL,
    status_reason        varchar(500),
    pending_name         varchar(100),
    pending_categories   boolean      NOT NULL DEFAULT false,
    identity_verified    boolean      NOT NULL DEFAULT false,
    submitted_at         timestamptz,
    published_at         timestamptz,
    details_confirmed_at timestamptz,
    created_at           timestamptz  NOT NULL,
    updated_at           timestamptz  NOT NULL,
    version              bigint       NOT NULL
);
CREATE INDEX businesses_owner_idx ON businesses (owner_id);
CREATE INDEX businesses_owner_phone_idx ON businesses (owner_phone) WHERE owner_id IS NULL;
CREATE INDEX businesses_status_idx ON businesses (status, submitted_at);
CREATE INDEX businesses_name_trgm_idx ON businesses USING gin (name gin_trgm_ops);
CREATE INDEX businesses_text_idx ON businesses
    USING gin (to_tsvector('simple', name || ' ' || coalesce(description, '')));

CREATE TABLE business_locations (
    business_id      uuid PRIMARY KEY REFERENCES businesses ON DELETE CASCADE,
    latitude         double precision CHECK (latitude BETWEEN -90 AND 90),
    longitude        double precision CHECK (longitude BETWEEN -180 AND 180),
    public_latitude  double precision,
    public_longitude double precision,
    public_geo       geography(Point, 4326) GENERATED ALWAYS AS (
        ST_SetSRID(ST_MakePoint(public_longitude, public_latitude), 4326)::geography) STORED,
    suburb           varchar(80),
    landmark         varchar(200),
    street_address   varchar(200)
);
CREATE INDEX business_locations_geo_idx ON business_locations USING gist (public_geo);

CREATE TABLE business_categories (
    business_id uuid    NOT NULL REFERENCES businesses ON DELETE CASCADE,
    category_id uuid    NOT NULL REFERENCES categories,
    pending     boolean NOT NULL,
    PRIMARY KEY (business_id, category_id, pending)
);
CREATE INDEX business_categories_category_idx ON business_categories (category_id);

CREATE TABLE catalogue_items (
    id          uuid PRIMARY KEY,
    business_id uuid         NOT NULL REFERENCES businesses ON DELETE CASCADE,
    type        varchar(10)  NOT NULL CHECK (type IN ('PRODUCT', 'SERVICE')),
    name        varchar(100) NOT NULL,
    description varchar(500),
    price       numeric(12, 2) CHECK (price >= 0),
    currency    varchar(3)   NOT NULL CHECK (currency = 'ZAR'),
    available   boolean      NOT NULL,
    created_at  timestamptz  NOT NULL,
    updated_at  timestamptz  NOT NULL
);
CREATE INDEX catalogue_items_business_idx ON catalogue_items (business_id);
CREATE INDEX catalogue_items_name_trgm_idx ON catalogue_items USING gin (name gin_trgm_ops);

CREATE TABLE business_hours (
    business_id uuid    NOT NULL REFERENCES businesses ON DELETE CASCADE,
    day_of_week integer NOT NULL CHECK (day_of_week BETWEEN 1 AND 7),
    opens       time    NOT NULL,
    closes      time    NOT NULL,
    PRIMARY KEY (business_id, day_of_week, opens)
);

CREATE TABLE business_photos (
    id          uuid PRIMARY KEY,
    business_id uuid         NOT NULL REFERENCES businesses ON DELETE CASCADE,
    storage_key varchar(200) NOT NULL,
    thumb_key   varchar(200) NOT NULL,
    pending     boolean      NOT NULL,
    created_at  timestamptz  NOT NULL
);
CREATE INDEX business_photos_business_idx ON business_photos (business_id, created_at);

CREATE TABLE business_verifications (
    id          uuid PRIMARY KEY,
    business_id uuid        NOT NULL REFERENCES businesses ON DELETE CASCADE,
    type        varchar(20) NOT NULL CHECK (type IN ('IDENTITY')),
    verified    boolean     NOT NULL,
    note        varchar(500),
    decided_by  uuid        NOT NULL,
    created_at  timestamptz NOT NULL
);

CREATE TABLE listing_reports (
    id              uuid PRIMARY KEY,
    business_id     uuid        NOT NULL REFERENCES businesses ON DELETE CASCADE,
    reporter_id     uuid REFERENCES users ON DELETE SET NULL,
    ip_hash         varchar(64),
    reason          varchar(30) NOT NULL,
    details         varchar(500),
    status          varchar(20) NOT NULL CHECK (status IN ('OPEN', 'RESOLVED', 'DISMISSED')),
    resolution_note varchar(500),
    resolved_by     uuid,
    resolved_at     timestamptz,
    created_at      timestamptz NOT NULL
);
CREATE INDEX listing_reports_status_idx ON listing_reports (status, created_at);
