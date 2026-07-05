<script lang="ts">
	import '../app.css';
	import { onMount } from 'svelte';
	import { goto } from '$app/navigation';
	import { page } from '$app/state';
	import { authState, initAuth, lock, offline, unlock } from '$lib/stores';

	let { children } = $props();
	let password = $state('');
	let unlockError = $state('');
	let busy = $state(false);

	onMount(initAuth);

	const isPublic = $derived(['/login', '/signup', '/recover'].includes(page.url.pathname));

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
			<a class="wordmark" href="/">
				<img src="/icons/icon-192.png" alt="" width="28" height="28" />
				Heartfelt
			</a>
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
		display: flex;
		align-items: baseline;
		justify-content: space-between;
		gap: 0.5rem 1rem;
		flex-wrap: wrap;
		padding: 0.5rem 0 1rem;
		border-bottom: 1px solid var(--gold-soft);
		margin-bottom: 1.5rem;
	}

	nav {
		display: flex;
		flex-wrap: wrap;
		gap: 0.35rem 1rem;
		font-size: 0.9rem;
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
