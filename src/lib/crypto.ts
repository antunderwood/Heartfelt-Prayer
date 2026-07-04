/**
 * All client-side cryptography. Native WebCrypto only.
 *
 * Key hierarchy:
 *   password --PBKDF2-SHA256(600k, kdfSalt)--> masterKey
 *     masterKey --HKDF("enc")-->  encKey   (AES-GCM 256, wraps the account key)
 *     masterKey --HKDF("auth")--> authKey  (sent to server, which stores a salted hash)
 *   recovery phrase --HKDF(recoverySalt, "enc"/"auth")--> recoveryEncKey / recoveryAuthKey
 *   accountKey AK (random 256-bit) wraps per-prayer DEKs and encrypts tag/set names
 *   per-prayer DEK (random 256-bit) encrypts the prayer content blob
 *
 * Key material lives in module scope only, exposed through functions, so no
 * reactive state ever holds a key.
 */
import { WORDS } from './wordlist';

export const KDF_ITERATIONS = 600_000;
const AES = { name: 'AES-GCM', length: 256 } as const;
const IV_BYTES = 12;

// ---------- base64 ----------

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

// ---------- random material ----------

export function randomBytes(n: number): Uint8Array {
	return crypto.getRandomValues(new Uint8Array(n));
}

export function generateSalt(): string {
	return b64(randomBytes(16));
}

/** 12 words from the EFF large wordlist (~155 bits of entropy). */
export function generatePhrase(): string {
	const words: string[] = [];
	while (words.length < 12) {
		const [v] = crypto.getRandomValues(new Uint16Array(1));
		// rejection sample for uniformity: 62208 = 8 * 7776
		if (v < 62208) words.push(WORDS[v % WORDS.length]);
	}
	return words.join(' ');
}

// ---------- key derivation ----------

async function hkdfExpand(ikm: Uint8Array, salt: Uint8Array, info: string): Promise<Uint8Array> {
	const key = await crypto.subtle.importKey('raw', ikm as BufferSource, 'HKDF', false, [
		'deriveBits'
	]);
	const bits = await crypto.subtle.deriveBits(
		{ name: 'HKDF', hash: 'SHA-256', salt: salt as BufferSource, info: new TextEncoder().encode(info) },
		key,
		256
	);
	return new Uint8Array(bits);
}

async function importAes(raw: Uint8Array): Promise<CryptoKey> {
	return crypto.subtle.importKey('raw', raw as BufferSource, AES, false, ['encrypt', 'decrypt']);
}

export interface DerivedKeys {
	encKey: CryptoKey;
	authKeyB64: string;
}

async function splitMasterKey(ikm: Uint8Array): Promise<DerivedKeys> {
	const encRaw = await hkdfExpand(ikm, new Uint8Array(0), 'enc');
	const authRaw = await hkdfExpand(ikm, new Uint8Array(0), 'auth');
	return { encKey: await importAes(encRaw), authKeyB64: b64(authRaw) };
}

export async function deriveKeys(
	password: string,
	kdfSaltB64: string,
	iterations: number
): Promise<DerivedKeys> {
	const pw = await crypto.subtle.importKey(
		'raw',
		new TextEncoder().encode(password),
		'PBKDF2',
		false,
		['deriveBits']
	);
	const master = await crypto.subtle.deriveBits(
		{ name: 'PBKDF2', hash: 'SHA-256', salt: unb64(kdfSaltB64) as BufferSource, iterations },
		pw,
		256
	);
	return splitMasterKey(new Uint8Array(master));
}

export async function deriveRecoveryKeys(phrase: string, recoverySaltB64: string): Promise<DerivedKeys> {
	const normalised = phrase.trim().toLowerCase().split(/\s+/).join(' ');
	const ikm = new TextEncoder().encode(normalised);
	const salt = unb64(recoverySaltB64);
	const encRaw = await hkdfExpand(ikm, salt, 'enc');
	const authRaw = await hkdfExpand(ikm, salt, 'auth');
	return { encKey: await importAes(encRaw), authKeyB64: b64(authRaw) };
}

