<script lang="ts">
	/* The app's ending for an answer, as opposed to its ending for a session. It lived inside
	 * /pray, so marking a prayer answered from the list (which is where a person is standing
	 * when they remember) wrote the record and redirected into a list instead. Same event,
	 * two registers, and the ceremonial one was on the path you are less likely to be on.
	 *
	 * Self-contained styles for the same reason the pray card names its own twilight: this
	 * panel keeps one ground in either theme, so it cannot lean on --ink/--linen/--gold. */
	let {
		title,
		note = '',
		date,
		onContinue
	}: { title: string; note?: string; date: string; onContinue: () => void } = $props();

	const shown = $derived(
		new Date(date + 'T12:00:00').toLocaleDateString('en-GB', {
			day: 'numeric',
			month: 'long',
			year: 'numeric'
		})
	);
</script>

<div class="answered-panel" role="status">
	<p class="rubric-light">Answered · {shown}</p>
	<h1>{title}</h1>
	{#if note}<p class="note">{note}</p>{/if}
	<hr class="gold-rule" />
	<button onclick={onContinue}>Continue</button>
</div>

<style>
	.answered-panel {
		--twilight-ink: #232946;
		--twilight-linen: #f6f4ee;
		--twilight-gold: #d4a049;
		--twilight-linen-soft: #f6f4eecc;
		--twilight-shadow: #23294640;
		--twilight-gold-border: #d4a04966;

		background: var(--twilight-ink);
		color: var(--twilight-linen);
		border-radius: 10px;
		padding: 2.25rem 1.75rem;
		min-height: 22rem;
		display: flex;
		flex-direction: column;
		justify-content: center;
		box-shadow: 0 8px 32px var(--twilight-shadow);
	}

	/* the global ring resolves to --gold-text, the darkened light-theme gold, which all but
	 * vanishes against twilight; the brighter gold measures 6.04:1 here */
	.answered-panel button:focus-visible {
		outline: 2px solid var(--twilight-gold);
		outline-offset: 1px;
	}

	.rubric-light {
		font-size: 0.72rem;
		font-weight: 600;
		letter-spacing: 0.14em;
		text-transform: uppercase;
		color: var(--twilight-gold);
		margin: 0 0 1rem;
	}

	h1 {
		font-family: var(--display);
		font-weight: 500;
		font-style: italic;
		font-size: 1.75rem;
		margin: 0 0 0.75rem;
	}

	.note {
		font-family: var(--display);
		font-weight: 380;
		font-size: 1.15rem;
		line-height: 1.7;
		white-space: pre-wrap;
		color: var(--twilight-linen-soft);
		margin: 0.25rem 0 0;
	}

	.gold-rule {
		border: 0;
		border-top: 1px solid var(--twilight-gold-border);
		margin: 1.5rem 0 1rem;
		width: 100%;
	}

	button {
		align-self: start;
		background: var(--twilight-linen);
		color: var(--twilight-ink);
	}
</style>
