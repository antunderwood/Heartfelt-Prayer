<script lang="ts">
	import { onMount } from 'svelte';
	import { api } from '$lib/api';
	import { prayers, sets } from '$lib/stores';
	import { getEnabledSections, isSectionEnabled, SECTION_ORDER, sectionLabel } from '$lib/prefs';

	interface Reading {
		type: string;
		office: string;
		citation: string;
		verses: { v: string; t: string }[];
	}

	let readings = $state<Reading[] | null>(null);
	let loading = $state(true);
	let openType = $state<string | null>(null);
	let prefs = $state<Record<string, boolean>>({});

	onMount(async () => {
		prefs = getEnabledSections();
		try {
			const today = new Date().toISOString().slice(0, 10);
			readings = (await api<{ readings: Reading[] | null }>('GET', `/api/reading?date=${today}`)).readings;
		} catch {
			readings = null; // the reading is a grace note, never an error state
		} finally {
			loading = false;
		}
	});

	const visibleReadings = $derived(
		(readings ?? [])
			.filter((r) => isSectionEnabled(prefs, r.type))
			.sort((a, b) => (SECTION_ORDER.get(a.type) ?? 99) - (SECTION_ORDER.get(b.type) ?? 99))
	);

	// concertina: exactly one section open at a time
	$effect(() => {
		if (openType === null && visibleReadings.length > 0) openType = visibleReadings[0].type;
	});

	function toggle(type: string, e: Event) {
		e.preventDefault();
		openType = openType === type ? null : type;
	}

	const activePrayers = $derived($prayers.filter((p) => !p.archived && p.answeredAt === null));

	const today = new Intl.DateTimeFormat(undefined, {
		weekday: 'long',
		day: 'numeric',
		month: 'long'
	}).format(new Date());
</script>

<svelte:head><title>Today — Heartfelt</title></svelte:head>

<p class="rubric">{today}</p>
<h1>Read, then pray</h1>

{#if loading}
	<div class="card empty"><p class="muted">Fetching today's reading…</p></div>
{:else if visibleReadings.length > 0}
	<section class="card lectionary">
		<p class="rubric">Today's reading</p>
		{#each visibleReadings as r (r.type + r.citation)}
			<details open={openType === r.type}>
				<summary onclick={(e) => toggle(r.type, e)}>
					<span class="citation">{r.citation}</span>
					<span class="reading-type">{sectionLabel(r.type)}</span>
				</summary>
				<div class="passage">
					{#each r.verses as verse, vi (verse.v)}
						<span class="verse"
							>{#if vi > 0}<sup>{verse.v}</sup>{/if}{verse.t}
						</span>
					{/each}
				</div>
			</details>
		{/each}
	</section>
{:else if readings === null}
	<div class="card empty">
		<p class="muted">No reading today (the lectionary service is unreachable). Prayer waits all the same.</p>
	</div>
{:else}
	<div class="card empty">
		<p class="muted">All reading sections are switched off. Turn them back on in Settings.</p>
	</div>
{/if}

<section class="card pray-cta">
	<p class="rubric">Then pray</p>
	{#if activePrayers.length === 0}
		<p class="muted">No prayers yet. Add the first thing on your heart, then return here each day.</p>
		<div class="btns">
			<a class="btn" href="/prayers">Add a prayer</a>
		</div>
	{:else}
		<p class="muted">{activePrayers.length} {activePrayers.length === 1 ? 'prayer' : 'prayers'} waiting.</p>
		<div class="btns">
			<a class="btn" href="/pray?all=1">Pray through them</a>
			<a class="btn quiet-link" href="/pray?all=1&shuffle=1">Shuffled</a>
			{#if $sets.length > 0}
				<a class="btn quiet-link" href="/pray">Choose a set…</a>
			{/if}
		</div>
	{/if}
</section>

<p class="manage-link muted">
	Looking after your list? <a href="/prayers">Add, edit and organise prayers</a>.
</p>

<style>
	h1 {
		font-size: 1.6rem;
		margin-bottom: 1.25rem;
	}

	.lectionary details {
		border-top: 1px solid var(--linen-deep);
	}

	.lectionary details:first-of-type {
		border-top: none;
	}

	.lectionary summary {
		cursor: pointer;
		padding: 0.5rem 0;
		display: flex;
		justify-content: space-between;
		align-items: baseline;
		gap: 0.75rem;
		flex-wrap: wrap;
		list-style: none;
	}

	.lectionary summary::-webkit-details-marker {
		display: none;
	}

	.citation {
		font-family: var(--display);
		font-size: 1.05rem;
		font-weight: 550;
	}

	.reading-type {
		font-size: 0.72rem;
		letter-spacing: 0.1em;
		text-transform: uppercase;
		color: var(--ink-soft);
	}

	.passage {
		font-family: var(--display);
		font-weight: 400;
		font-size: 1.05rem;
		line-height: 1.75;
		padding: 0.25rem 0 1rem;
	}

	.passage sup {
		color: var(--gold);
		font-size: 0.65em;
		margin-right: 0.25em;
		font-family: var(--ui);
	}

	.passage::first-letter {
		font-size: 2.6em;
		float: left;
		line-height: 0.85;
		padding: 0.05em 0.08em 0 0;
		color: var(--gold);
		font-weight: 550;
	}

	.pray-cta {
		margin-top: 1.25rem;
	}

	.btns {
		display: flex;
		gap: 0.5rem;
		flex-wrap: wrap;
		margin-top: 0.75rem;
	}

	.btn {
		display: inline-block;
		font-weight: 550;
		padding: 0.5rem 1rem;
		border-radius: var(--radius);
		background: var(--ink);
		color: var(--linen);
		text-decoration: none;
	}

	@media (prefers-color-scheme: dark) {
		.btn {
			background: var(--gold);
			color: #1b2035;
		}
	}

	.quiet-link {
		background: transparent;
		color: var(--ink-soft);
		border: 1px solid var(--linen-deep);
	}

	.manage-link {
		margin-top: 1.5rem;
		text-align: center;
		font-size: 0.85rem;
	}

	.manage-link a {
		color: var(--ink-soft);
	}

	.empty {
		text-align: center;
		padding: 1.5rem 1rem;
	}
</style>
