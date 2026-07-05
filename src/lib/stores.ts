import { get, writable } from 'svelte/store';
import { api, ApiError } from './api';
import {
	KDF_ITERATIONS,
	MIN_PASSWORD_LENGTH,
	b64,
	clearKeys,
	decryptContent,
	decryptName,
	deriveKeys,
	deriveRecoveryKeys,
	encryptContent,
	encryptName,
	generateAccountKeyRaw,
	generatePhrase,
	generateSalt,
	getAccountKeyRaw,
	reEncryptContent,
	setAccountKey,
	unb64,
	unwrapAccountKey,
	wrapAccountKey
} from './crypto';
import { idbClear, idbGet, idbPut } from './idb';

export { MIN_PASSWORD_LENGTH };

// ---------- types ----------

export interface PrayerContent {
	title: string;
	body: string;
	answeredNote?: string | null;
}

export interface Prayer {
	id: string;
	content: PrayerContent;
	wrappedDek: string;
	position: number;
	answeredAt: number | null;
	archived: boolean;
	createdAt: number;
	updatedAt: number;
	tagIds: string[];
}

export interface Tag {
	id: string;
	name: string;
	color: string;
}

export interface PrayerSet {
	id: string;
	name: string;
	position: number;
	prayerIds: string[];
}

export type AuthState = 'unknown' | 'anon' | 'locked' | 'unlocked';

interface AuthMeta {
	email: string;
	kdfSalt: string;
	kdfIterations: number;
	wrappedAkPw: string;
	keepUnlocked: boolean;
	akRaw?: string;
}

interface RawData {
	prayers: {
		id: string;
		wrapped_dek: string;
		ciphertext: string;
		position: number;
		answered_at: number | null;
		archived: number;
		created_at: number;
		updated_at: number;
	}[];
	tags: { id: string; name_ct: string; color: string }[];
	sets: { id: string; name_ct: string; position: number }[];
	prayerTags: { prayer_id: string; tag_id: string }[];
	setPrayers: { set_id: string; prayer_id: string; position: number }[];
	readingPrefs: Record<string, boolean>;
}

// ---------- stores ----------

export const authState = writable<AuthState>('unknown');
export const prayers = writable<Prayer[]>([]);
export const tags = writable<Tag[]>([]);
export const sets = writable<PrayerSet[]>([]);
/** Non-sensitive UI prefs (which reading sections to show), synced across devices in
 *  plaintext, unlike everything else here. */
export const readingPrefs = writable<Record<string, boolean>>({});
/** false after a failed network fetch; UI switches to read-only messaging */
export const offline = writable(false);

// ---------- data ----------

async function decryptAll(raw: RawData): Promise<void> {
	const tagsByPrayer = new Map<string, string[]>();
	for (const pt of raw.prayerTags) {
		(tagsByPrayer.get(pt.prayer_id) ?? tagsByPrayer.set(pt.prayer_id, []).get(pt.prayer_id))!.push(pt.tag_id);
	}

	const decPrayers: Prayer[] = [];
	for (const p of raw.prayers) {
		try {
			decPrayers.push({
				id: p.id,
				content: await decryptContent<PrayerContent>(p.wrapped_dek, p.ciphertext),
				wrappedDek: p.wrapped_dek,
				position: p.position,
				answeredAt: p.answered_at,
				archived: p.archived === 1,
				createdAt: p.created_at,
				updatedAt: p.updated_at,
				tagIds: tagsByPrayer.get(p.id) ?? []
			});
		} catch {
			// undecryptable row (corrupt or foreign): skip rather than break the app
		}
	}
	decPrayers.sort((a, b) => a.position - b.position);

	const decTags: Tag[] = [];
	for (const t of raw.tags) {
		try {
			decTags.push({ id: t.id, name: await decryptName(t.name_ct), color: t.color });
		} catch {
			// skip undecryptable
		}
	}
	decTags.sort((a, b) => a.name.localeCompare(b.name));

	const decSets: PrayerSet[] = [];
	for (const s of raw.sets) {
		try {
			decSets.push({
				id: s.id,
				name: await decryptName(s.name_ct),
				position: s.position,
				prayerIds: raw.setPrayers
					.filter((sp) => sp.set_id === s.id)
					.sort((a, b) => a.position - b.position)
					.map((sp) => sp.prayer_id)
			});
		} catch {
			// skip undecryptable
		}
	}
	decSets.sort((a, b) => a.position - b.position);

	prayers.set(decPrayers);
	tags.set(decTags);
	sets.set(decSets);
	readingPrefs.set(raw.readingPrefs ?? {});
}

