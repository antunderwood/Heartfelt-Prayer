-- Migration number: 0002 	 sync reading-section preferences across devices
ALTER TABLE users ADD COLUMN reading_prefs TEXT NOT NULL DEFAULT '{}';
