/** Device-local UI preferences (not synced, not sensitive). */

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

const KEY = 'readingSections';

/** type -> enabled; unknown types default to enabled. */
export function getEnabledSections(): Record<string, boolean> {
	try {
		return JSON.parse(localStorage.getItem(KEY) ?? '{}');
	} catch {
		return {};
	}
}

export function isSectionEnabled(prefs: Record<string, boolean>, type: string): boolean {
	return prefs[type] !== false;
}

export function setSectionEnabled(type: string, enabled: boolean): Record<string, boolean> {
	const prefs = getEnabledSections();
	prefs[type] = enabled;
	localStorage.setItem(KEY, JSON.stringify(prefs));
	return prefs;
}
