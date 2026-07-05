-- Migration number: 0003 	 verse of the day, cached per day-of-year (not date, since the
-- curated rotation repeats every year — 366 rows total, ever, regardless of how many years
-- the app runs)
CREATE TABLE verse_of_day_cache (
  day_of_year INTEGER PRIMARY KEY,
  json TEXT NOT NULL,
  created_at INTEGER NOT NULL
);
