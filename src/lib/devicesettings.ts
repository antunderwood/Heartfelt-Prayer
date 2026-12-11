import { nativePlugin } from './nativeplugin';
import { validTrack } from './music';

/* Per-device settings the Android Auto service honours (ADR 0002). localStorage stays the single
 * source of truth, like the theme override; the native side keeps a mirror because the service
 * cannot read WebView storage. In a plain browser there is no bridge and every call is a no-op. */

export type CarPacing = 'timed' | 'manual';

export interface DeviceSettings {
	pacing: CarPacing;
	titlesOnly: boolean;
	musicOn: boolean;
	musicShuffle: boolean;
	musicTrack: string;
}

export const PACING_KEY = 'carPacing';
export const TITLES_ONLY_KEY = 'carTitlesOnly';

type Store = Pick<Storage, 'getItem'>;

export function readDeviceSettings(store: Store = localStorage): DeviceSettings {
	return {
		pacing: store.getItem(PACING_KEY) === 'manual' ? 'manual' : 'timed',
		titlesOnly: store.getItem(TITLES_ONLY_KEY) === '1',
		musicOn: store.getItem('carMusic') !== '0', // the car's own switch, on unless turned off
		musicShuffle: store.getItem('musicShuffle') === '1',
		musicTrack: validTrack(store.getItem('musicTrack'))
	};
}

type Bridge = { set(o: { json: string }): Promise<void> };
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
