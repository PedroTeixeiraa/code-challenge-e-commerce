CREATE TABLE import_jobs (
    id UUID PRIMARY KEY,
    status VARCHAR(20) NOT NULL,
    file_content BYTEA,
    errors TEXT NOT NULL DEFAULT '[]',
    imported_count INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
