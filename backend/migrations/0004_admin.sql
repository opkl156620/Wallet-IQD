-- Admin (owner) authentication: separate admin sessions + TOTP MFA.
ALTER TABLE sessions ADD COLUMN kind TEXT NOT NULL DEFAULT 'customer' CHECK (kind IN ('customer', 'admin'));

CREATE TABLE owner_mfa (
  user_id TEXT PRIMARY KEY REFERENCES users(id),
  secret TEXT NOT NULL,            -- base32 TOTP secret (server-side only)
  enrolled INTEGER NOT NULL DEFAULT 0,
  created_at TEXT NOT NULL,
  enrolled_at TEXT
);
