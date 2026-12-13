-- Supports the scheduled purge of expired refresh tokens.
CREATE INDEX idx_refresh_tokens_expires ON refresh_tokens (expires_at);
