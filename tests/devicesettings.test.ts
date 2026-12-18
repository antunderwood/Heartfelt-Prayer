import { describe, it, expect, afterEach, vi } from 'vitest';
import { readDeviceSettings, pushDeviceSettings, hasDeviceSettings, applyDeviceSettings } from '../src/lib/devicesettings';

const store = (o: Record<string, string>) => ({ getItem: (k: string) => o[k] ?? null });

describe('readDeviceSettings', () => {
	it('defaults to full prayers, car music on, first track', () => {
		expect(readDeviceSettings(store({}))).toEqual({
			titlesOnly: false, carText: false, musicOn: true, musicShuffle: false, musicTrack: '1.m4a', shufflePrayers: false
		});
	});

	it('reuses the existing web music preferences', () => {
		const s = readDeviceSettings(store({ carMusic: '0', musicShuffle: '1', musicTrack: '4.m4a', carTitlesOnly: '1' }));
		expect(s).toEqual({ titlesOnly: true, carText: false, musicOn: false, musicShuffle: true, musicTrack: '4.m4a', shufflePrayers: false });
	});

	it('falls back to the first track when the stored one is unknown', () => {
		expect(readDeviceSettings(store({ musicTrack: '99.m4a' })).musicTrack).toBe('1.m4a');
	});
});

describe('pushDeviceSettings', () => {
	afterEach(() => delete (globalThis as { Capacitor?: unknown }).Capacitor);

	it('is a no-op without the bridge', async () => {
		expect(hasDeviceSettings()).toBe(false);
		await expect(pushDeviceSettings(store({}))).resolves.toBeUndefined();
	});

	it('sends the settings as JSON and swallows failures', async () => {
		const set = vi.fn().mockResolvedValue(undefined);
		(globalThis as { Capacitor?: unknown }).Capacitor = { Plugins: { HeartfeltSettings: { set } } };
		await pushDeviceSettings(store({ carTitlesOnly: '1' }));
		expect(JSON.parse(set.mock.calls[0][0].json).titlesOnly).toBe(true);
		set.mockRejectedValue(new Error('x'));
		await expect(pushDeviceSettings(store({}))).resolves.toBeUndefined();
	});
});

describe('applyDeviceSettings', () => {
	const sink = () => {
		const data: Record<string, string> = {};
		return { data, setItem: (k: string, v: string) => void (data[k] = v) };
	};

	it('copies what the car changed into the phone settings', () => {
		const s = sink();
		expect(applyDeviceSettings(JSON.stringify({ titlesOnly: true, carText: true, musicOn: false, musicShuffle: true, musicTrack: '3.m4a' }), s)).toBe(true);
		expect(s.data).toEqual({ carTitlesOnly: '1', carText: '1', carMusic: '0', musicShuffle: '1' });
	});

	it('ignores missing, malformed and mistyped input', () => {
		const s = sink();
		expect(applyDeviceSettings(null, s)).toBe(false);
		expect(applyDeviceSettings('nope', s)).toBe(false);
		expect(applyDeviceSettings(JSON.stringify({ carText: 'yes' }), s)).toBe(true);
		expect(s.data).toEqual({});
	});
});