// ---------- AES-GCM blobs (iv || ciphertext, base64) ----------

export async function encryptBytes(key: CryptoKey, data: Uint8Array): Promise<string> {
	const iv = randomBytes(IV_BYTES);
	const ct = new Uint8Array(
		await crypto.subtle.encrypt({ name: 'AES-GCM', iv: iv as BufferSource }, key, data as BufferSource)
	);
	const blob = new Uint8Array(iv.length + ct.length);
	blob.set(iv);
	blob.set(ct, iv.length);
	return b64(blob);
}

/** Throws on tampered or wrongly-keyed input (GCM auth tag mismatch). */
export async function decryptBytes(key: CryptoKey, blobB64: string): Promise<Uint8Array> {
	const blob = unb64(blobB64);
	const iv = blob.slice(0, IV_BYTES);
	const ct = blob.slice(IV_BYTES);
	const pt = await crypto.subtle.decrypt(
		{ name: 'AES-GCM', iv: iv as BufferSource },
		key,
		ct as BufferSource
	);
	return new Uint8Array(pt);
}

// ---------- account key (module state) ----------

let akRaw: Uint8Array | null = null;
let akKey: CryptoKey | null = null;

export function generateAccountKeyRaw(): Uint8Array {
	return randomBytes(32);
}

export async function setAccountKey(raw: Uint8Array): Promise<void> {
	akRaw = raw;
	akKey = await importAes(raw);
}

/** Raw AK bytes, for the "keep me unlocked on this device" IndexedDB cache. */
export function getAccountKeyRaw(): Uint8Array {
	if (!akRaw) throw new Error('locked');
	return akRaw;
}

export function hasAccountKey(): boolean {
	return akKey !== null;
}

export function clearKeys(): void {
	akRaw = null;
	akKey = null;
}

function ak(): CryptoKey {
	if (!akKey) throw new Error('locked');
	return akKey;
}

export async function wrapAccountKey(wrappingKey: CryptoKey): Promise<string> {
	if (!akRaw) throw new Error('locked');
	return encryptBytes(wrappingKey, akRaw);
}

export async function unwrapAccountKey(wrappingKey: CryptoKey, wrappedB64: string): Promise<void> {
	await setAccountKey(await decryptBytes(wrappingKey, wrappedB64));
}

// ---------- content encryption ----------

const enc = new TextEncoder();
const dec = new TextDecoder();

/** Encrypt a prayer content object under a fresh DEK wrapped by AK. */
export async function encryptContent(obj: unknown): Promise<{ wrappedDek: string; ciphertext: string }> {
	const dekRaw = randomBytes(32);
	const dek = await importAes(dekRaw);
	return {
		wrappedDek: await encryptBytes(ak(), dekRaw),
		ciphertext: await encryptBytes(dek, enc.encode(JSON.stringify(obj)))
	};
}

export async function decryptContent<T>(wrappedDek: string, ciphertext: string): Promise<T> {
	const dek = await importAes(await decryptBytes(ak(), wrappedDek));
	return JSON.parse(dec.decode(await decryptBytes(dek, ciphertext))) as T;
}

/** Re-encrypt updated content under the prayer's existing DEK. */
export async function reEncryptContent(wrappedDek: string, obj: unknown): Promise<string> {
	const dek = await importAes(await decryptBytes(ak(), wrappedDek));
	return encryptBytes(dek, enc.encode(JSON.stringify(obj)));
}

/** Tag and set names: encrypted directly with AK (never shared, no DEK needed). */
export async function encryptName(name: string): Promise<string> {
	return encryptBytes(ak(), enc.encode(name));
}

export async function decryptName(blobB64: string): Promise<string> {
	return dec.decode(await decryptBytes(ak(), blobB64));
}
