import { describe, it, expect, afterEach, vi } from 'vitest';
import { toNativeCache, syncNativeCache, clearNativeCache, type CacheSource } from '../src/lib/nativecache';

const raw: CacheSource & { prayers: { created_at?: number; plaintext?: string }[] } = {
	prayers: [
		{ id: 'p1', wrapped_dek: 'dek1', ciphertext: 'ct1', position: 0, answered_at: null, archived: 0, created_at: 5 }
	],
	tags: [{ id: 't1', name_ct: 'tagct', color: '#fff' } as never],
	sets: [{ id: 's1', name_ct: 'setct', position: 1 }],
	prayerTags: [{ prayer_id: 'p1', tag_id: 't1' }],
	setPrayers: [{ set_id: 's1', prayer_id: 'p1', position: 0 }],
	readingPrefs: { showLectionary: false }
};

describe('toNativeCache', () => {
	it('carries ciphertext and ids only, dropping everything not whitelisted', () => {
		const out = toNativeCache(raw, null, '2026-12-10', 42);
		expect(out.prayers[0]).toEqual({
			id: 'p1', wrapped_dek: 'dek1', ciphertext: 'ct1', position: 0, answered_at: null, archived: 0
		});
		expect(out.tags[0]).toEqual({ id: 't1', name_ct: 'tagct' });
		expect(out.syncedAt).toBe(42);
		expect(out.reading).toBeNull();
		expect(out.readingPrefs).toEqual({ showLectionary: false });
	});

	it('keeps the reading with its date and drops the verse-of-day context', () => {
		const verses = [{ v: '1', t: 'In the beginning' }];
		const out = toNativeCache(
			raw,
			{
				readings: [{ type: 'psalm', citation: 'Psalm 1', verses }],
				verseOfDay: { type: 'verse_of_day', citation: 'John 3:16', verses, before: [], after: [] } as never
			},
			'2026-12-10'
		);
		expect(out.reading?.date).toBe('2026-12-10');
		expect(out.reading?.verseOfDay).toEqual({ type: 'verse_of_day', citation: 'John 3:16', verses });
		expect(JSON.stringify(out)).not.toContain('before');
	});
});

describe('bridge', () => {
	afterEach(() => {
		delete (globalThis as { Capacitor?: unknown }).Capacitor;
		vi.restoreAllMocks();
	});

	it('is a no-op in a plain browser', async () => {
		await expect(syncNativeCache(raw)).resolves.toBeUndefined();
		await expect(clearNativeCache()).resolves.toBeUndefined();
	});

	it('saves the payload through the plugin, even if the reading fetch fails', async () => {
		const save = vi.fn().mockResolvedValue(undefined);
		(globalThis as { Capacitor?: unknown }).Capacitor = { Plugins: { HeartfeltCache: { save, clear: vi.fn() } } };
		vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new Error('offline')));
		await syncNativeCache(raw);
		const saved = JSON.parse(save.mock.calls[0][0].json);
		expect(saved.prayers).toHaveLength(1);
		expect(saved.reading).toBeNull();
		vi.unstubAllGlobals();
	});

	it('swallows plugin failures', async () => {
		(globalThis as { Capacitor?: unknown }).Capacitor = {
			Plugins: { HeartfeltCache: { save: vi.fn().mockRejectedValue(new Error('x')), clear: vi.fn().mockRejectedValue(new Error('y')) } }
		};
		vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new Error('offline')));
		await expect(syncNativeCache(raw)).resolves.toBeUndefined();
		await expect(clearNativeCache()).resolves.toBeUndefined();
		vi.unstubAllGlobals();
	});
});
