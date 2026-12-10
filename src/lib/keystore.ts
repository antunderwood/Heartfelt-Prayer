import { b64 } from './base64';
import { getAccountKeyRaw } from './crypto';

/* Android shell only (ADR 0002): the Capacitor plugin wraps the Account key with the Keystore for
 * the Auto service. In a plain browser there is no bridge, so every call is a no-op. */
type Bridge = { store(o: { key: string }): Promise<void>; wipe(): Promise<void> };

function bridge(): Bridge | undefined {
	return (globalThis as { Capacitor?: { Plugins?: { HeartfeltKeystore?: Bridge } } }).Capacitor
		?.Plugins?.HeartfeltKeystore;
}

export const hasKeystore = (): boolean => !!bridge();

export async function storeKeyNatively(): Promise<void> {
	try {
		await bridge()?.store({ key: b64(getAccountKeyRaw()) });
	} catch {
		// the phone UI works without it; only Android Auto needs the key
	}
}

export async function wipeNativeKey(): Promise<void> {
	try {
		await bridge()?.wipe();
	} catch {
		// nothing stored, or no bridge
	}
}