export async function loadData(): Promise<void> {
	try {
		const raw = await api<RawData>('GET', '/api/data');
		offline.set(false);
		await decryptAll(raw);
		await idbPut('data', raw);
	} catch (e) {
		if (e instanceof ApiError && e.status === 401) {
			authState.set('anon');
			return;
		}
		// network failure: fall back to the cached encrypted payload
		const cached = await idbGet<RawData>('data');
		offline.set(true);
		if (cached) await decryptAll(cached);
	}
}

// ---------- auth ----------

async function saveAuthMeta(meta: AuthMeta): Promise<void> {
	await idbPut('authMeta', meta);
}

export async function initAuth(): Promise<void> {
	const meta = await idbGet<AuthMeta>('authMeta');
	if (!meta) {
		authState.set('anon');
		return;
	}
	if (meta.akRaw) {
		await setAccountKey(unb64(meta.akRaw));
		authState.set('unlocked');
		await loadData();
	} else {
		authState.set('locked');
	}
}

export async function signup(email: string, password: string, keepUnlocked: boolean): Promise<string> {
	const kdfSalt = generateSalt();
	const recoverySalt = generateSalt();
	const phrase = generatePhrase();
	const [pw, rec] = await Promise.all([
		deriveKeys(password, kdfSalt, KDF_ITERATIONS),
		deriveRecoveryKeys(phrase, recoverySalt)
	]);
	await setAccountKey(generateAccountKeyRaw());
	const wrappedAkPw = await wrapAccountKey(pw.encKey);
	const wrappedAkRec = await wrapAccountKey(rec.encKey);
	await api('POST', '/api/auth/signup', {
		email,
		kdfIterations: KDF_ITERATIONS,
		kdfSalt,
		authKey: pw.authKeyB64,
		recoverySalt,
		recoveryAuthKey: rec.authKeyB64,
		wrappedAkPw,
		wrappedAkRec
	});
	await saveAuthMeta({
		email,
		kdfSalt,
		kdfIterations: KDF_ITERATIONS,
		wrappedAkPw,
		keepUnlocked,
		...(keepUnlocked ? { akRaw: b64(getAccountKeyRaw()) } : {})
	});
	authState.set('unlocked');
	await loadData();
	return phrase;
}

export async function login(email: string, password: string, keepUnlocked: boolean): Promise<void> {
	const params = await api<{ kdfSalt: string; kdfIterations: number }>(
		'GET',
		`/api/auth/params?email=${encodeURIComponent(email)}`
	);
	const pw = await deriveKeys(password, params.kdfSalt, params.kdfIterations);
	const { wrappedAkPw } = await api<{ wrappedAkPw: string }>('POST', '/api/auth/login', {
		email,
		authKey: pw.authKeyB64
	});
	await unwrapAccountKey(pw.encKey, wrappedAkPw);
	await saveAuthMeta({
		email,
		kdfSalt: params.kdfSalt,
		kdfIterations: params.kdfIterations,
		wrappedAkPw,
		keepUnlocked,
		...(keepUnlocked ? { akRaw: b64(getAccountKeyRaw()) } : {})
	});
	authState.set('unlocked');
	await loadData();
}

/** Unlock with password only, against IndexedDB copies; works fully offline. */
export async function unlock(password: string): Promise<void> {
	const meta = await idbGet<AuthMeta>('authMeta');
	if (!meta) {
		authState.set('anon');
		return;
	}
	const pw = await deriveKeys(password, meta.kdfSalt, meta.kdfIterations);
	await unwrapAccountKey(pw.encKey, meta.wrappedAkPw); // throws on wrong password
	if (meta.keepUnlocked) await saveAuthMeta({ ...meta, akRaw: b64(getAccountKeyRaw()) });
	authState.set('unlocked');
	await loadData();
}

export async function setKeepUnlocked(keep: boolean): Promise<void> {
	const meta = await idbGet<AuthMeta>('authMeta');
	if (!meta) return;
	const next: AuthMeta = { ...meta, keepUnlocked: keep };
	if (keep) next.akRaw = b64(getAccountKeyRaw());
	else delete next.akRaw;
	await saveAuthMeta(next);
}

export async function getKeepUnlocked(): Promise<boolean> {
	return (await idbGet<AuthMeta>('authMeta'))?.keepUnlocked ?? false;
}

