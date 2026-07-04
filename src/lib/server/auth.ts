import { error } from '@sveltejs/kit';

const SESSION_DAYS = 30;

export function db(platform: App.Platform | undefined): D1Database {
	if (!platform?.env?.DB) throw error(500, 'database unavailable');
	return platform.env.DB;
}

// ---------- encoding ----------

export function b64(bytes: Uint8Array): string {
	let s = '';
	for (const b of bytes) s += String.fromCharCode(b);
	return btoa(s);
}

export function unb64(s: string): Uint8Array {
	const bin = atob(s);
	const out = new Uint8Array(bin.length);
	for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
	return out;
}

// ---------- validation ----------

export function isB64(v: unknown, maxBytes = 1024): v is string {
	if (typeof v !== 'string' || v.length === 0 || v.length > maxBytes * 2) return false;
	if (!/^[A-Za-z0-9+/]+={0,2}$/.test(v)) return false;
	try {
		unb64(v);
		return true;
	} catch {
		return false;
	}
}

export function isEmail(v: unknown): v is string {
	return typeof v === 'string' && v.length <= 254 && /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(v);
}

export function isUuid(v: unknown): v is string {
	return typeof v === 'string' && /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/.test(v);
}

// ---------- hashing ----------

async function sha256(bytes: Uint8Array): Promise<Uint8Array> {
	return new Uint8Array(await crypto.subtle.digest('SHA-256', bytes as BufferSource));
}

/** SHA-256(authKey || salt), both base64 in/out. A single hash suffices: the auth key
 *  is a full-entropy 256-bit value, so a DB dump cannot be brute-forced without running
 *  the client's 600k-iteration PBKDF2 per guess. */
export async function hashAuthKey(authKeyB64: string, authSaltB64: string): Promise<string> {
	const key = unb64(authKeyB64);
	const salt = unb64(authSaltB64);
	const joined = new Uint8Array(key.length + salt.length);
	joined.set(key);
	joined.set(salt, key.length);
	return b64(await sha256(joined));
}

/** Constant-time comparison (no timingSafeEqual in Workers). */
export function timingSafeEqualB64(a: string, b: string): boolean {
	const ab = unb64(a);
	const bb = unb64(b);
	if (ab.length !== bb.length) return false;
	let diff = 0;
	for (let i = 0; i < ab.length; i++) diff |= ab[i] ^ bb[i];
	return diff === 0;
}

/** Deterministic fake KDF params for unknown emails (anti account enumeration). */
export async function fakeSalt(secret: string, email: string, label: string): Promise<string> {
	const key = await crypto.subtle.importKey(
		'raw',
		new TextEncoder().encode(secret),
		{ name: 'HMAC', hash: 'SHA-256' },
		false,
		['sign']
	);
	const mac = await crypto.subtle.sign('HMAC', key, new TextEncoder().encode(`${label}|${email}`));
	return b64(new Uint8Array(mac).slice(0, 16));
}

// ---------- sessions ----------

export async function createSession(
	d1: D1Database,
	userId: string,
	opts: { resetOnly?: boolean; ttlMs?: number } = {}
): Promise<{ token: string; expiresAt: number }> {
	const token = b64(crypto.getRandomValues(new Uint8Array(32)));
	const tokenHash = b64(await sha256(new TextEncoder().encode(token)));
	const expiresAt = Date.now() + (opts.ttlMs ?? SESSION_DAYS * 86_400_000);
	await d1
		.prepare('INSERT INTO sessions (token_hash, user_id, expires_at, reset_only) VALUES (?, ?, ?, ?)')
		.bind(tokenHash, userId, expiresAt, opts.resetOnly ? 1 : 0)
		.run();
	return { token, expiresAt };
}

export async function getSession(
	d1: D1Database,
	token: string
): Promise<{ userId: string; resetOnly: boolean } | null> {
	const tokenHash = b64(await sha256(new TextEncoder().encode(token)));
	const row = await d1
		.prepare('SELECT user_id, expires_at, reset_only FROM sessions WHERE token_hash = ?')
		.bind(tokenHash)
		.first<{ user_id: string; expires_at: number; reset_only: number }>();
	if (!row) return null;
	if (row.expires_at < Date.now()) {
		await d1.prepare('DELETE FROM sessions WHERE token_hash = ?').bind(tokenHash).run();
		return null;
	}
	return { userId: row.user_id, resetOnly: row.reset_only === 1 };
}

export async function deleteSession(d1: D1Database, token: string): Promise<void> {
	const tokenHash = b64(await sha256(new TextEncoder().encode(token)));
	await d1.prepare('DELETE FROM sessions WHERE token_hash = ?').bind(tokenHash).run();
}

export async function deleteAllSessions(d1: D1Database, userId: string): Promise<void> {
	await d1.prepare('DELETE FROM sessions WHERE user_id = ?').bind(userId).run();
}

export const SESSION_COOKIE = 'session';

export function sessionCookieOpts(expiresAt: number) {
	return { path: '/', httpOnly: true, sameSite: 'lax' as const, secure: true, expires: new Date(expiresAt) };
}
