# Android Auto decrypts prayers with its own Kotlin crypto

Android Auto needs a native media service that can start with the phone app closed, so it cannot borrow the WebView's WebCrypto. We reimplement the key unwrap and AES-GCM decrypt in Kotlin, keep the account key wrapped by the Android Keystore after the owner logs in on the phone, and cache only ciphertext, decrypting each prayer as it is spoken.

We considered having the WebView hand decrypted text to the service (no second implementation, but the car only works after the app is opened and unlocked that day) and pre-rendering audio on the phone (plaintext speech at rest).

Consequence: two crypto implementations must stay compatible. `tests/crypto.test.ts` vectors are the shared oracle, and the Kotlin side must pass the same vectors.
