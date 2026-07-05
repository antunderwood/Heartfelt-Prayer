-- Migration number: 0004 	 verse of the day now caches surrounding chapter context too;
-- clear existing rows (pure cache, safe to lose) so they regenerate in the new shape
DELETE FROM verse_of_day_cache;
