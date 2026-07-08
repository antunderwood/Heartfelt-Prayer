/// <reference types="@sveltejs/kit" />
/// <reference lib="webworker" />
import { build, files, version } from '$service-worker';

const sw = self as unknown as ServiceWorkerGlobalScope;
const CACHE = `heartfelt-${version}`;
// Music is streamed on demand, not precached: several MB per track, and the
// <audio> element only fetches what it plays.
const ASSETS = [...build, ...files.filter((f) => !f.startsWith('/music/'))];
const SHELL = '/';

sw.addEventListener('install', (event) => {
	event.waitUntil(
		(async () => {
			const cache = await caches.open(CACHE);
			await cache.addAll(ASSETS);
			// cache one rendered shell page; the SPA router handles every route from it
			try {
				const shell = await fetch(SHELL);
				if (shell.ok) await cache.put(SHELL, shell);
			} catch {
				// offline install: shell arrives on the first online navigation
			}
			await sw.skipWaiting();
		})()
	);
});

sw.addEventListener('activate', (event) => {
	event.waitUntil(
		(async () => {
			for (const key of await caches.keys()) {
				if (key !== CACHE) await caches.delete(key);
			}
			await sw.clients.claim();
		})()
	);
});

sw.addEventListener('fetch', (event) => {
	const { request } = event;
	if (request.method !== 'GET') return;
	const url = new URL(request.url);
	if (url.origin !== location.origin) return;
	// API responses are never cached here; offline data lives in IndexedDB
	if (url.pathname.startsWith('/api/')) return;

	event.respondWith(
		(async () => {
			const cache = await caches.open(CACHE);
			if (ASSETS.includes(url.pathname)) {
				const hit = await cache.match(url.pathname);
				if (hit) return hit;
			}
			try {
				const res = await fetch(request);
				// keep the shell fresh for offline navigations
				if (request.mode === 'navigate' && res.ok) await cache.put(SHELL, res.clone());
				return res;
			} catch (err) {
				if (request.mode === 'navigate') {
					const shell = await cache.match(SHELL);
					if (shell) return shell;
				}
				const hit = await cache.match(request);
				if (hit) return hit;
				throw err;
			}
		})()
	);
});
