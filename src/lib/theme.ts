import { writable } from 'svelte/store';

/** Light/dark override, per device (like "keep me unlocked", not synced): the app.html
 *  head has a blocking copy of this module's apply logic to set it before first paint,
 *  since this module only runs once the SPA has booted.
 *
 *  A store, not a plain function pair, because two separate controls (the header toggle
 *  and the Settings radio group) both read and write it and need to stay in sync without
 *  a remount. Safe to read localStorage at module scope: ssr is off for the whole app, so
 *  this file only ever runs in the browser. */
export type Theme = 'system' | 'light' | 'dark';

const KEY = 'theme';

function readStored(): Theme {
	const v = localStorage.getItem(KEY);
	return v === 'light' || v === 'dark' ? v : 'system';
}

function applyTheme(theme: Theme): void {
	if (theme === 'system') document.documentElement.removeAttribute('data-theme');
	else document.documentElement.setAttribute('data-theme', theme);
}

export const theme = writable<Theme>(readStored());

export function setTheme(next: Theme): void {
	if (next === 'system') localStorage.removeItem(KEY);
	else localStorage.setItem(KEY, next);
	applyTheme(next);
	theme.set(next);
}
