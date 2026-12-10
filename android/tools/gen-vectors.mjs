// Generates synthetic test vectors by running the REAL src/lib/crypto.ts.
// Usage: node android/tools/gen-vectors.mjs   (needs network once for npx esbuild)
// Output: android/crypto-spike/src/test/resources/vectors.json
import { execFileSync } from 'node:child_process';
import { writeFileSync, mkdtempSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join, dirname } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const root = join(dirname(fileURLToPath(import.meta.url)), '..', '..');
const tmp = mkdtempSync(join(tmpdir(), 'hp-vec-'));
const bundle = join(tmp, 'crypto.mjs');
execFileSync('npx', ['--yes', 'esbuild', join(root, 'src/lib/crypto.ts'), '--bundle', '--format=esm',
  '--platform=node', `--outfile=${bundle}`], { stdio: 'inherit' });

// crypto.ts uses Uint8Array.toBase64/fromBase64, missing on older Node.
if (!Uint8Array.prototype.toBase64) {
  Uint8Array.prototype.toBase64 = function () { return Buffer.from(this).toString('base64'); };
  Uint8Array.fromBase64 = (s) => new Uint8Array(Buffer.from(s, 'base64'));
}
const c = await import(pathToFileURL(bundle).href);
const dec = (s) => Buffer.from(s, 'base64');

const out = { generatedBy: 'android/tools/gen-vectors.mjs from src/lib/crypto.ts', passwordCases: [], recoveryCases: [], prayerCases: [], nameCases: [] };

// Password -> masterKey -> encKey/authKey -> unwrap account key
const pwCases = [
  { label: 'ascii, 600k', password: 'correct horse battery staple', iterations: 600_000 },
  { label: 'unicode NFC, 600k', password: 'pässwörd-日本語-🙏-lengthy', iterations: 600_000 },
  { label: 'low iterations', password: 'short-iter-password', iterations: 1000 }
];
for (const p of pwCases) {
  const salt = c.generateSalt();
  const { encKey, authKeyB64 } = await c.deriveKeys(p.password, salt, p.iterations);
  const akRaw = c.generateAccountKeyRaw();
  await c.setAccountKey(akRaw);
  const wrappedAccountKey = await c.wrapAccountKey(encKey);
  out.passwordCases.push({ ...p, kdfSaltB64: salt, expectedAuthKeyB64: authKeyB64, wrappedAccountKeyB64: wrappedAccountKey, expectedAccountKeyB64: c.b64(akRaw) });
}

// Recovery phrase -> HKDF(salt) -> encKey/authKey
const phrase = c.generatePhrase();
const phraseVariants = [phrase, `  ${phrase.toUpperCase().replace(/ /g, '   ')}\n`];
for (const input of phraseVariants) {
  const salt = c.generateSalt();
  const { encKey, authKeyB64 } = await c.deriveRecoveryKeys(input, salt);
  const akRaw = c.generateAccountKeyRaw();
  await c.setAccountKey(akRaw);
  out.recoveryCases.push({ phraseInput: input, recoverySaltB64: salt, expectedAuthKeyB64: authKeyB64, wrappedAccountKeyB64: await c.wrapAccountKey(encKey), expectedAccountKeyB64: c.b64(akRaw) });
}

// Prayers + names under one fixed account key
const ak = c.generateAccountKeyRaw();
await c.setAccountKey(ak);
out.accountKeyB64 = c.b64(ak);
const contents = [
  { title: 'For Sam', body: 'Please heal Sam\'s knee.\nSecond line.' },
  { title: 'Gratitude 🙏', body: 'Thank you for café mornings, 日本語, and "quotes" \\ slashes.', answeredNote: 'Answered on Tuesday' },
  { title: 'Empty body', body: '', answeredNote: null },
  { title: 'Long', body: 'lorem ipsum '.repeat(2000) }
];
for (const content of contents) {
  const { wrappedDek, ciphertext } = await c.encryptContent(content);
  out.prayerCases.push({ wrappedDekB64: wrappedDek, ciphertextB64: ciphertext, expectedJson: JSON.stringify(content) });
}
for (const name of ['Family', 'Work ☕', '']) {
  out.nameCases.push({ blobB64: await c.encryptName(name), expected: name });
}
// Negative: tampered ciphertext must fail
const t = dec(out.prayerCases[0].ciphertextB64); t[t.length - 1] ^= 1;
out.tamperedCiphertextB64 = t.toString('base64');
out.tamperedWrappedDekB64 = out.prayerCases[0].wrappedDekB64;

const dest = join(root, 'android/crypto-spike/src/test/resources/vectors.json');
writeFileSync(dest, JSON.stringify(out, null, 1));
console.log('wrote', dest);
