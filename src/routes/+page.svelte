<script lang="ts">
	import {
		TAG_COLORS,
		addPrayer,
		addSet,
		addTag,
		deletePrayer,
		deleteSet,
		deleteTag,
		offline,
		prayers,
		reorderPrayers,
		sets,
		tags,
		updatePrayer,
		updateSet,
		type Prayer,
		type PrayerContent
	} from '$lib/stores';
	import { onMount } from 'svelte';
	import { api } from '$lib/api';

	interface Reading {
		type: string;
		office: string;
		citation: string;
		verses: { v: string; t: string }[];
	}

	let readings = $state<Reading[] | null>(null);

	onMount(async () => {
		try {
			const today = new Date().toISOString().slice(0, 10);
			readings = (await api<{ readings: Reading[] | null }>('GET', `/api/reading?date=${today}`)).readings;
		} catch {
			readings = null; // the reading is a grace note, never an error state
		}
	});

	function readingLabel(type: string): string {
		return type.replace(/_/g, ' ').replace(/\b\w/g, (c) => c.toUpperCase());
	}

	// view state
	let filterTagId = $state<string | null>(null);
	let activeSetId = $state<string | null>(null);
	let showArchived = $state(false);

	// add/edit form state
	let editingId = $state<string | null>(null); // 'new' for the add form
	let formTitle = $state('');
	let formBody = $state('');
	let formTagIds = $state<string[]>([]);
	let newTagName = $state('');
	let newTagColor = $state(TAG_COLORS[0]);
	let formError = $state('');

	// set management
	let newSetName = $state('');
	let addToSetId = $state('');

	const activeSet = $derived($sets.find((s) => s.id === activeSetId) ?? null);

	const visible = $derived.by(() => {
		let list = $prayers.filter((p) => p.archived === showArchived && p.answeredAt === null);
		if (activeSet) {
			const order = new Map(activeSet.prayerIds.map((id, i) => [id, i]));
			list = list.filter((p) => order.has(p.id)).sort((a, b) => order.get(a.id)! - order.get(b.id)!);
		}
		if (filterTagId) list = list.filter((p) => p.tagIds.includes(filterTagId!));
		return list;
	});

	const notInActiveSet = $derived(
		activeSet
			? $prayers.filter((p) => !p.archived && p.answeredAt === null && !activeSet.prayerIds.includes(p.id))
			: []
	);

	function tagById(id: string) {
		return $tags.find((t) => t.id === id);
	}

	function startAdd() {
		editingId = 'new';
		formTitle = '';
		formBody = '';
		formTagIds = filterTagId ? [filterTagId] : [];
		formError = '';
	}

	function startEdit(p: Prayer) {
		editingId = p.id;
		formTitle = p.content.title;
		formBody = p.content.body;
		formTagIds = [...p.tagIds];
		formError = '';
	}

	function toggleFormTag(id: string) {
		formTagIds = formTagIds.includes(id) ? formTagIds.filter((t) => t !== id) : [...formTagIds, id];
	}

	async function createTagInline() {
		if (!newTagName.trim()) return;
		try {
			const id = await addTag(newTagName.trim(), newTagColor);
			formTagIds = [...formTagIds, id];
			newTagName = '';
		} catch {
			formError = 'Could not save the new tag.';
		}
	}

	async function saveForm(e: SubmitEvent) {
		e.preventDefault();
		formError = '';
		const content: PrayerContent = { title: formTitle.trim(), body: formBody.trim() };
		if (!content.title) {
			formError = 'Give the prayer a title.';
			return;
		}
		try {
			if (editingId === 'new') {
				await addPrayer(content, formTagIds);
				if (activeSet) {
					const newId = $prayers[$prayers.length - 1].id;
					await updateSet(activeSet.id, { prayerIds: [...activeSet.prayerIds, newId] });
				}
			} else if (editingId) {
				const existing = $prayers.find((p) => p.id === editingId);
				await updatePrayer(editingId, {
					content: { ...existing?.content, ...content },
					tagIds: formTagIds
				});
			}
			editingId = null;
		} catch {
			formError = 'Could not save. Check your connection and try again.';
		}
	}

	async function move(p: Prayer, dir: -1 | 1) {
		const ids = visible.map((v) => v.id);
		const i = ids.indexOf(p.id);
		const j = i + dir;
		if (j < 0 || j >= ids.length) return;
		[ids[i], ids[j]] = [ids[j], ids[i]];
		if (activeSet) {
			// reorder within the set, keeping hidden (archived/answered) members at the end
			const rest = activeSet.prayerIds.filter((id) => !ids.includes(id));
			await updateSet(activeSet.id, { prayerIds: [...ids, ...rest] });
		} else {
			// write the swapped ids back into the visible slots of the global order
			const global = $prayers.map((v) => v.id);
			const slots = global.map((id, idx) => (ids.includes(id) ? idx : -1)).filter((idx) => idx >= 0);
			const next = [...global];
			slots.forEach((slot, k) => (next[slot] = ids[k]));
			await reorderPrayers(next);
		}
	}

	async function removeFromSet(p: Prayer) {
		if (!activeSet) return;
		await updateSet(activeSet.id, { prayerIds: activeSet.prayerIds.filter((id) => id !== p.id) });
	}

	async function addPrayerToSet() {
		if (!activeSet || !addToSetId) return;
		await updateSet(activeSet.id, { prayerIds: [...activeSet.prayerIds, addToSetId] });
		addToSetId = '';
	}

	async function createSet(e: SubmitEvent) {
		e.preventDefault();
		if (!newSetName.trim()) return;
		activeSetId = await addSet(newSetName.trim());
		newSetName = '';
	}

	async function removeSet() {
		if (!activeSet) return;
		if (!confirm(`Delete the set "${activeSet.name}"? The prayers themselves are kept.`)) return;
		const id = activeSet.id;
		activeSetId = null;
		await deleteSet(id);
	}

	async function removeTag(id: string) {
		const t = tagById(id);
		if (!t || !confirm(`Delete the tag "${t.name}"?`)) return;
		if (filterTagId === id) filterTagId = null;
		await deleteTag(id);
	}

	async function remove(p: Prayer) {
		if (!confirm(`Delete "${p.content.title}" for good? Archiving keeps it instead.`)) return;
		await deletePrayer(p.id);
	}
