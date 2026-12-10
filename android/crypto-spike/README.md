# Crypto spike: Kotlin decrypts what `src/lib/crypto.ts` encrypts

Proves ADR 0001 is feasible. `HeartfeltCrypto.kt` is a JVM/Android-compatible port of the decrypt side
(PBKDF2 and HKDF over HMAC-SHA256, AES-256-GCM). Tests run against vectors produced by the real web code.

```
node android/tools/gen-vectors.mjs      # regenerate vectors.json (synthetic data only; needs network for npx esbuild)
cd android/crypto-spike && gradle test  # run the Kotlin tests
```

Covered: password path (600k and 1k iterations, unicode password), recovery phrase path (messy case and whitespace),
account key unwrap, per-prayer DEK unwrap and content decrypt (unicode, empty body, null note, ~24 KB body),
tag/set names, and rejection of tampered ciphertext and wrong keys.

Not covered (needs a device): Android Keystore wrapping, Android's own javax.crypto provider (the code only uses
HmacSHA256 and AES/GCM/NoPadding, available since API 26 at least), and 600k-iteration timing on a phone.
Vectors are committed, so regenerate and re-run whenever `crypto.ts` changes its scheme.