export function lock(): void {
	clearKeys();
	authState.set('locked');
	prayers.set([]);
	tags.set([]);
	sets.set([]);
}

export async function logout(): Promise<void> {
	try {
		await api('POST', '/api/auth/logout');
	} catch {
		// clearing local state matters more than the server call
	}
	clearKeys();
	await idbClear();
	prayers.set([]);
	tags.set([]);
	sets.set([]);
	readingPrefs.set({});
	authState.set('anon');
}

// ---------- prayer mutations (optimistic, resync on failure) ----------

async function mutate(action: () => Promise<unknown>): Promise<void> {
	try {
		await action();
	} catch (e) {
		await loadData(); // resync after a failed optimistic update
		throw e;
	}
}

export async function addPrayer(content: PrayerContent, tagIds: string[] = []): Promise<void> {
	const { wrappedDek, ciphertext } = await encryptContent(content);
	const id = crypto.randomUUID();
	const position = get(prayers).reduce((m, p) => Math.max(m, p.position), -1) + 1;
	const now = Date.now();
	prayers.update((ps) => [
		...ps,
		{ id, content, wrappedDek, position, answeredAt: null, archived: false, createdAt: now, updatedAt: now, tagIds }
	]);
	await mutate(() => api('POST', '/api/prayers', { id, wrappedDek, ciphertext, position, tagIds }));
}

export async function updatePrayer(
	id: string,
	changes: { content?: PrayerContent; tagIds?: string[]; answeredAt?: number | null; archived?: boolean }
): Promise<void> {
	const prayer = get(prayers).find((p) => p.id === id);
	if (!prayer) return;
	const body: Record<string, unknown> = {};
	if (changes.content !== undefined) {
		body.ciphertext = await reEncryptContent(prayer.wrappedDek, changes.content);
	}
	if (changes.tagIds !== undefined) body.tagIds = changes.tagIds;
	if (changes.answeredAt !== undefined) body.answeredAt = changes.answeredAt;
	if (changes.archived !== undefined) body.archived = changes.archived;
	prayers.update((ps) =>
		ps.map((p) => (p.id === id ? { ...p, ...changes, updatedAt: Date.now() } : p))
	);
	await mutate(() => api('PUT', `/api/prayers/${id}`, body));
}

export async function deletePrayer(id: string): Promise<void> {
	prayers.update((ps) => ps.filter((p) => p.id !== id));
	sets.update((ss) => ss.map((s) => ({ ...s, prayerIds: s.prayerIds.filter((pid) => pid !== id) })));
	await mutate(() => api('DELETE', `/api/prayers/${id}`));
}

export async function reorderPrayers(orderedIds: string[]): Promise<void> {
	const pos = new Map(orderedIds.map((id, i) => [id, i]));
	prayers.update((ps) =>
		[...ps]
			.map((p) => ({ ...p, position: pos.get(p.id) ?? p.position }))
			.sort((a, b) => a.position - b.position)
	);
	await mutate(() => api('PUT', '/api/prayers/order', { orderedIds }));
}

// ---------- tag mutations ----------

export async function addTag(name: string, color: string): Promise<string> {
	const id = crypto.randomUUID();
	const nameCt = await encryptName(name);
	tags.update((ts) => [...ts, { id, name, color }].sort((a, b) => a.name.localeCompare(b.name)));
	await mutate(() => api('POST', '/api/tags', { id, nameCt, color }));
	return id;
}

export async function updateTag(id: string, name: string, color: string): Promise<void> {
	const nameCt = await encryptName(name);
	tags.update((ts) =>
		ts.map((t) => (t.id === id ? { ...t, name, color } : t)).sort((a, b) => a.name.localeCompare(b.name))
	);
	await mutate(() => api('PUT', `/api/tags/${id}`, { nameCt, color }));
}

export async function deleteTag(id: string): Promise<void> {
	tags.update((ts) => ts.filter((t) => t.id !== id));
	prayers.update((ps) => ps.map((p) => ({ ...p, tagIds: p.tagIds.filter((tid) => tid !== id) })));
	await mutate(() => api('DELETE', `/api/tags/${id}`));
}

// ---------- set mutations ----------

export async function addSet(name: string): Promise<string> {
	const id = crypto.randomUUID();
	const nameCt = await encryptName(name);
	const position = get(sets).reduce((m, s) => Math.max(m, s.position), -1) + 1;
	sets.update((ss) => [...ss, { id, name, position, prayerIds: [] }]);
	await mutate(() => api('POST', '/api/sets', { id, nameCt, position }));
	return id;
}

