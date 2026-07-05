<script lang="ts">
	import '../app.css';
	import { onMount } from 'svelte';
	import { goto } from '$app/navigation';
	import { page } from '$app/state';
	import { authState, initAuth, lock, offline, unlock } from '$lib/stores';
	import { theme, setTheme, type Theme } from '$lib/theme';

	let { children } = $props();
	let password = $state('');
	let unlockError = $state('');
	let busy = $state(false);

	onMount(initAuth);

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
			<p class="rubric">Locked</p>
			<h1 class="wordmark">Heartfelt</h1>
			<p class="muted">Enter your password to unlock your prayers on this device.</p>
			<label for="unlock-pw">Password</label>
			<input id="unlock-pw" type="password" bind:value={password} autocomplete="current-password" required />
			{#if unlockError}<p class="error">{unlockError}</p>{/if}
			<div class="actions">
				<button type="submit" disabled={busy}>{busy ? 'Unlocking…' : 'Unlock'}</button>
				<a href="/login" onclick={() => authState.set('anon')}>Sign in as someone else</a>
			</div>
		</form>
	</div>
{:else if $authState === 'unlocked'}
	<div class="frame">
		<header>
			<div class="header-top">
				<a class="wordmark" href="/">
					<img src="/icons/icon-192.png" alt="" width="28" height="28" />
					Heartfelt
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
				</div>
			</div>
			<nav>
				<a href="/" aria-current={page.url.pathname === '/' ? 'page' : undefined}>Today</a>
				<a href="/pray" aria-current={page.url.pathname === '/pray' ? 'page' : undefined}>Pray</a>
				<a href="/prayers" aria-current={page.url.pathname === '/prayers' ? 'page' : undefined}>Prayers</a>
				<a href="/answered" aria-current={page.url.pathname === '/answered' ? 'page' : undefined}>Answered</a>
				<a href="/settings" aria-current={page.url.pathname === '/settings' ? 'page' : undefined}>Settings</a>
			</nav>
		</header>
		{#if $offline}
			<p class="offline-note">Offline: showing your saved prayers, read-only.</p>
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
	}

	header .wordmark img {
		display: block;
	}

	.actions {
		margin-top: 1.25rem;
		display: flex;
		flex-wrap: wrap;
		align-items: center;
		gap: 1rem;
	}

	.actions a {
		font-size: 0.85rem;
		color: var(--ink-soft);
	}

	.frame {
		max-width: 40rem;
		margin: 0 auto;
		padding: 1rem 1rem 3rem;
	}

	header {
		padding: 0.5rem 0 1rem;
		border-bottom: 1px solid var(--gold-soft);
		margin-bottom: 1.5rem;
	}

	.header-top {
		display: flex;
		align-items: center;
		justify-content: space-between;
		gap: 1rem;
		margin-bottom: 0.5rem;
	}

	nav {
		display: flex;
		flex-wrap: wrap;
		gap: 0.35rem 1rem;
		font-size: 0.9rem;
	}

	.header-icons {
		display: flex;
		align-items: center;
		gap: 0.35rem;
	}

	.header-icons .icon {
		display: inline-flex;
		align-items: center;
		flex-shrink: 0;
		padding: 0.25rem;
		text-decoration: none;
	}

	.header-icons a.icon[aria-current='page'] {
		color: var(--gold);
	}

	nav a {
		text-decoration: none;
		color: var(--ink-soft);
		padding-bottom: 2px;
	}

	nav a[aria-current='page'] {
		color: var(--ink);
		border-bottom: 2px solid var(--gold);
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
