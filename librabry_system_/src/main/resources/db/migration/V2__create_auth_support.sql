INSERT INTO roles (name, description)
VALUES
    ('SUPER_ADMIN', 'System-wide administration'),
    ('LIBRARY_ADMIN', 'Administration for an assigned library'),
    ('RECEPTIONIST', 'Reception and candidate operations'),
    ('ACCOUNTANT', 'Payment and financial operations'),
    ('CANDIDATE', 'Candidate self-service access')
ON CONFLICT (name) DO NOTHING;

DO $$
BEGIN
    IF EXISTS (
        SELECT lower(email)
        FROM users
        GROUP BY lower(email)
        HAVING count(*) > 1
    ) THEN
        RAISE EXCEPTION 'Cannot add unique email index: duplicate emails exist (case-insensitive). Resolve duplicates, then rerun the migration.';
    END IF;

    IF EXISTS (
        SELECT lower(username)
        FROM users
        WHERE username IS NOT NULL
        GROUP BY lower(username)
        HAVING count(*) > 1
    ) THEN
        RAISE EXCEPTION 'Cannot add unique username index: duplicate usernames exist (case-insensitive). Resolve duplicates, then rerun the migration.';
    END IF;
END
$$;

CREATE UNIQUE INDEX IF NOT EXISTS idx_users_email_lower_unique
    ON users (lower(email));

CREATE UNIQUE INDEX IF NOT EXISTS idx_users_username_lower_unique
    ON users (lower(username))
    WHERE username IS NOT NULL;

CREATE TABLE auth_sessions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    family_id UUID NOT NULL,
    user_id UUID NOT NULL,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    revoked_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_auth_sessions_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX idx_auth_sessions_user_id ON auth_sessions (user_id);
CREATE INDEX idx_auth_sessions_family_id ON auth_sessions (family_id);
CREATE INDEX idx_auth_sessions_expires_at ON auth_sessions (expires_at);
