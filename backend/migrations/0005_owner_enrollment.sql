-- Single-use owner enrollment: the secret is consumed on first use
-- (a row here permanently closes enrollment), and the confirmation token
-- is hashed, single-use, and expires in 15 minutes.
CREATE TABLE IF NOT EXISTS owner_enrollments (
  id TEXT PRIMARY KEY,
  user_id TEXT NOT NULL REFERENCES users(id),
  token_hash TEXT NOT NULL UNIQUE,
  created_at TEXT NOT NULL,
  expires_at TEXT NOT NULL,
  used_at TEXT
);
CREATE INDEX IF NOT EXISTS idx_owner_enrollments_user ON owner_enrollments(user_id);
