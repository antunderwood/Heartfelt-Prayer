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
		<!-- The rubric says where you are; the headline says what to do. This was the other way
		     round, and .wordmark set no font-size, so the brand name rendered at the UA default
		     2em: the largest type in the app, on the page with the least to say. -->
		<p class="rubric">Heartfelt</p>
		<h1>Sign in</h1>
		<label for="email">Email</label>
		<input
			id="email"
			type="email"
			bind:value={email}
			autocomplete="email"
			required
			aria-invalid={!!error}
			aria-describedby={error ? 'login-error' : undefined}
		/>
		<label for="password">Password</label>
		<input
			id="password"
			type="password"
			bind:value={password}
			autocomplete="current-password"
			required
			aria-invalid={!!error}
			aria-describedby={error ? 'login-error' : undefined}
		/>
		<label class="check">
			<input type="checkbox" bind:checked={keepUnlocked} />
			Keep me unlocked on this device
		</label>
		{#if error}<p id="login-error" class="error" role="alert">{error}</p>{/if}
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

	h1 {
		font-size: 1.6rem;
	}

	.check {
		display: flex;
		gap: 0.5rem;
		align-items: baseline;
		/* 44px, as in Settings. This is the same control deciding the same thing (whether
		 * the prayers need a password), and it was 24.8px on this page. */
		min-height: 2.75rem;
		margin-top: 1rem;
		font-weight: 500;
		color: var(--ink);
	}

	.check input {
		width: auto;
	}

	/* Measured, not assumed: at 320px this row needs 306px for the button, the gap and both
	 * links, inside a 240px card. It wraps to two lines there and stays on one at 390px and
	 * above. Without the wrap the links spilled past the card's padding on the narrowest
	 * phones. */
	.actions {
		margin-top: 1.25rem;
		display: flex;
		flex-wrap: wrap;
		align-items: center;
		justify-content: space-between;
		gap: 1rem;
	}

	/* the span stays a plain inline box: as a flex container it swallowed the spaces around
	 * its " · " separator, so the two links ran together */
	.actions span {
		font-size: 0.85rem;
		color: var(--ink-soft);
	}

	.actions a {
		display: inline-flex;
		align-items: center;
		min-height: 2.75rem;
		font-size: 0.85rem;
		color: var(--ink-soft);
	}
</style>
