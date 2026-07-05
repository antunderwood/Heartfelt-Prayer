/** Reading-section display helpers. The preference values themselves are synced
 *  across devices via the `readingPrefs` store in stores.ts, not stored here. */

export const READING_SECTIONS: { type: string; label: string }[] = [
	{ type: 'first', label: 'First Reading' },
	{ type: 'old_testament', label: 'Old Testament' },
	{ type: 'psalm', label: 'Psalm' },
	{ type: 'morning_psalm', label: 'Morning Psalm' },
	{ type: 'evening_psalm', label: 'Evening Psalm' },
	{ type: 'second', label: 'Second Reading' },
	{ type: 'new_testament', label: 'New Testament' },
	{ type: 'gospel', label: 'Gospel' }
];

/** Canonical display order for reading sections (the API returns them unordered). */
export const SECTION_ORDER = new Map(READING_SECTIONS.map((s, i) => [s.type, i]));

export function sectionLabel(type: string): string {
	return (
		READING_SECTIONS.find((s) => s.type === type)?.label ??
		type.replace(/_/g, ' ').replace(/\b\w/g, (c) => c.toUpperCase())
	);
}

/** type -> enabled; unknown types default to enabled. */
export function isSectionEnabled(prefs: Record<string, boolean>, type: string): boolean {
	return prefs[type] !== false;
}

export type DailyReadingMode = 'verse' | 'full' | 'both';

/** Both parts default on; if a user somehow ends up with neither, fall back to the
 *  fuller reading rather than showing nothing. */
export function dailyReadingMode(prefs: Record<string, boolean>): DailyReadingMode {
	const verse = isSectionEnabled(prefs, 'showVerseOfDay');
	const full = isSectionEnabled(prefs, 'showLectionary');
	if (verse && full) return 'both';
	if (verse && !full) return 'verse';
	return 'full';
}
