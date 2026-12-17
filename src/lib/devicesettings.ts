import { nativePlugin } from './nativeplugin';
import { validTrack } from './music';

/* Per-device settings the Android Auto service honours (ADR 0002). localStorage stays the single
 * source of truth, like the theme override; the native side keeps a mirror because the service
 * cannot read WebView storage. In a plain browser there is no bridge and every call is a no-op. */

export interface DeviceSettings {
	titlesOnly: boolean;
	carText: boolean;
	musicOn: boolean;
	musicShuffle: boolean;
	musicTrack: string;
	shufflePrayers: boolean;
}

export const TITLES_ONLY_KEY = 'carTitlesOnly';
export const CAR_TEXT_KEY = 'carText';

type Store = Pick<Storage, 'getItem'>;

export function readDeviceSettings(store: Store = localStorage): DeviceSettings {
	return {
		titlesOnly: store.getItem(TITLES_ONLY_KEY) === '1',
		carText: store.getItem(CAR_TEXT_KEY) === '1',
		musicOn: store.getItem('carMusic') !== '0', // the car's own switch, on unless turned off
		musicShuffle: store.getItem('musicShuffle') === '1',
		musicTrack: validTrack(store.getItem('musicTrack')),
		shufflePrayers: store.getItem('shufflePrayers') === '1'
	};
}

type Bridge = { set(o: { json: string }): Promise<void>; get(): Promise<{ json: string | null }> };
const bridge = () => nativePlugin<Bridge>('HeartfeltSettings');

export const hasDeviceSettings = (): boolean => !!bridge();

/** Mirror the current settings to the native side. Best effort. */
export async function pushDeviceSettings(store: Store = localStorage): Promise<void> {
	try {
		await bridge()?.set({ json: JSON.stringify(readDeviceSettings(store)) });
	} catch {
		// the car keeps its previous settings
	}
}

/** Copy the switches the car can change from the native JSON into localStorage. Unknown or bad input changes nothing. */
export function applyDeviceSettings(json: string | null | undefined, store: Pick<Storage, 'setItem'> = localStorage): boolean {
	let o: Record<string, unknown>;
	try {
		o = JSON.parse(json ?? '');
	} catch {
		return false;
	}
	if (!o || typeof o !== 'object') return false;
	const flag = (v: unknown) => (v ? '1' : '0');
	if (typeof o.titlesOnly === 'boolean') store.setItem(TITLES_ONLY_KEY, flag(o.titlesOnly));
	if (typeof o.carText === 'boolean') store.setItem(CAR_TEXT_KEY, flag(o.carText));
	if (typeof o.musicOn === 'boolean') store.setItem('carMusic', flag(o.musicOn));
	if (typeof o.musicShuffle === 'boolean') store.setItem('musicShuffle', flag(o.musicShuffle));
	if (typeof o.shufflePrayers === 'boolean') store.setItem('shufflePrayers', flag(o.shufflePrayers));
	return true;
}

/** On app start: the car may have changed a setting since the phone last pushed, so take the native copy first.
 *  If the native side has never been set, push the phone's instead. */
export async function syncDeviceSettings(): Promise<void> {
	try {
		const b = bridge();
		if (!b) return;
		const { json } = await b.get();
		if (!applyDeviceSettings(json)) await pushDeviceSettings();
	} catch {
		// keep the phone's settings as they are
	}
}
