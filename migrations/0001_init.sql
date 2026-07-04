-- Migration number: 0001 	 heartfelt-prayer initial schema
CREATE TABLE users (
  id TEXT PRIMARY KEY,
  email TEXT NOT NULL UNIQUE,
  kdf_iterations INTEGER NOT NULL,
  kdf_salt TEXT NOT NULL,
  auth_salt TEXT NOT NULL,
  auth_hash TEXT NOT NULL,
  recovery_salt TEXT NOT NULL,
  recovery_auth_hash TEXT NOT NULL,
  wrapped_ak_pw TEXT NOT NULL,
  wrapped_ak_rec TEXT NOT NULL,
  created_at INTEGER NOT NULL
);

CREATE TABLE sessions (
  token_hash TEXT PRIMARY KEY,
  user_id TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  expires_at INTEGER NOT NULL,
  reset_only INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE prayers (
  id TEXT PRIMARY KEY,
  user_id TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  wrapped_dek TEXT NOT NULL,
  ciphertext TEXT NOT NULL,
  position INTEGER NOT NULL,
  answered_at INTEGER,
  archived INTEGER NOT NULL DEFAULT 0,
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL
);
CREATE INDEX idx_prayers_user ON prayers(user_id);

CREATE TABLE tags (
  id TEXT PRIMARY KEY,
  user_id TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  name_ct TEXT NOT NULL,
  color TEXT NOT NULL,
  created_at INTEGER NOT NULL
);
CREATE INDEX idx_tags_user ON tags(user_id);

CREATE TABLE prayer_tags (
  prayer_id TEXT NOT NULL REFERENCES prayers(id) ON DELETE CASCADE,
  tag_id TEXT NOT NULL REFERENCES tags(id) ON DELETE CASCADE,
  PRIMARY KEY (prayer_id, tag_id)
);

CREATE TABLE prayer_sets (
  id TEXT PRIMARY KEY,
  user_id TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  name_ct TEXT NOT NULL,
  position INTEGER NOT NULL,
  created_at INTEGER NOT NULL
);
CREATE INDEX idx_sets_user ON prayer_sets(user_id);

CREATE TABLE set_prayers (
  set_id TEXT NOT NULL REFERENCES prayer_sets(id) ON DELETE CASCADE,
  prayer_id TEXT NOT NULL REFERENCES prayers(id) ON DELETE CASCADE,
  position INTEGER NOT NULL,
  PRIMARY KEY (set_id, prayer_id)
);

CREATE TABLE daily_readings (
  date TEXT PRIMARY KEY,
  json TEXT NOT NULL,
  created_at INTEGER NOT NULL
);
