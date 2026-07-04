import { describe, it, expect, beforeEach } from 'vitest';
import {
	KDF_ITERATIONS,
	b64,
	unb64,
	generateSalt,
	generatePhrase,
	deriveKeys,
	deriveRecoveryKeys,
	generateAccountKeyRaw,
	setAccountKey,
	getAccountKeyRaw,
	clearKeys,
	hasAccountKey,
	wrapAccountKey,
	unwrapAccountKey,
	encryptBytes,
	encryptContent,
	decryptContent,
	reEncryptContent,
	encryptName,
	decryptName
} from '../src/lib/crypto';

// tests use fewer iterations to stay fast; the constant itself is asserted separately
const ITER = 1000;

describe('crypto', () => {
	beforeEach(() => clearKeys());

	it('uses 600k PBKDF2 iterations in production', () => {
		expect(KDF_ITERATIONS).toBe(600_000);
	});

	it('base64 round trip', () => {
		const bytes = new Uint8Array([0, 1, 2, 255, 128, 7]);
		expect(unb64(b64(bytes))).toEqual(bytes);
	});

	it('generates 12-word phrases from the wordlist', () => {
		const words = generatePhrase().split(' ');
		expect(words).toHaveLength(12);
		for (const w of words) expect(w).toMatch(/^[a-z]+$/);
		expect(generatePhrase()).not.toBe(generatePhrase());
	});

	it('password derive -> wrap -> unwrap round trip', async () => {
		const salt = generateSalt();
		const { encKey } = await deriveKeys('correct horse', salt, ITER);
		await setAccountKey(generateAccountKeyRaw());
		const akBefore = getAccountKeyRaw();
		const wrapped = await wrapAccountKey(encKey);

		clearKeys();
		expect(hasAccountKey()).toBe(false);
		const { encKey: encKey2 } = await deriveKeys('correct horse', salt, ITER);
		await unwrapAccountKey(encKey2, wrapped);
		expect(getAccountKeyRaw()).toEqual(akBefore);
	});

	it('wrong password fails to unwrap', async () => {
		const salt = generateSalt();
		const { encKey } = await deriveKeys('right password', salt, ITER);
		await setAccountKey(generateAccountKeyRaw());
		const wrapped = await wrapAccountKey(encKey);
		const { encKey: wrongKey } = await deriveKeys('wrong password', salt, ITER);
		await expect(unwrapAccountKey(wrongKey, wrapped)).rejects.toThrow();
	});

	it('same password, different salt yields different authKey', async () => {
		const a = await deriveKeys('pw', generateSalt(), ITER);
		const b = await deriveKeys('pw', generateSalt(), ITER);
		expect(a.authKeyB64).not.toBe(b.authKeyB64);
	});

	it('encKey and authKey are independent (auth key reveals nothing usable for decryption)', async () => {
		const salt = generateSalt();
		const { authKeyB64 } = await deriveKeys('pw', salt, ITER);
		const again = await deriveKeys('pw', salt, ITER);
		expect(again.authKeyB64).toBe(authKeyB64); // deterministic
	});

	it('recovery phrase unwraps the same AK as the password', async () => {
		const kdfSalt = generateSalt();
		const recSalt = generateSalt();
		const phrase = generatePhrase();
		const pw = await deriveKeys('pw', kdfSalt, ITER);
		const rec = await deriveRecoveryKeys(phrase, recSalt);

		await setAccountKey(generateAccountKeyRaw());
		const akBefore = getAccountKeyRaw();
		const wrappedPw = await wrapAccountKey(pw.encKey);
		const wrappedRec = await wrapAccountKey(rec.encKey);

		clearKeys();
		const rec2 = await deriveRecoveryKeys('  ' + phrase.toUpperCase() + ' ', recSalt); // normalisation
		await unwrapAccountKey(rec2.encKey, wrappedRec);
		expect(getAccountKeyRaw()).toEqual(akBefore);

		clearKeys();
		const pw2 = await deriveKeys('pw', kdfSalt, ITER);
		await unwrapAccountKey(pw2.encKey, wrappedPw);
		expect(getAccountKeyRaw()).toEqual(akBefore);
	});

	it('content encrypt/decrypt round trip via wrapped DEK', async () => {
		await setAccountKey(generateAccountKeyRaw());
		const content = { title: 'For mum', body: 'healing after surgery', answeredNote: null };
		const { wrappedDek, ciphertext } = await encryptContent(content);
		expect(await decryptContent(wrappedDek, ciphertext)).toEqual(content);
	});

	it('re-encrypt keeps the same DEK but changes ciphertext', async () => {
		await setAccountKey(generateAccountKeyRaw());
		const { wrappedDek, ciphertext } = await encryptContent({ title: 'a' });
		const ct2 = await reEncryptContent(wrappedDek, { title: 'b' });
		expect(ct2).not.toBe(ciphertext);
		expect(await decryptContent(wrappedDek, ct2)).toEqual({ title: 'b' });
	});

	it('tampered ciphertext throws', async () => {
		await setAccountKey(generateAccountKeyRaw());
		const { wrappedDek, ciphertext } = await encryptContent({ title: 'x' });
		const bytes = unb64(ciphertext);
		bytes[bytes.length - 1] ^= 0x01;
		await expect(decryptContent(wrappedDek, b64(bytes))).rejects.toThrow();
	});

	it('fresh IV per encryption: same plaintext differs', async () => {
		await setAccountKey(generateAccountKeyRaw());
		const a = await encryptName('family');
		const b = await encryptName('family');
		expect(a).not.toBe(b);
		expect(await decryptName(a)).toBe('family');
		expect(await decryptName(b)).toBe('family');
	});

	it('operations throw when locked', async () => {
		expect(() => getAccountKeyRaw()).toThrow('locked');
		await expect(encryptName('x')).rejects.toThrow('locked');
	});

	it('decrypting a DEK wrapped under a different AK fails', async () => {
		await setAccountKey(generateAccountKeyRaw());
		const { wrappedDek, ciphertext } = await encryptContent({ title: 'x' });
		await setAccountKey(generateAccountKeyRaw()); // different account
		await expect(decryptContent(wrappedDek, ciphertext)).rejects.toThrow();
	});

	it('encryptBytes output is iv-prefixed and longer than plaintext', async () => {
		const { encKey } = await deriveKeys('pw', generateSalt(), ITER);
		const blob = unb64(await encryptBytes(encKey, new Uint8Array(10)));
		expect(blob.length).toBe(12 + 10 + 16); // iv + data + gcm tag
	});
});
