/* Android shell only (ADR 0002). Looks up a native Capacitor plugin by name; in a plain browser
 * there is no bridge, so this returns undefined and every caller no-ops. */
export function nativePlugin<T>(name: string): T | undefined {
	return (globalThis as { Capacitor?: { Plugins?: Record<string, T | undefined> } }).Capacitor?.Plugins?.[name];
}
