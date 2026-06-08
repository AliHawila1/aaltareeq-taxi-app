DELETE FROM users
WHERE role = 'Admin'
  AND lower(email) <> 'aaltareeq@gmail.com';

INSERT INTO users (
    id,
    full_name,
    email,
    phone_number,
    password_hash,
    role,
    is_active,
    created_at
)
VALUES (
    '90000000-0000-0000-0000-000000000001',
    'Aaltareeq Admin',
    'aaltareeq@gmail.com',
    '+96199990000',
    '$2a$11$XSlu6fcQPmR6gnXFyaAWYe71a6ZXW/pEbOsWv9B.ZVBnMyWcHmhmO',
    'Admin',
    TRUE,
    NOW()
)
ON CONFLICT (email) DO UPDATE
SET full_name = EXCLUDED.full_name,
    phone_number = EXCLUDED.phone_number,
    password_hash = EXCLUDED.password_hash,
    role = EXCLUDED.role,
    is_active = TRUE,
    updated_at = NOW();
