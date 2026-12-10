import { nativePlugin } from './nativeplugin';

/* Android shell only (ADR 0001, 0002). Opening the app online hands the encrypted payload to the
 * native side so the Auto service can read it with the app closed and no signal. Only ciphertext
 * and ids go across; names and prayer text stay encrypted until the moment they are spoken. */

export interface CacheSource {
	prayers: {
		id: string;
		wrapped_dek: string;
		ciphertext: string;
		position: number;
		answered_at: number | null;
		archived: number;
	}[];
	tags: { id: string; name_ct: string }[];
	sets: { id: string; name_ct: string; position: number }[];
	prayerTags: { prayer_id: string; tag_id: string }[];
	setPrayers: { set_id: string; prayer_id: string; position: number }[];
	readingPrefs: Record<string, boolean>;
}

/** The public reading for a date, as /api/reading returns it. Not secret, so stored as is. */
export interface CacheReading {
	readings: { type: string; citation: string; verses: { v: string; t: string }[] }[] | null;
	verseOfDay: { type: string; citation: string; verses: { v: string; t: string }[] } | null;
}

/** Whitelist the fields the native side needs. Anything not named here never leaves the web layer. */
export function toNativeCache(raw: CacheSource, reading: CacheReading | null, date: string, now = Date.now()) {
	const section = (s: { type: string; citation: string; verses: { v: string; t: string }[] }) => ({
		type: s.type,
		citation: s.citation,
		verses: s.verses.map((v) => ({ v: v.v, t: v.t }))
	});
	return {
		version: 1,
		syncedAt: now,
		prayers: raw.prayers.map((p) => ({
			id: p.id,
			wrapped_dek: p.wrapped_dek,
			ciphertext: p.ciphertext,
			position: p.position,
			answered_at: p.answered_at,
			archived: p.archived
		})),
		tags: raw.tags.map((t) => ({ id: t.id, name_ct: t.name_ct })),
		sets: raw.sets.map((s) => ({ id: s.id, name_ct: s.name_ct, position: s.position })),
		prayerTags: raw.prayerTags.map((p) => ({ prayer_id: p.prayer_id, tag_id: p.tag_id })),
		setPrayers: raw.setPrayers.map((p) => ({ set_id: p.set_id, prayer_id: p.prayer_id, position: p.position })),
		readingPrefs: { ...raw.readingPrefs },
		reading: reading
			? {
					date,
					readings: reading.readings?.map(section) ?? null,
					verseOfDay: reading.verseOfDay ? section(reading.verseOfDay) : null
				}
			: null
	};
}

type Bridge = { save(o: { json: string }): Promise<void>; clear(): Promise<void> };
const bridge = () => nativePlugin<Bridge>('HeartfeltCache');

/** Same date the Today page asks /api/reading for. */
const today = () => new Date().toISOString().slice(0, 10);

async function fetchReading(date: string): Promise<CacheReading | null> {
	try {
		const res = await fetch(`/api/reading?date=${date}`);
		return res.ok ? ((await res.json()) as CacheReading) : null;
	} catch {
		return null; // the reading is a grace note, never an error state
	}
}

/** Refresh the native ciphertext cache. Best effort: the phone UI never depends on it. */
export async function syncNativeCache(raw: CacheSource): Promise<void> {
	const b = bridge();
	if (!b) return;
	try {
		const date = today();
		const payload = toNativeCache(raw, await fetchReading(date), date);
		await b.save({ json: JSON.stringify(payload) });
	} catch {
		// the cache keeps its previous contents
	}
}

export async function clearNativeCache(): Promise<void> {
	try {
		await bridge()?.clear();
	} catch {
		// nothing stored, or no bridge
	}
}
