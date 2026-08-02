<script lang="ts">
	import { onMount } from 'svelte';
	import { api } from '$lib/api';
	import { prayers, readingPrefs } from '$lib/stores';
	import { SECTION_ORDER, dailyReadingMode, isSectionEnabled, sectionLabel } from '$lib/prefs';

	interface Verse {
		v: string;
		t: string;
	}

	interface Reading {
		type: string;
		office: string;
		citation: string;
		verses: Verse[];
	}

	interface VerseOfDay extends Reading {
		before: Verse[];
		after: Verse[];
	}

	const CONTEXT_STEP = 5;

	let readings = $state<Reading[] | null>(null);
	let verseOfDay = $state<VerseOfDay | null>(null);
	let loading = $state(true);
	let openType = $state<string | null>(null);
	let userInteracted = $state(false);
	let sectionEls: Record<string, HTMLDetailsElement> = {};
	let beforeCount = $state(0);
	let afterCount = $state(0);

	onMount(async () => {
		try {
			const today = new Date().toISOString().slice(0, 10);
			const res = await api<{ readings: Reading[] | null; verseOfDay: VerseOfDay | null }>(
				'GET',
				`/api/reading?date=${today}`
			);
			readings = res.readings;
			verseOfDay = res.verseOfDay;
		} catch {
			readings = null; // the reading is a grace note, never an error state
			verseOfDay = null;
		} finally {
			loading = false;
		}
	});

	// the fetched before/after context already covers the whole chapter, but none of it
	// shows by default — only the core verse does, until a button reveals CONTEXT_STEP
	// more at a time, closest to the core verse(s) first
	const visibleBefore = $derived(
		verseOfDay ? verseOfDay.before.slice(Math.max(0, verseOfDay.before.length - beforeCount)) : []
	);
	const visibleAfter = $derived(verseOfDay ? verseOfDay.after.slice(0, afterCount) : []);
	const beforeRemaining = $derived(verseOfDay ? Math.max(0, verseOfDay.before.length - beforeCount) : 0);
	const afterRemaining = $derived(verseOfDay ? Math.max(0, verseOfDay.after.length - afterCount) : 0);

	const mode = $derived(dailyReadingMode($readingPrefs));
	const showVerse = $derived(mode === 'verse' || mode === 'both');
	const showFull = $derived(mode === 'full' || mode === 'both');

	const visibleReadings = $derived(
		(readings ?? [])
			.filter((r) => isSectionEnabled($readingPrefs, r.type))
			.sort((a, b) => (SECTION_ORDER.get(a.type) ?? 99) - (SECTION_ORDER.get(b.type) ?? 99))
	);

	// open the first section by default, but only until the user actually clicks one —
	// after that, closing the only open section should leave everything closed rather
	// than snapping back open (that snap-back is what made the top section un-closable:
	// closing it is setting openType to null, which this effect would otherwise treat
	// as "nothing open yet" and immediately re-select the very same section)
	$effect(() => {
		if (!userInteracted && openType === null && visibleReadings.length > 0) {
			openType = visibleReadings[0].type;
		}
	});

	// scroll the opened section's heading to the top, but only for a user-driven open
	$effect(() => {
		if (!userInteracted || openType === null) return;
		const el = sectionEls[openType];
		if (!el) return;
		const reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
		el.scrollIntoView({ behavior: reduceMotion ? 'auto' : 'smooth', block: 'start' });
	});

	function toggle(type: string, e: Event) {
		e.preventDefault();
		userInteracted = true;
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
{:else}
	{#if showVerse && verseOfDay}
		<section class="card verse-of-day">
			<p class="rubric">Verse of the day</p>
			<p class="votd-citation">{verseOfDay.citation}</p>

			{#if beforeRemaining > 0}
				<button class="votd-expand" onclick={() => (beforeCount += CONTEXT_STEP)}>
					↑ Show {Math.min(CONTEXT_STEP, beforeRemaining)} more before
				</button>
			{/if}
			{#if visibleBefore.length > 0}
				<p class="votd-context">
					{#each visibleBefore as v (v.v)}{@render verse(v)}{/each}
				</p>
			{/if}

			<p class="votd-text">
				{#each verseOfDay.verses as v (v.v)}{@render verse(v)}{/each}
			</p>

			{#if visibleAfter.length > 0}
				<p class="votd-context">
					{#each visibleAfter as v (v.v)}{@render verse(v)}{/each}
				</p>
			{/if}
			{#if afterRemaining > 0}
				<button class="votd-expand" onclick={() => (afterCount += CONTEXT_STEP)}>
					↓ Show {Math.min(CONTEXT_STEP, afterRemaining)} more after
				</button>
			{/if}
		</section>
	{/if}

	{#if showFull}
		{#if visibleReadings.length > 0}
			<section class="card lectionary">
				<p class="rubric">Today's reading</p>
				{#each visibleReadings as r (r.type + r.citation)}
					<details open={openType === r.type} bind:this={sectionEls[r.type]}>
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
	{/if}
{/if}

<hr class="hairline" />

<section class="card pray-cta">
	<p class="rubric">Then pray</p>
	{#if activePrayers.length === 0}
		<p class="muted">No prayers yet. Add the first thing on your heart, then return here each day.</p>
		<div class="btns">
			<!-- ?add=1 opens the form: this used to land on an empty list and leave the
			     first-timer to find the button themselves -->
			<a class="btn" href="/prayers?add=1">Add a prayer</a>
		</div>
	{:else}
		<p class="muted">{activePrayers.length} {activePrayers.length === 1 ? 'prayer' : 'prayers'} waiting.</p>
		<div class="btns">
			<a class="btn" href="/pray?all=1">Pray now</a>
			<a class="btn gold" href="/pray?all=1&shuffle=1">Pray now, shuffled</a>
			<a class="btn quiet" href="/pray">Choose prayers, a set, or a tag</a>
		</div>
	{/if}
</section>

<p class="manage-link muted">
	Looking after your list? <a href="/prayers">Add, edit and organise prayers</a>.
</p>

{#snippet verse(v: { v: string; t: string })}
	<span class="votd-verse"><sup>{v.v}</sup>{v.t}</span>
{/snippet}

<style>
	h1 {
		font-size: 1.6rem;
		margin-bottom: 0.6rem;
	}

	.verse-of-day {
		padding: 0.7rem 0.85rem;
		margin-bottom: 0.6rem;
	}

	.votd-citation {
		font-family: var(--display);
		font-size: 1.05rem;
		font-weight: 550;
		margin: 0 0 0.5rem;
	}

	/* Reading, as DESIGN.md assigns it: 1.7, not 1.6. The context verses are scripture too,
	 * so they take the same role in soft ink rather than a 0.95rem serif step that exists
	 * nowhere else in the app. */
	.votd-text {
		font-family: var(--display);
		font-size: 1.15rem;
		font-style: italic;
		line-height: 1.7;
		margin: 0;
	}

	.votd-context {
		font-family: var(--display);
		font-size: 1.15rem;
		font-weight: 380;
		line-height: 1.7;
		color: var(--ink-soft);
		margin: 0.4rem 0;
	}

	.votd-verse sup {
		color: var(--gold-text);
		font-size: 0.65em;
		margin-right: 0.25em;
		font-family: var(--ui);
	}

	.votd-expand {
		display: flex;
		align-items: center;
		min-height: 2.75rem;
		background: none;
		border: none;
		padding: 0.3rem 0;
		margin: 0;
		color: var(--gold-text);
		font-size: 0.85rem;
		font-weight: 600;
		cursor: pointer;
		text-align: left;
	}

	.votd-expand:hover {
		text-decoration: underline;
	}

	.lectionary {
		padding: 0.7rem 0.85rem;
	}

	.lectionary details {
		border-top: 1px solid var(--linen-deep);
	}

	.lectionary details:first-of-type {
		border-top: none;
	}

	.lectionary summary {
		cursor: pointer;
		min-height: 2.75rem;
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

	/* the passage is Reading, which is what DESIGN.md already claimed: weight 400 at the
	 * citation size was neither role */
	.passage {
		font-family: var(--display);
		font-weight: 380;
		font-size: 1.15rem;
		line-height: 1.7;
		padding: 0.25rem 0 1rem;
	}

	.passage sup {
		color: var(--gold-text);
		font-size: 0.65em;
		margin-right: 0.25em;
		font-family: var(--ui);
	}

	.passage::first-letter {
		font-size: 2.6em;
		float: left;
		line-height: 0.85;
		padding: 0.05em 0.08em 0 0;
		color: var(--gold-text);
		font-weight: 550;
	}

	.pray-cta {
		padding: 0.7rem 0.85rem;
		margin-top: 0;
	}

	.btns {
		display: flex;
		gap: 0.5rem;
		flex-wrap: wrap;
		margin-top: 0.75rem;
	}

	.btn {
		display: inline-flex;
		align-items: center;
		min-height: 2.75rem;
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
			color: var(--linen);
		}
	}

	/* :where() keeps this at .btn's own specificity so .quiet/.gold still win here,
	 * exactly as they already do against the @media rule above. */
	:global(:where(:root[data-theme='dark'])) .btn {
		background: var(--gold);
		color: var(--linen);
	}

	:global(:where(:root[data-theme='light'])) .btn {
		background: var(--ink);
		color: var(--linen);
	}

	/* Svelte scopes .btn to this file, so it outranks the shared, unscoped .quiet/.gold
	 * from app.css; restating each here at .btn's own (higher) specificity is how they win. */
	.btn:global(.quiet) {
		background: transparent;
		color: var(--ink-soft);
		border: 1px solid var(--field-border);
	}

	.btn:global(.gold) {
		background: color-mix(in srgb, var(--gold) 18%, transparent);
		color: var(--ink);
		border: 1px solid var(--gold-soft);
	}

	.hairline {
		margin: 0.75rem 0;
	}

	.manage-link {
		margin-top: 0.75rem;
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
