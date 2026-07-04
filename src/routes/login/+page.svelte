<script lang="ts">
	import { goto } from '$app/navigation';
	import { login } from '$lib/stores';

	let email = $state('');
	let password = $state('');
	let keepUnlocked = $state(true);
	let busy = $state(false);
	let error = $state('');

	async function handleSubmit(e: SubmitEvent) {
		e.preventDefault();
		busy = true;
		error = '';
		try {
			await login(email, password, keepUnlocked);
			goto('/');
		} catch {
			error = 'Email or password is not right.';
		} finally {
			busy = false;
		}
	}
</script>

<svelte:head><title>Sign in — Heartfelt</title></svelte:head>

<div class="centred">
	<form class="card panel" onsubmit={handleSubmit}>
		<p class="rubric">Sign in</p>
		<h1 class="wordmark">Heartfelt</h1>
		<label for="email">Email</label>
		<input id="email" type="email" bind:value={email} autocomplete="email" required />
		<label for="password">Password</label>
		<input id="password" type="password" bind:value={password} autocomplete="current-password" required />
		<label class="check">
			<input type="checkbox" bind:checked={keepUnlocked} />
			Keep me unlocked on this device
		</label>
		{#if error}<p class="error">{error}</p>{/if}
		<div class="actions">
			<button type="submit" disabled={busy}>{busy ? 'Signing in…' : 'Sign in'}</button>
			<span>
				<a href="/signup">Create account</a> · <a href="/recover">Forgot password</a>
			</span>
		</div>
	</form>
</div>

<style>
	.centred {
		min-height: 100dvh;
		display: grid;
		place-items: center;
		padding: 1rem;
	}

	.panel {
		width: min(24rem, 100%);
		padding: 1.5rem;
	}

	.wordmark {
		font-family: var(--display);
		font-style: italic;
		font-weight: 620;
	}

	.check {
		display: flex;
		gap: 0.5rem;
		align-items: baseline;
		margin-top: 1rem;
		font-weight: 500;
		color: var(--ink);
	}

	.check input {
		width: auto;
	}

	.actions {
		margin-top: 1.25rem;
		display: flex;
		align-items: center;
		justify-content: space-between;
		gap: 1rem;
	}

	.actions span,
	.actions a {
		font-size: 0.85rem;
		color: var(--ink-soft);
	}
</style>
