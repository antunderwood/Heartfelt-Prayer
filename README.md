# Heartfelt

A private, end-to-end encrypted prayer app on Cloudflare Workers. A digital book of hours:
prayer requests with coloured tags and named sets, a card-style "pray now" mode (in order or
shuffled), optional quiet instrumental music while praying, an answered-prayer record,
archiving, a verse of the day and daily lectionary reading in the Berean Standard Bible,
manual light/dark theming, an in-app help guide, and offline read access as an installable
PWA.

## Security model

- **Zero-knowledge storage.** Prayer titles, bodies, answered notes, tag names and set names
  are encrypted on your device (AES-GCM 256) before they are sent anywhere. The server stores
  only ciphertext; whoever runs the app cannot read your prayers.
- **Key hierarchy.** Your password derives a master key via PBKDF2-SHA256 (600,000
  iterations), split with HKDF into an encryption key (never leaves the device) and an auth
  key (the only thing sent for login, stored salted-hashed). A random account key wraps a
  random per-prayer key for each prayer, so sharing individual prayers can be added later
  without re-encrypting anything.
- **Recovery phrase.** Signup shows a one-time 12-word phrase (EFF wordlist) that can also
  unwrap the account key. Lose the password AND the phrase and the data is unrecoverable by
  design; there is no back door.
- **What is deliberately plaintext.** Tag colours, ordering positions, timestamps,
  answered/archived flags and set membership edges. The server learns structure (how many
  prayers, when they change, the shape of the graph) but no content.
- **Honest caveats.** "Keep me unlocked on this device" caches the unwrapped key in
  IndexedDB; anyone with full access to your unlocked browser profile could extract it (turn
  it off in Settings for memory-only keys). And as with every web-delivered E2EE app, you are
  trusting the code the server ships; the zero-knowledge guarantee is about stored data.

## Stack

SvelteKit (SPA, `ssr=false`) + `adapter-cloudflare` on Workers, D1 for storage, native
WebCrypto, service worker + IndexedDB for offline. Zero runtime dependencies.

## Develop

```sh
npm install          # see note below if sharp fails
npx wrangler d1 migrations apply heartfelt-prayer --local
npm run dev          # vite dev with emulated D1
# or the real worker runtime:
npm run build && npx wrangler dev
npm test             # crypto + citation parser unit tests
npm run check        # svelte-check
npm run cf-types     # regenerate src/worker-configuration.d.ts after wrangler.jsonc changes
```

Note: on a machine with a Homebrew-installed libvips, `npm install` fails building `sharp`
(a transitive dependency of wrangler's dev server). Install with:

```sh
SHARP_IGNORE_GLOBAL_LIBVIPS=1 npm install
```

## Deploy

One-time setup:

```sh
npx wrangler login
npx wrangler d1 create heartfelt-prayer     # copy database_id into wrangler.jsonc
npx wrangler secret put ENUM_SECRET         # any long random string
```

Manual deploy:

```sh
npx wrangler d1 migrations apply heartfelt-prayer --remote
npm run build && npx wrangler deploy
```

Continuous deploy: `.github/workflows/deploy.yml` runs tests, type checks and the build on
every push and pull request; on a push to `main` that passes, it applies D1 migrations and
deploys. It needs two repository secrets (GitHub repo, Settings, Secrets and variables,
Actions):

- `CLOUDFLARE_API_TOKEN`: create at dash.cloudflare.com, My Profile, API Tokens, using the
  "Edit Cloudflare Workers" template, and add the account-level `D1: Edit` permission.
- `CLOUDFLARE_ACCOUNT_ID`: shown on the right of any zone overview, or `npx wrangler whoami`.

## Daily reading

`GET /api/reading?date=YYYY-MM-DD` returns both the lectionary reading and the verse of the
day for that date, fetched in parallel; either can come back `null` on an upstream failure
without breaking the other or the prayer list.

- **Lectionary.** Fetches the day's citations from [lectio-api.org](https://lectio-api.org)
  (Revised Common Lectionary; weekdays fall back to the composite `episcopal` tradition,
  since RCL proper covers Sundays and festivals) and resolves each citation to Berean
  Standard Bible text from [bible.helloao.org](https://bible.helloao.org) (public domain, no
  key, no rate limit). Cached in D1, one row per date.
- **Verse of the day.** Indexes into a curated list of well-known references (in
  `src/lib/server/reading.ts`) by day of year, so it repeats on a roughly-yearly cycle rather
  than needing fresh content forever. Resolving a verse means fetching its whole chapter
  (the Bible API has no single-verse endpoint), so the rest of that chapter is cached
  alongside it; the Today page reveals five more verses before or after at a time, on
  request. Cached in D1, one row per day of year (not per date, so the cache never grows).

The Daily reading section in Settings chooses whether Today shows the verse of the day, the
fuller lectionary reading, or both, and which sections of the fuller reading (Old Testament,
Psalm, New Testament, Gospel) appear.

## Music

The Pray page has a small player (track picker, play/pause, volume; choice and volume are
remembered per device) with quiet instrumental tracks that loop while you pray. A per-device
setting (Settings, Music, off by default) starts the music automatically when a prayer
session begins; the player can still start or stop it during any session.

The files live in `static/music/` as numbered AAC files (`1.m4a` ...), streamed on demand
rather than precached by the service worker. They are hand-picked (human-composed, not
AI-generated) Christian instrumental tracks from [Pixabay](https://pixabay.com/music/),
used under the [Pixabay Content Licence](https://pixabay.com/service/license-summary/)
(free to use, no attribution required, but not redistributable as standalone files). To
change the set, drop MP3s in a folder and convert with
`afconvert -f m4af -d aac -b 96000 in.mp3 N.m4a`, then update the track count in
`src/routes/pray/+page.svelte`.
