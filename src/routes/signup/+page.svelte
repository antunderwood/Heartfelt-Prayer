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
			<p class="rubric">Create account</p>
			<h1 class="wordmark">Heartfelt</h1>
			<p class="muted">
				Your prayers are encrypted on your device before they are stored. Nobody else, including
				whoever runs this app, can read them.
			</p>
			<label for="email">Email</label>
			<input id="email" type="email" bind:value={email} autocomplete="email" required />
			<label for="password">Password</label>
			<input id="password" type="password" bind:value={password} autocomplete="new-password" required />
			<label for="confirm">Confirm password</label>
			<input id="confirm" type="password" bind:value={confirm} autocomplete="new-password" required />
			<label class="check">
				<input type="checkbox" bind:checked={keepUnlocked} />
				Keep me unlocked on this device
			</label>
			{#if error}<p class="error">{error}</p>{/if}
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
		gap: 1rem;
	}

	.actions a {
		font-size: 0.85rem;
		color: var(--ink-soft);
	}

	.phrase {
		columns: 3;
		gap: 1.5rem;
		font-family: var(--display);
		font-size: 1.1rem;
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
