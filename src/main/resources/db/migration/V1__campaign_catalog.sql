CREATE TABLE advertisers (
    id uuid PRIMARY KEY,
    name varchar(160) NOT NULL CHECK (btrim(name) <> ''),
    contact_email varchar(254) NOT NULL UNIQUE
);

CREATE TABLE publishers (
    id uuid PRIMARY KEY,
    name varchar(160) NOT NULL CHECK (btrim(name) <> ''),
    domain varchar(253) NOT NULL UNIQUE
);

CREATE TABLE campaigns (
    id uuid PRIMARY KEY,
    advertiser_id uuid NOT NULL REFERENCES advertisers(id) ON DELETE RESTRICT,
    name varchar(160) NOT NULL CHECK (btrim(name) <> ''),
    status varchar(16) NOT NULL CHECK (status IN ('DRAFT', 'ACTIVE', 'PAUSED')),
    start_at timestamptz NOT NULL,
    end_at timestamptz NOT NULL,
    bid_cpm_micros bigint NOT NULL CHECK (bid_cpm_micros > 0),
    target_country varchar(2) CHECK (target_country ~ '^[A-Z]{2}$'),
    target_device varchar(16) CHECK (target_device IN ('MOBILE', 'DESKTOP', 'TABLET')),
    CONSTRAINT campaign_schedule CHECK (start_at < end_at)
);

CREATE INDEX campaigns_advertiser_idx ON campaigns (advertiser_id);
CREATE INDEX campaigns_active_schedule_idx ON campaigns (end_at, start_at) WHERE status = 'ACTIVE';

CREATE TABLE creatives (
    id uuid PRIMARY KEY,
    campaign_id uuid NOT NULL REFERENCES campaigns(id) ON DELETE RESTRICT,
    name varchar(160) NOT NULL CHECK (btrim(name) <> ''),
    image_url varchar(2048) NOT NULL,
    destination_url varchar(2048) NOT NULL,
    width integer NOT NULL CHECK (width BETWEEN 1 AND 8192),
    height integer NOT NULL CHECK (height BETWEEN 1 AND 8192)
);

CREATE INDEX creatives_campaign_idx ON creatives (campaign_id);

CREATE TABLE campaign_budgets (
    campaign_id uuid PRIMARY KEY REFERENCES campaigns(id) ON DELETE RESTRICT,
    total_micros bigint NOT NULL CHECK (total_micros > 0),
    daily_limit_micros bigint NOT NULL,
    spent_micros bigint NOT NULL DEFAULT 0 CHECK (spent_micros >= 0),
    reserved_micros bigint NOT NULL DEFAULT 0 CHECK (reserved_micros >= 0),
    CONSTRAINT valid_daily_limit CHECK (daily_limit_micros > 0 AND daily_limit_micros <= total_micros),
    CONSTRAINT within_budget CHECK (spent_micros <= total_micros AND reserved_micros <= total_micros - spent_micros)
);
