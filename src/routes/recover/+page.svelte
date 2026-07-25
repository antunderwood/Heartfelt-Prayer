<script lang="ts">
	import { goto } from '$app/navigation';
	import { MIN_PASSWORD_LENGTH, recoverWithPhrase } from '$lib/stores';

	let email = $state('');
	let phrase = $state('');
	let newPw = $state('');
	let confirmPw = $state('');
	let keepUnlocked = $state(true);
	let error = $state('');
	let busy = $state(false);

	async function handleSubmit(e: SubmitEvent) {
		e.preventDefault();
		error = '';
		if (phrase.trim().split(/\s+/).length !== 12) {
			error = 'The recovery phrase is twelve words.';
			return;
		}
		if (newPw.length < MIN_PASSWORD_LENGTH) {
			error = `Use at least ${MIN_PASSWORD_LENGTH} characters for the new password.`;
			return;
		}
		if (newPw !== confirmPw) {
			error = 'Passwords do not match.';
			return;
		}
		busy = true;
		try {
			await recoverWithPhrase(email, phrase, newPw, keepUnlocked);
			goto('/');
		} catch {
			error = 'That email and recovery phrase do not match an account.';
		} finally {
			busy = false;
		}
	}
</script>

<svelte:head><title>Recover — Heartfelt</title></svelte:head>

<div class="centred">
	<form class="card panel" onsubmit={handleSubmit}>
		<!-- someone who has forgotten their password needs the page to say where they are;
		     it said the brand name at 32px instead -->
		<p class="rubric">Heartfelt</p>
		<h1>Recover account</h1>
		<p class="muted">
			Enter the twelve-word recovery phrase from when you signed up, and choose a new password.
			Without the phrase there is no way back in: your prayers are encrypted so that nobody, not
			even this app, can read or recover them.
		</p>
		<label for="email">Email</label>
		<input id="email" type="email" bind:value={email} autocomplete="email" required />
		<label for="phrase">Recovery phrase</label>
		<textarea
			id="phrase"
			bind:value={phrase}
			rows="3"
			placeholder="twelve words separated by spaces"
			required
			aria-invalid={!!error}
			aria-describedby={error ? 'recover-error' : undefined}
		></textarea>
		<label for="new-pw">New password</label>
		<input
			id="new-pw"
			type="password"
			bind:value={newPw}
			autocomplete="new-password"
			required
			aria-invalid={!!error}
			aria-describedby={error ? 'recover-error' : undefined}
		/>
		<label for="confirm-pw">Confirm new password</label>
		<input
			id="confirm-pw"
			type="password"
			bind:value={confirmPw}
			autocomplete="new-password"
			required
			aria-invalid={!!error}
			aria-describedby={error ? 'recover-error' : undefined}
		/>
		<label class="check">
			<input type="checkbox" bind:checked={keepUnlocked} />
			Keep me unlocked on this device
		</label>
		{#if error}<p id="recover-error" class="error" role="alert">{error}</p>{/if}
		<div class="actions">
			<button type="submit" disabled={busy}>{busy ? 'Recovering…' : 'Set new password'}</button>
			<a href="/login">Back to sign in</a>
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
		width: min(26rem, 100%);
		padding: 1.5rem;
	}

	h1 {
		font-size: 1.6rem;
	}

	.check {
		display: flex;
		gap: 0.5rem;
		align-items: baseline;
		min-height: 2.75rem;
		margin-top: 1rem;
		font-weight: 500;
		color: var(--ink);
	}

	.check input {
		width: auto;
	}

	/* see login: wraps at 320px so the link cannot spill past the card's padding */
	.actions {
		margin-top: 1.25rem;
		display: flex;
		flex-wrap: wrap;
		align-items: center;
		gap: 1rem;
	}

	.actions a {
		display: inline-flex;
		align-items: center;
		min-height: 2.75rem;
		font-size: 0.85rem;
		color: var(--ink-soft);
	}
</style>
