/** Light/dark override, per device (like "keep me unlocked", not synced): the app.html
 *  head has a blocking copy of applyTheme's logic to set this before first paint, since
 *  this module only runs after the SPA has booted. */
export type Theme = 'system' | 'light' | 'dark';

const KEY = 'theme';

export function getTheme(): Theme {
	const v = localStorage.getItem(KEY);
	return v === 'light' || v === 'dark' ? v : 'system';
}

export function applyTheme(theme: Theme): void {
	if (theme === 'system') document.documentElement.removeAttribute('data-theme');
	else document.documentElement.setAttribute('data-theme', theme);
}

export function setTheme(theme: Theme): void {
	if (theme === 'system') localStorage.removeItem(KEY);
	else localStorage.setItem(KEY, theme);
	applyTheme(theme);
}
