<script lang="ts">
	import '../app.css';
	import { onMount } from 'svelte';
	import { goto } from '$app/navigation';
	import { page } from '$app/state';
	import { authState, initAuth, lock, offline, pendingWrites, syncNow, unlock } from '$lib/stores';
	import { theme, setTheme, type Theme } from '$lib/theme';

	let { children } = $props();
	let password = $state('');
	let unlockError = $state('');
	let busy = $state(false);

	onMount(() => {
		initAuth();
		/* Without these the offline flag was written once, inside the initial load, and never
		 * again: reconnecting left the app read-only until it was killed and relaunched, and
		 * losing signal left every control looking live until a write failed. */
		const goOnline = () => {
			offline.set(false);
			syncNow();
		};
		const goOffline = () => offline.set(true);
		window.addEventListener('online', goOnline);
		window.addEventListener('offline', goOffline);
		if (!navigator.onLine) offline.set(true);
		return () => {
			window.removeEventListener('online', goOnline);
			window.removeEventListener('offline', goOffline);
		};
	});

	const isPublic = $derived(['/login', '/signup', '/recover'].includes(page.url.pathname));

	const THEME_CYCLE: Theme[] = ['light', 'dark', 'system'];
	const themeDescription = $derived(
		$theme === 'system' ? 'matching this device' : $theme === 'light' ? 'light' : 'dark'
	);

	function cycleTheme() {
		setTheme(THEME_CYCLE[(THEME_CYCLE.indexOf($theme) + 1) % THEME_CYCLE.length]);
	}

	$effect(() => {
		if ($authState === 'anon' && !isPublic) goto('/login');
	});

	async function handleUnlock(e: SubmitEvent) {
		e.preventDefault();
		busy = true;
		unlockError = '';
		try {
			await unlock(password);
			password = '';
		} catch {
			unlockError = 'That password does not unlock your prayers.';
		} finally {
			busy = false;
		}
	}
</script>

<svelte:head>
	<title>Heartfelt</title>
</svelte:head>

