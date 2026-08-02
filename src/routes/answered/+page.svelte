<script lang="ts">
	import { page } from '$app/state';
	import { goto } from '$app/navigation';
	import AnsweredPanel from '$lib/AnsweredPanel.svelte';
	import { dataLoaded, prayers, updatePrayer, type Prayer } from '$lib/stores';

	let note = $state('');
	let answeredDate = $state(new Date().toISOString().slice(0, 10));
	/* An answer may follow years of asking, and on this path it used to be acknowledged by a
	 * redirect into a list. Same panel the pray session ends on, held until the person is
	 * ready to move on. */
	let acknowledged = $state<{ title: string; note: string; date: string } | null>(null);

	const markId = $derived(page.url.searchParams.get('mark'));
	const marking = $derived(markId ? $prayers.find((p) => p.id === markId && p.answeredAt === null) : undefined);
	// asked to mark something that is already answered, or no longer exists: say so rather
	// than silently showing the list as though nothing had been asked for
	const markMissing = $derived($dataLoaded && markId !== null && marking === undefined);

	const answered = $derived(
		[...$prayers.filter((p) => p.answeredAt !== null)].sort((a, b) => (b.answeredAt ?? 0) - (a.answeredAt ?? 0))
	);

	async function confirmAnswer(p: Prayer) {
		await updatePrayer(p.id, {
			content: { ...p.content, answeredNote: note.trim() || null },
			answeredAt: new Date(answeredDate + 'T12:00:00').getTime()
		});
		acknowledged = { title: p.content.title, note: note.trim(), date: answeredDate };
		note = '';
	}

	/* Drops ?mark= on the way out: the prayer is answered now, so leaving it in the URL would
	 * meet the person with "that prayer is already marked answered". */
	function continueAfterAnswer() {
		acknowledged = null;
		goto('/answered', { replaceState: true });
	}

	async function unmark(p: Prayer) {
		await updatePrayer(p.id, {
			content: { ...p.content, answeredNote: null },
			answeredAt: null
		});
	}

	const fmt = new Intl.DateTimeFormat(undefined, { day: 'numeric', month: 'long', year: 'numeric' });
</script>

<svelte:head><title>Answered — Heartfelt</title></svelte:head>

{#if acknowledged}
	<AnsweredPanel
		title={acknowledged.title}
		note={acknowledged.note}
		date={acknowledged.date}
		onContinue={continueAfterAnswer}
	/>
{:else if marking}
	<form class="card mark-form" onsubmit={(e) => { e.preventDefault(); if (marking) confirmAnswer(marking); }}>
		<p class="rubric">Mark as answered</p>
		<h1>{marking.content.title}</h1>
		{#if marking.content.body}<p class="muted body">{marking.content.body}</p>{/if}
		<label for="note">How was it answered? (optional)</label>
		<textarea id="note" bind:value={note} maxlength="2000"></textarea>
		<label for="date">When</label>
		<input id="date" type="date" bind:value={answeredDate} />
		<div class="actions">
			<button type="submit">Mark as answered</button>
			<!-- back to the list this was started from, not to Home -->
			<button type="button" class="quiet" onclick={() => goto('/prayers')}>Cancel</button>
		</div>
	</form>
{:else}
	<!-- this page had no h1 at all: its title was a rubric, so heading navigation landed
	     straight on the first prayer -->
	<p class="rubric">Your prayer book</p>
	<h1>Answered</h1>
	{#if markMissing}
		<p class="error">That prayer is already marked answered, or is no longer here.</p>
	{/if}
	{#if answered.length === 0}
		<div class="card empty">
			<p class="muted">
				Nothing here yet. When a prayer is answered, mark it and this page becomes a record of what
				has been given.
			</p>
		</div>
	{:else}
		<ul class="list">
			{#each answered as p (p.id)}
				<li class="list-row">
					<p class="date">{fmt.format(new Date(p.answeredAt!))}</p>
					<h2>{p.content.title}</h2>
					{#if p.content.body}<p class="muted body">{p.content.body}</p>{/if}
					{#if p.content.answeredNote}
						<blockquote>{p.content.answeredNote}</blockquote>
					{/if}
					<div class="row-actions">
						<button class="icon" onclick={() => unmark(p)}>Not answered after all</button>
					</div>
				</li>
			{/each}
		</ul>
	{/if}
{/if}

<style>
	.list {
		list-style: none;
		padding: 0;
		margin: 0.75rem 0 0;
		display: grid;
	}

	.date {
		font-size: 0.75rem;
		letter-spacing: 0.08em;
		text-transform: uppercase;
		color: var(--gold-text);
		margin: 0 0 0.25rem;
	}

	h1 {
		font-size: 1.6rem;
		margin-bottom: 0.6rem;
	}

	.mark-form {
		padding: 0.7rem 0.85rem;
	}

	.list h2 {
		font-size: 1.15rem;
		margin: 0 0 0.25rem;
	}

	.body {
		white-space: pre-wrap;
		margin: 0.25rem 0;
		font-size: 0.95rem;
	}

	blockquote {
		margin: 0.6rem 0 0;
		padding: 0.4rem 0.9rem;
		border-left: 2px solid var(--gold);
		font-family: var(--display);
		font-style: italic;
		font-size: 1.05rem;
	}

	.row-actions {
		margin-top: 0.6rem;
	}

	.row-actions .icon {
		font-size: 0.85rem;
	}

	.actions {
		display: flex;
		flex-wrap: wrap;
		gap: 0.5rem;
		margin-top: 1.25rem;
	}

	.empty {
		text-align: center;
		padding: 2rem 1rem;
	}
</style>
