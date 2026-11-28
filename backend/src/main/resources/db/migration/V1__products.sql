CREATE TABLE products (
    id UUID PRIMARY KEY,
    name VARCHAR(200) NOT NULL CHECK (length(btrim(name)) > 0),
    sku VARCHAR(100) NOT NULL UNIQUE CHECK (length(btrim(sku)) > 0),
    description TEXT,
    category VARCHAR(200),
    price NUMERIC(19, 2) NOT NULL CHECK (price >= 0),
    stock INTEGER NOT NULL CHECK (stock >= 0),
    weight_kg NUMERIC(19, 4) CHECK (weight_kg >= 0),
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version BIGINT NOT NULL DEFAULT 0
);