{#if isPublic}
	{@render children()}
{:else if $authState === 'unknown'}
	<div class="centred"><p class="muted">Opening…</p></div>
{:else if $authState === 'locked'}
	<div class="centred">
		<form class="card unlock" onsubmit={handleUnlock}>
			<p class="rubric">Heartfelt</p>
			<h1>Locked</h1>
			<p class="muted">Enter your password to unlock your prayers on this device.</p>
			<label for="unlock-pw">Password</label>
			<input
				id="unlock-pw"
				type="password"
				bind:value={password}
				autocomplete="current-password"
				required
				aria-invalid={!!unlockError}
				aria-describedby={unlockError ? 'unlock-error' : undefined}
			/>
			{#if unlockError}<p id="unlock-error" class="error" role="alert">{unlockError}</p>{/if}
			<div class="actions">
				<button type="submit" disabled={busy}>{busy ? 'Unlocking…' : 'Unlock'}</button>
				<!-- someone who has forgotten their own password will not click "sign in as
				     someone else", which was the only way out of this screen -->
				<a href="/recover" onclick={() => authState.set('anon')}>Forgotten your password?</a>
			</div>
			<p class="muted small">
				Not your device? <a href="/login" onclick={() => authState.set('anon')}>Sign in as someone else</a>.
			</p>
		</form>
	</div>
{:else if $authState === 'unlocked'}
	<div class="frame">
		<header>
			<div class="header-top">
				<a class="wordmark" href="/">
					<img src="/icons/icon-192.png" alt="" width="28" height="28" />
					<span class="wordmark-text">Heartfelt</span>
				</a>
				<div class="header-icons">
					<a
						class="icon"
						href="/help"
						aria-label="Help"
						title="Help"
						aria-current={page.url.pathname === '/help' ? 'page' : undefined}
					>
						<svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
							<circle cx="12" cy="12" r="10" />
							<path d="M9.09 9a3 3 0 0 1 5.83 1c0 2-3 3-3 3" />
							<line x1="12" y1="17" x2="12.01" y2="17" />
						</svg>
					</a>
					<button
						class="icon theme-toggle"
						onclick={cycleTheme}
						aria-label="Theme: {themeDescription}. Click to change."
						title="Theme: {themeDescription}"
					>
						{#if $theme === 'light'}
							<svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
								<circle cx="12" cy="12" r="4" />
								<path
									d="M12 2v2.5M12 19.5V22M4.22 4.22l1.77 1.77M18 18l1.78 1.78M2 12h2.5M19.5 12H22M4.22 19.78L6 18M18 6l1.78-1.78"
								/>
							</svg>
						{:else if $theme === 'dark'}
							<svg viewBox="0 0 24 24" width="16" height="16" fill="currentColor">
								<path d="M20.5 14.5a8.5 8.5 0 1 1-9-13 7 7 0 0 0 9 13z" />
							</svg>
						{:else}
							<svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2">
								<circle cx="12" cy="12" r="8.5" />
								<path d="M12 3.5a8.5 8.5 0 0 1 0 17z" fill="currentColor" stroke="none" />
							</svg>
						{/if}
					</button>
					<a
						class="icon"
						href="/settings"
						aria-label="Settings"
						title="Settings"
						aria-current={page.url.pathname === '/settings' ? 'page' : undefined}
					>
						<svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2">
							<path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z" />
							<circle cx="12" cy="12" r="3" />
						</svg>
					</a>
				</div>
			</div>
		</header>
		<nav class="tabbar" aria-label="Main">
			<div class="tabbar-inner">
				<a href="/" aria-current={page.url.pathname === '/' ? 'page' : undefined}>
					<svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2">
						<rect x="4" y="5" width="16" height="15" rx="2" />
						<path d="M4 9h16M9 3v4M15 3v4" />
					</svg>
					<span>Today</span>
					<span class="tab-underline"></span>
				</a>
				<a href="/pray" aria-current={page.url.pathname === '/pray' ? 'page' : undefined}>
					<svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2">
						<path d="M12 20s-7-4.35-7-9.5A4.5 4.5 0 0 1 12 7a4.5 4.5 0 0 1 7 3.5C19 15.65 12 20 12 20Z" />
					</svg>
					<span>Pray</span>
					<span class="tab-underline"></span>
				</a>
				<a href="/prayers" aria-current={page.url.pathname === '/prayers' ? 'page' : undefined}>
					<svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2">
						<path d="M5 4h11a2 2 0 0 1 2 2v14l-7.5-3L5 20V4Z" />
					</svg>
					<span>Prayers</span>
					<span class="tab-underline"></span>
				</a>
				<a href="/answered" aria-current={page.url.pathname === '/answered' ? 'page' : undefined}>
					<svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2">
						<circle cx="12" cy="12" r="9" />
						<path d="M8.5 12.5l2.3 2.3L16 9.6" />
					</svg>
					<span>Answered</span>
					<span class="tab-underline"></span>
				</a>
			</div>
		</nav>
		{#if $offline}
			<!-- it is no longer read-only: writes are kept on the device and sent on reconnect -->
			<p class="offline-note" role="status">
				{#if $pendingWrites > 0}
					Offline. {$pendingWrites} {$pendingWrites === 1 ? 'change is' : 'changes are'} saved here and
					will sync when you are back.
				{:else}
					Offline. Your prayers are here, and anything you change will sync when you are back.
				{/if}
			</p>
		{/if}
		<main>
			{@render children()}
		</main>
		<footer>
			<button class="icon" onclick={lock} title="Lock now">Lock</button>
		</footer>
	</div>
{/if}

<style>
	.centred {
		min-height: 100dvh;
		display: grid;
		place-items: center;
		padding: 1rem;
	}

	.unlock {
		width: min(24rem, 100%);
		padding: 1.5rem;
	}

	/* the heading names the state, not the brand: "Locked" is what a person needs to read
	 * here, and it is what a screen reader should announce as the page heading */
	.unlock h1 {
		/* the declared headline step; 1.5rem was a twelfth size that existed here and on the
		 * pray picker and nowhere else */
		font-size: 1.6rem;
		margin-bottom: 0.5rem;
	}

	.unlock .small {
		font-size: 0.85rem;
		margin: 1rem 0 0;
	}

	.wordmark {
		font-family: var(--display);
		font-style: italic;
		font-weight: 620;
		font-size: 1.5rem;
		text-decoration: none;
	}

	header .wordmark {
		display: inline-flex;
		align-items: center;
		gap: 0.5rem;
		/* lets the wordmark shrink and truncate instead of forcing the icon row onto its
		 * own line, which is what a larger system text size did here: header-top has no
		 * room to spare, and a flex child's default min-width is its content's full width */
		min-width: 0;
		flex-shrink: 1;
	}

	header .wordmark img {
		display: block;
		flex-shrink: 0;
	}

	.wordmark-text {
		overflow: hidden;
		text-overflow: ellipsis;
		white-space: nowrap;
		min-width: 0;
	}

	.actions {
		margin-top: 1.25rem;
		display: flex;
		flex-wrap: wrap;
		align-items: center;
		gap: 1rem;
	}

	/* the way out of a locked screen should not be the smallest thing on it */
	.actions a {
		display: inline-flex;
		align-items: center;
		min-height: 2.75rem;
		font-size: 0.85rem;
		color: var(--ink-soft);
	}

	.frame {
		max-width: 40rem;
		margin: 0 auto;
		/* the tabbar is fixed below the viewport's own bottom edge, not the frame's, so its
		 * height (plus the home-indicator safe area) has to be reserved here instead */
		padding: 1rem 1rem calc(3rem + 60px + env(safe-area-inset-bottom));
	}

	header {
		padding: 0.35rem 0 0.6rem;
		border-bottom: 1px solid var(--rule);
		margin-bottom: 0.9rem;
	}

	.header-top {
		display: flex;
		flex-wrap: nowrap;
		align-items: center;
		justify-content: space-between;
		gap: 0.5rem 0.6rem;
	}

	.header-icons {
		display: flex;
		align-items: center;
		gap: 0.15rem;
		flex-shrink: 0;
	}

	.header-icons .icon {
		display: inline-flex;
		align-items: center;
		flex-shrink: 0;
		padding: 0.25rem;
	}

	.header-icons a.icon[aria-current='page'] {
		color: var(--gold-text);
	}

	/* Fixed below the viewport, not the frame: a bottom tab bar has to stay put while the
	 * page it belongs to scrolls underneath it. */
	.tabbar {
		position: fixed;
		left: 0;
		right: 0;
		bottom: 0;
		background: var(--paper);
		border-top: 1px solid color-mix(in srgb, var(--gold-text) 30%, transparent);
		padding-bottom: env(safe-area-inset-bottom);
		z-index: 10;
	}

	.tabbar-inner {
		display: flex;
		max-width: 40rem;
		height: 60px;
		margin: 0 auto;
	}

	/* each tab fills the full 60px bar height, well clear of the 44px tap-target floor */
	.tabbar a {
		flex: 1;
		display: flex;
		flex-direction: column;
		align-items: center;
		justify-content: center;
		gap: 3px;
		text-decoration: none;
		color: var(--ink-soft);
		font-size: 0.62rem;
		font-weight: 600;
	}

	.tabbar a[aria-current='page'] {
		color: var(--ink);
	}

	.tab-underline {
		width: 16px;
		height: 2px;
		border-radius: 2px;
		background: transparent;
	}

	.tabbar a[aria-current='page'] .tab-underline {
		background: var(--gold-text);
	}

	.offline-note {
		font-size: 0.85rem;
		color: var(--ink-soft);
		background: var(--linen-deep);
		border-radius: var(--radius);
		padding: 0.5rem 0.75rem;
	}

	footer {
		margin-top: 3rem;
		text-align: center;
	}
</style>
