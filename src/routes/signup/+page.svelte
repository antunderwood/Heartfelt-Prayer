<script lang="ts">
	import { goto } from '$app/navigation';
	import { MIN_PASSWORD_LENGTH, signup } from '$lib/stores';

	let email = $state('');
	let password = $state('');
	let confirm = $state('');
	let keepUnlocked = $state(true);
	let busy = $state(false);
	let error = $state('');
	let phrase = $state('');
	let confirmed = $state(false);

	async function handleSubmit(e: SubmitEvent) {
		e.preventDefault();
		error = '';
		if (password.length < MIN_PASSWORD_LENGTH) {
			error = `Use at least ${MIN_PASSWORD_LENGTH} characters. Your password protects your prayers themselves, not just your account.`;
			return;
		}
		if (password !== confirm) {
			error = 'Passwords do not match.';
			return;
		}
		busy = true;
		try {
			phrase = await signup(email, password, keepUnlocked);
		} catch (e) {
			error = e instanceof Error ? e.message : 'Something went wrong.';
		} finally {
			busy = false;
		}
	}
</script>

<svelte:head><title>Create account — Heartfelt</title></svelte:head>

<div class="centred">
	{#if !phrase}
		<form class="card panel" onsubmit={handleSubmit}>
			<!-- rubric = where you are, headline = what to do, as on the locked screen -->
			<p class="rubric">Heartfelt</p>
			<h1>Create account</h1>
			<p class="muted">
				Your prayers are encrypted on your device before they are stored. Nobody else, including
				whoever runs this app, can read them.
			</p>
			<label for="email">Email</label>
			<input id="email" type="email" bind:value={email} autocomplete="email" required />
			<label for="password">Password</label>
			<input
				id="password"
				type="password"
				bind:value={password}
				autocomplete="new-password"
				required
				aria-invalid={!!error}
				aria-describedby={error ? 'signup-error' : undefined}
			/>
			<label for="confirm">Confirm password</label>
			<input
				id="confirm"
				type="password"
				bind:value={confirm}
				autocomplete="new-password"
				required
				aria-invalid={!!error}
				aria-describedby={error ? 'signup-error' : undefined}
			/>
			<label class="check">
				<input type="checkbox" bind:checked={keepUnlocked} />
				Keep me unlocked on this device
			</label>
			{#if error}<p id="signup-error" class="error" role="alert">{error}</p>{/if}
			<div class="actions">
				<button type="submit" disabled={busy}>{busy ? 'Creating…' : 'Create account'}</button>
				<a href="/login">I already have an account</a>
			</div>
		</form>
	{:else}
		<div class="card panel">
			<p class="rubric">Recovery phrase</p>
			<h1>Write these twelve words down</h1>
			<p>
				If you ever forget your password, this phrase is the <strong>only</strong> way back into
				your prayers. It is shown once and never stored. Keep it somewhere safe, on paper.
			</p>
			<ol class="phrase">
				{#each phrase.split(' ') as word}
					<li>{word}</li>
				{/each}
			</ol>
			<p class="muted">
				Lose both your password and this phrase, and your prayers are gone for good. That is the
				price of nobody else being able to read them.
			</p>
			<label class="check">
				<input type="checkbox" bind:checked={confirmed} />
				I have written my recovery phrase down and put it somewhere safe
			</label>
			<div class="actions">
				<button disabled={!confirmed} onclick={() => goto('/')}>Continue to my prayers</button>
			</div>
		</div>
	{/if}
</div>

<style>
	.centred {
		min-height: 100dvh;
		display: grid;
		place-items: center;
		padding: 1rem;
	}

	.panel {
		width: min(28rem, 100%);
		padding: 1.5rem;
	}

	/* both views: the phrase screen's headline had no declared size either */
	h1 {
		font-size: 1.6rem;
	}

	.check {
		display: flex;
		gap: 0.5rem;
		align-items: baseline;
		/* 44px: on this page the checkbox gates the only route past the recovery phrase */
		min-height: 2.75rem;
		margin-top: 1rem;
		font-weight: 500;
		color: var(--ink);
	}

	.check input {
		width: auto;
	}

	/* this row wraps even at 390px ("Create account" plus "I already have an account" needs
	 * more than the card's 310px), which is why it must be allowed to */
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

	.phrase {
		columns: 3;
		gap: 1.5rem;
		font-family: var(--display);
		font-size: 1.05rem;
		padding-left: 1.5rem;
		margin: 1rem 0;
	}

	.phrase li {
		break-inside: avoid;
		margin-bottom: 0.2rem;
	}

	@media (max-width: 480px) {
		.phrase {
			columns: 2;
		}
	}
</style>
