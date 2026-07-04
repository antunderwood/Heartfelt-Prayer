<script lang="ts">
	import { page } from '$app/state';
	import { goto } from '$app/navigation';
	import { offline, prayers, updatePrayer, type Prayer } from '$lib/stores';

	let note = $state('');
	let answeredDate = $state(new Date().toISOString().slice(0, 10));

	const marking = $derived.by(() => {
		const id = page.url.searchParams.get('mark');
		return id ? $prayers.find((p) => p.id === id && p.answeredAt === null) : undefined;
	});

	const answered = $derived(
		[...$prayers.filter((p) => p.answeredAt !== null)].sort((a, b) => (b.answeredAt ?? 0) - (a.answeredAt ?? 0))
	);

	async function confirmAnswer(p: Prayer) {
		await updatePrayer(p.id, {
			content: { ...p.content, answeredNote: note.trim() || null },
			answeredAt: new Date(answeredDate + 'T12:00:00').getTime()
		});
		note = '';
		goto('/answered');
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

{#if marking}
	<div class="card">
		<p class="rubric">Mark answered</p>
		<h2>{marking.content.title}</h2>
		{#if marking.content.body}<p class="muted body">{marking.content.body}</p>{/if}
		<label for="note">How was it answered? (optional)</label>
		<textarea id="note" bind:value={note} maxlength="2000"></textarea>
		<label for="date">When</label>
		<input id="date" type="date" bind:value={answeredDate} />
		<div class="actions">
			<button onclick={() => marking && confirmAnswer(marking)} disabled={$offline}>Mark answered</button>
			<button class="quiet" onclick={() => goto('/')}>Cancel</button>
		</div>
	</div>
{:else}
	<p class="rubric">Answered prayers</p>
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
				<li class="card">
					<p class="date">{fmt.format(new Date(p.answeredAt!))}</p>
					<h3>{p.content.title}</h3>
					{#if p.content.body}<p class="muted body">{p.content.body}</p>{/if}
					{#if p.content.answeredNote}
						<blockquote>{p.content.answeredNote}</blockquote>
					{/if}
					<div class="row-actions">
						<button class="icon" onclick={() => unmark(p)} disabled={$offline}>Not answered after all</button>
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
		gap: 0.75rem;
	}

	.date {
		font-size: 0.75rem;
		letter-spacing: 0.08em;
		text-transform: uppercase;
		color: var(--gold);
		margin: 0 0 0.25rem;
	}

	h3 {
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
		font-size: 0.8rem;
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
