CREATE TABLE IF NOT EXISTS admins (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL UNIQUE REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

INSERT INTO admins (id, user_id, created_at)
SELECT
    '91000000-0000-0000-0000-000000000001',
    id,
    COALESCE(created_at, NOW())
FROM users
WHERE role = 'Admin'
ON CONFLICT (user_id) DO NOTHING;