export async function updateSet(
	id: string,
	changes: { name?: string; prayerIds?: string[] }
): Promise<void> {
	const body: Record<string, unknown> = {};
	if (changes.name !== undefined) body.nameCt = await encryptName(changes.name);
	if (changes.prayerIds !== undefined) body.prayerIds = changes.prayerIds;
	sets.update((ss) => ss.map((s) => (s.id === id ? { ...s, ...changes } : s)));
	await mutate(() => api('PUT', `/api/sets/${id}`, body));
}

export async function deleteSet(id: string): Promise<void> {
	sets.update((ss) => ss.filter((s) => s.id !== id));
	await mutate(() => api('DELETE', `/api/sets/${id}`));
}

// ---------- reading preferences ----------

export async function setReadingSectionEnabled(type: string, enabled: boolean): Promise<void> {
	const next = { ...get(readingPrefs), [type]: enabled };
	readingPrefs.set(next);
	await mutate(() => api('PUT', '/api/prefs', { readingSections: next }));
}

/** Verse of the day / the fuller lectionary reading / both, on the Today page. */
export async function setDailyReadingMode(mode: 'verse' | 'full' | 'both'): Promise<void> {
	const next = {
		...get(readingPrefs),
		showVerseOfDay: mode === 'verse' || mode === 'both',
		showLectionary: mode === 'full' || mode === 'both'
	};
	readingPrefs.set(next);
	await mutate(() => api('PUT', '/api/prefs', { readingSections: next }));
}

/** Muted liturgical palette for tag colours. */
export const TAG_COLORS = [
	'#a64b3c', // clay
	'#b8862d', // gold
	'#6b7a3a', // olive
	'#3e6b4f', // pine
	'#33707a', // teal
	'#4a6285', // slate
	'#5f4b8b', // violet
	'#7a3e66', // plum
	'#a34a5f', // rose
	'#6e675c' // stone
];

// ---------- password change & recovery ----------

export async function changePassword(oldPassword: string, newPassword: string): Promise<void> {
	const meta = await idbGet<AuthMeta>('authMeta');
	if (!meta) throw new Error('not signed in');
	const old = await deriveKeys(oldPassword, meta.kdfSalt, meta.kdfIterations);
	const kdfSalt = generateSalt();
	const next = await deriveKeys(newPassword, kdfSalt, KDF_ITERATIONS);
	const wrappedAkPw = await wrapAccountKey(next.encKey);
	await api('POST', '/api/auth/password', {
		oldAuthKey: old.authKeyB64,
		kdfSalt,
		kdfIterations: KDF_ITERATIONS,
		newAuthKey: next.authKeyB64,
		wrappedAkPw
	});
	await saveAuthMeta({ ...meta, kdfSalt, kdfIterations: KDF_ITERATIONS, wrappedAkPw });
}

export async function recoverWithPhrase(
	email: string,
	phrase: string,
	newPassword: string,
	keepUnlocked: boolean
): Promise<void> {
	const params = await api<{ recoverySalt: string }>(
		'GET',
		`/api/auth/params?email=${encodeURIComponent(email)}`
	);
	const rec = await deriveRecoveryKeys(phrase, params.recoverySalt);
	const { wrappedAkRec } = await api<{ wrappedAkRec: string }>('POST', '/api/auth/reset', {
		email,
		recoveryAuthKey: rec.authKeyB64
	});
	await unwrapAccountKey(rec.encKey, wrappedAkRec); // throws if the phrase cannot unwrap
	const kdfSalt = generateSalt();
	const pw = await deriveKeys(newPassword, kdfSalt, KDF_ITERATIONS);
	const wrappedAkPw = await wrapAccountKey(pw.encKey);
	await api('POST', '/api/auth/reset', {
		kdfSalt,
		kdfIterations: KDF_ITERATIONS,
		authKey: pw.authKeyB64,
		wrappedAkPw
	});
	await saveAuthMeta({
		email,
		kdfSalt,
		kdfIterations: KDF_ITERATIONS,
		wrappedAkPw,
		keepUnlocked,
		...(keepUnlocked ? { akRaw: b64(getAccountKeyRaw()) } : {})
	});
	authState.set('unlocked');
	await loadData();
}

export async function getEmail(): Promise<string | null> {
	return (await idbGet<AuthMeta>('authMeta'))?.email ?? null;
}