</script>

<svelte:head><title>Prayers — Heartfelt</title></svelte:head>

{#if readings && readings.length > 0}
	<section class="card lectionary">
		<p class="rubric">Today's reading</p>
		{#each readings as r, i (r.citation + r.type)}
			<details open={i === 0}>
				<summary>
					<span class="citation">{r.citation}</span>
					<span class="reading-type">{readingLabel(r.type)}</span>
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
{/if}

<section>
	<p class="rubric">Prayer sets</p>
	<div class="chips">
		<button class="chip-btn" class:active={activeSetId === null} onclick={() => (activeSetId = null)}>
			All prayers
		</button>
		{#each $sets as s (s.id)}
			<button class="chip-btn" class:active={activeSetId === s.id} onclick={() => (activeSetId = activeSetId === s.id ? null : s.id)}>
				{s.name} <span class="count">{s.prayerIds.length}</span>
			</button>
		{/each}
		<form class="inline-add" onsubmit={createSet}>
			<input type="text" bind:value={newSetName} placeholder="New set…" disabled={$offline} />
		</form>
	</div>

	{#if activeSet}
		<div class="set-tools">
			{#if notInActiveSet.length > 0}
				<select bind:value={addToSetId} onchange={addPrayerToSet} disabled={$offline}>
					<option value="">Add a prayer to this set…</option>
					{#each notInActiveSet as p (p.id)}
						<option value={p.id}>{p.content.title}</option>
					{/each}
				</select>
			{/if}
			<button class="danger" onclick={removeSet} disabled={$offline}>Delete set</button>
		</div>
	{/if}
</section>

{#if $tags.length > 0}
	<section>
		<p class="rubric">Tags</p>
		<div class="chips">
			{#each $tags as t (t.id)}
				<button
					class="chip"
					class:dim={filterTagId !== null && filterTagId !== t.id}
					style="--tag: {t.color}"
					onclick={() => (filterTagId = filterTagId === t.id ? null : t.id)}
					oncontextmenu={(e) => {
						e.preventDefault();
						removeTag(t.id);
					}}
					title="Click to filter. Right-click to delete."
				>
					{t.name}
				</button>
			{/each}
		</div>
	</section>
{/if}

<section class="list-head">
	<p class="rubric">{showArchived ? 'Archived prayers' : activeSet ? activeSet.name : 'Prayers'}</p>
	<div class="list-actions">
		<button class="icon" onclick={() => (showArchived = !showArchived)}>
			{showArchived ? 'Back to current' : `Archived (${$prayers.filter((p) => p.archived && !p.answeredAt).length})`}
		</button>
		{#if !showArchived}
			<button onclick={startAdd} disabled={$offline}>Add prayer</button>
		{/if}
	</div>
</section>

{#if editingId === 'new'}
	{@render editor()}
{/if}

{#if visible.length === 0 && editingId !== 'new'}
	<div class="card empty">
		{#if showArchived}
			<p class="muted">Nothing archived{activeSet ? ' in this set' : ''}.</p>
		{:else}
			<p class="muted">
				{filterTagId || activeSet
					? 'No prayers here yet. Clear the filter or add one.'
					: 'No prayers yet. Add the first thing on your heart.'}
			</p>
		{/if}
	</div>
{/if}

<ul class="prayer-list">
	{#each visible as p, i (p.id)}
		<li class="card prayer">
			{#if editingId === p.id}
				{@render editor()}
			{:else}
				<div class="prayer-head">
					<h3>{p.content.title}</h3>
					<div class="order-btns">
						<button class="icon" onclick={() => move(p, -1)} disabled={i === 0 || $offline} aria-label="Move up">↑</button>
						<button class="icon" onclick={() => move(p, 1)} disabled={i === visible.length - 1 || $offline} aria-label="Move down">↓</button>
					</div>
				</div>
				{#if p.content.body}<p class="body">{p.content.body}</p>{/if}
				{#if p.tagIds.length > 0}
					<div class="chips">
						{#each p.tagIds as tid (tid)}
							{#if tagById(tid)}<span class="chip" style="--tag: {tagById(tid)!.color}">{tagById(tid)!.name}</span>{/if}
						{/each}
					</div>
				{/if}
				<div class="prayer-actions">
					<button class="icon" onclick={() => startEdit(p)} disabled={$offline}>Edit</button>
					<a class="icon-link" href="/answered?mark={p.id}">Mark answered</a>
					{#if activeSet}
						<button class="icon" onclick={() => removeFromSet(p)} disabled={$offline}>Remove from set</button>
					{/if}
					<button class="icon" onclick={() => updatePrayer(p.id, { archived: !p.archived })} disabled={$offline}>
						{p.archived ? 'Restore' : 'Archive'}
					</button>
					{#if p.archived}
						<button class="icon" onclick={() => remove(p)} disabled={$offline}>Delete</button>
					{/if}
				</div>
			{/if}
		</li>
	{/each}
</ul>

{#snippet editor()}
	<form class="card editor" onsubmit={saveForm}>
		<label for="p-title">Title</label>
		<input id="p-title" type="text" bind:value={formTitle} required maxlength="200" />
		<label for="p-body">Prayer</label>
		<textarea id="p-body" bind:value={formBody} maxlength="10000"></textarea>
		{#if $tags.length > 0}
			<p class="rubric" style="margin-top: 0.9rem">Tags</p>
			<div class="chips">
				{#each $tags as t (t.id)}
					<button
						type="button"
						class="chip"
						class:dim={!formTagIds.includes(t.id)}
						style="--tag: {t.color}"
						onclick={() => toggleFormTag(t.id)}
					>
						{t.name}
					</button>
				{/each}
			</div>
		{/if}
		<div class="new-tag">
			<input type="text" bind:value={newTagName} placeholder="New tag…" maxlength="50" />
			<div class="swatches" role="radiogroup" aria-label="Tag colour">
				{#each TAG_COLORS as c (c)}
					<button
						type="button"
						class="swatch"
						class:selected={newTagColor === c}
						style="background: {c}"
						onclick={() => (newTagColor = c)}
						aria-label="Colour {c}"
					></button>
				{/each}
			</div>
			<button type="button" class="quiet" onclick={createTagInline} disabled={!newTagName.trim()}>Add tag</button>
		</div>
		{#if formError}<p class="error">{formError}</p>{/if}
		<div class="editor-actions">
			<button type="submit">{editingId === 'new' ? 'Add prayer' : 'Save'}</button>
			<button type="button" class="quiet" onclick={() => (editingId = null)}>Cancel</button>
		</div>
	</form>
{/snippet}

<style>
	section {
		margin-bottom: 1.25rem;
	}

	.lectionary {
		margin-bottom: 1.75rem;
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

	.passage .verse sup {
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

	.chips {
		display: flex;
		flex-wrap: wrap;
		gap: 0.4rem;
		align-items: center;
	}

	button.chip {
		cursor: pointer;
	}

	.chip.dim {
		opacity: 0.45;
	}

	.chip-btn {
		background: transparent;
		color: var(--ink);
		border: 1px solid var(--linen-deep);
		border-radius: 999px;
		font-size: 0.8rem;
		padding: 0.15rem 0.7rem;
	}

	.chip-btn.active {
		border-color: var(--gold);
		background: color-mix(in srgb, var(--gold) 12%, transparent);
	}

	.count {
		color: var(--ink-soft);
		font-size: 0.7rem;
	}

	.inline-add input {
		width: 7.5rem;
		padding: 0.15rem 0.6rem;
		font-size: 0.8rem;
		border-radius: 999px;
	}

	.set-tools {
		display: flex;
		gap: 0.5rem;
		margin-top: 0.6rem;
		align-items: center;
	}

	.set-tools select {
		width: auto;
		flex: 1;
		font-size: 0.85rem;
	}

	.set-tools .danger {
		font-size: 0.8rem;
		padding: 0.3rem 0.7rem;
	}

	.list-head {
		display: flex;
		justify-content: space-between;
		align-items: baseline;
		margin-top: 2rem;
	}

	.list-actions {
		display: flex;
		gap: 0.5rem;
		align-items: baseline;
	}

	.prayer-list {
		list-style: none;
		padding: 0;
		margin: 0.75rem 0 0;
		display: grid;
		gap: 0.75rem;
	}

	.prayer-head {
		display: flex;
		justify-content: space-between;
		align-items: start;
		gap: 0.5rem;
	}

	.prayer-head h3 {
		font-size: 1.15rem;
		margin: 0;
	}

	.order-btns {
		display: flex;
		gap: 0.1rem;
		flex-shrink: 0;
	}

	.body {
		margin: 0.35rem 0 0.6rem;
		white-space: pre-wrap;
		color: var(--ink-soft);
		font-size: 0.95rem;
	}

	.prayer .chips {
		margin: 0.5rem 0;
	}

	.prayer-actions {
		display: flex;
		flex-wrap: wrap;
		gap: 0.25rem;
		margin-top: 0.5rem;
		border-top: 1px solid var(--linen-deep);
		padding-top: 0.5rem;
	}

	.prayer-actions .icon,
	.icon-link {
		font-size: 0.8rem;
	}

	.icon-link {
		color: var(--ink-soft);
		text-decoration: none;
		padding: 0.25rem 0.45rem;
	}

	.icon-link:hover {
		text-decoration: underline;
	}

	.editor {
		margin: 0.75rem 0;
	}

	.new-tag {
		display: flex;
		flex-wrap: wrap;
		gap: 0.5rem;
		align-items: center;
		margin-top: 0.6rem;
	}

	.new-tag input {
		width: 9rem;
		font-size: 0.85rem;
		padding: 0.3rem 0.6rem;
	}

	.new-tag .quiet {
		font-size: 0.8rem;
		padding: 0.3rem 0.7rem;
	}

	.swatches {
		display: flex;
		gap: 0.25rem;
	}

	.swatch {
		width: 1.15rem;
		height: 1.15rem;
		border-radius: 50%;
		border: 2px solid transparent;
		padding: 0;
	}

	.swatch.selected {
		border-color: var(--ink);
	}

	.editor-actions {
		display: flex;
		gap: 0.5rem;
		margin-top: 1rem;
	}

	.empty {
		text-align: center;
		padding: 2rem 1rem;
	}
</style>
