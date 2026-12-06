INSERT INTO roles (name, description) VALUES
    ('USER',  'Standard platform user'),
    ('ADMIN', 'Platform administrator')
ON CONFLICT (name) DO NOTHING;

CREATE TABLE exchanges (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code       VARCHAR(8) NOT NULL UNIQUE,
    name       VARCHAR(64) NOT NULL,
    timezone   VARCHAR(64) NOT NULL DEFAULT 'Asia/Kolkata',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

INSERT INTO exchanges (code, name) VALUES
    ('NSE', 'National Stock Exchange of India'),
    ('BSE', 'BSE Limited')
ON CONFLICT (code) DO NOTHING;

CREATE TABLE data_providers (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code               VARCHAR(32) NOT NULL UNIQUE,
    name               VARCHAR(128) NOT NULL,
    enabled            BOOLEAN NOT NULL DEFAULT TRUE,
    rate_limit_per_min INT NOT NULL DEFAULT 60,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT now()
);

INSERT INTO data_providers (code, name, rate_limit_per_min) VALUES
    ('MOCK', 'Mock provider (development and tests)', 600)
ON CONFLICT (code) DO NOTHING;
