CREATE TABLE products (
    id BIGSERIAL PRIMARY KEY,
    type VARCHAR(20) NOT NULL,
    name VARCHAR(100) NOT NULL,
    description VARCHAR(2000) NOT NULL,
    price NUMERIC(12, 2) NOT NULL,
    stock INTEGER NOT NULL,
    category VARCHAR(80) NOT NULL,
    image_url VARCHAR(500),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    weight_kg NUMERIC(10, 2),
    download_url VARCHAR(500),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_products_type CHECK (type IN ('PHYSICAL', 'DIGITAL')),
    CONSTRAINT ck_products_price CHECK (price > 0),
    CONSTRAINT ck_products_stock CHECK (stock >= 0),
    CONSTRAINT ck_products_subtype CHECK (
        (type = 'PHYSICAL' AND weight_kg IS NOT NULL AND weight_kg > 0 AND download_url IS NULL)
        OR (type = 'DIGITAL' AND download_url IS NOT NULL AND weight_kg IS NULL)
    )
);

CREATE INDEX idx_products_active ON products (active);
CREATE INDEX idx_products_category ON products (category);
CREATE INDEX idx_products_price ON products (price);
CREATE INDEX idx_products_name_trgm ON products USING gin (lower(name) gin_trgm_ops);
