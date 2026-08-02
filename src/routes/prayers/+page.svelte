<script lang="ts">
	import { page } from '$app/state';
	import ConfirmDialog, { type Ask } from '$lib/ConfirmDialog.svelte';
	import {
		TAG_COLORS,
		addPrayer,
		addSet,
		addTag,
		deletePrayer,
		deleteSet,
		deleteTag,
		prayers,
		reorderPrayers,
		sets,
		tags,
		updatePrayer,
		updateSet,
		updateTag,
		type Prayer,
		type PrayerContent
	} from '$lib/stores';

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

	const filterTag = $derived($tags.find((t) => t.id === filterTagId) ?? null);
	/* The three filters are independent, and the list heading only ever named one of them, so
	 * a set plus a tag plus archived read as "Archived prayers" with two invisible filters
	 * still suppressing rows. This states all of it in one line. */
	const activeFilters = $derived(
		[activeSet ? `in ${activeSet.name}` : null, filterTag ? `tagged ${filterTag.name}` : null].filter(
			(x) => x !== null
		)
	);

	function clearFilters() {
		activeSetId = null;
		filterTagId = null;
	}

	// arriving from "Add a prayer" elsewhere in the app: open the form, don't just land here
	let addHandled = false;
	$effect(() => {
		if (addHandled || page.url.searchParams.get('add') !== '1') return;
		addHandled = true;
		startAdd();
	});

	// drag-to-reorder: the DOM order never changes mid-drag, only lives as transforms
	// (translateY) on the dragged card and the cards it displaces — a stripped-down FLIP.
	// The real order is only committed once, on drop.
	let itemEls: Record<string, HTMLLIElement> = {};
	let draggingId = $state<string | null>(null);
	let dragFrom = -1;
	let dragTo = -1;
	let dragStartY = 0;
	let dragRects: { id: string; top: number; height: number }[] = [];
	let dragStep = 0; // card height + the list's row gap, i.e. how far a displaced card slides

	// announced, because a reorder is otherwise a purely visual event
	let moveNote = $state('');

	function tagById(id: string) {
		return $tags.find((t) => t.id === id);
	}

	function startAdd() {
		editingId = 'new';
		formTitle = '';
		formBody = '';
		formTagIds = []; // no tags preselected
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
			// not a connection problem: a lost connection queues the write instead of failing
			formError = 'Could not save that. Nothing was lost, so try again.';
		}
	}

	async function commitVisibleOrder(ids: string[]) {
		if (activeSet) {
			// reorder within the set, keeping hidden (archived/answered) members at the end
			const rest = activeSet.prayerIds.filter((id) => !ids.includes(id));
			await updateSet(activeSet.id, { prayerIds: [...ids, ...rest] });
		} else {
			// write the ids back into the visible slots of the global order
			const global = $prayers.map((v) => v.id);
			const slots = global.map((id, idx) => (ids.includes(id) ? idx : -1)).filter((idx) => idx >= 0);
			const next = [...global];
			slots.forEach((slot, k) => (next[slot] = ids[k]));
			await reorderPrayers(next);
		}
	}

	async function move(p: Prayer, dir: -1 | 1) {
		const ids = visible.map((v) => v.id);
		const i = ids.indexOf(p.id);
		const j = i + dir;
		if (j < 0 || j >= ids.length) return;
		[ids[i], ids[j]] = [ids[j], ids[i]];
		moveNote = `${p.content.title}, now ${j + 1} of ${ids.length}`;
		await commitVisibleOrder(ids);
	}

	/* Reordering used to be a pair of 22px arrow buttons 1.6px apart, which on a phone was a
	 * mis-tap generator for a silent, unconfirmed change. The handle is now the only reorder
	 * control: drag it with a pointer, or focus it and use the arrow keys. */
	function handleKey(e: KeyboardEvent, p: Prayer) {
		if (e.key !== 'ArrowUp' && e.key !== 'ArrowDown') return;
		e.preventDefault();
		move(p, e.key === 'ArrowUp' ? -1 : 1);
	}

	function startDrag(e: PointerEvent, id: string) {
		if (visible.length < 2) return;
		const ids = visible.map((v) => v.id);
		// a row removed since the last render leaves a null behind, and reading its rect threw
		if (ids.some((rid) => !itemEls[rid])) return;
		e.preventDefault();
		dragFrom = ids.indexOf(id);
		dragTo = dragFrom;
		dragStartY = e.clientY;
		dragRects = ids.map((rid) => {
			const rect = itemEls[rid].getBoundingClientRect();
			return { id: rid, top: rect.top, height: rect.height };
		});
		dragStep =
			dragRects.length > 1 ? dragRects[1].top - (dragRects[0].top + dragRects[0].height) + dragRects[dragFrom].height : 0;
		draggingId = id;
		const el = itemEls[id];
		el.style.transition = 'none';
		el.style.zIndex = '5';
		el.style.transform = 'scale(1.02)'; // the "lift", felt before any movement
		(e.currentTarget as HTMLElement).setPointerCapture(e.pointerId);
	}

	// the dragged card tracks the pointer directly via translateY; every other card
	// slides (with a CSS transition) into the gap the drag has opened so far.
	// Everything below is recomputed from scratch against the fixed drag-start rects
	// on every call, deliberately: no running/incremental state, so a drag that
	// overshoots and is corrected mid-gesture (or simply moves upward) still lands
	// exactly where the pointer currently is, in either direction.
	function onDragMove(e: PointerEvent) {
		if (!draggingId || dragFrom < 0) return;
		const offsetY = e.clientY - dragStartY;
		const dragged = dragRects[dragFrom];
		const draggedMid = dragged.top + dragged.height / 2 + offsetY;

		let to = 0;
		dragRects.forEach((r, j) => {
			if (j !== dragFrom && r.top + r.height / 2 < draggedMid) to++;
		});
		dragTo = to;

		itemEls[draggingId].style.transform = `translateY(${offsetY}px) scale(1.02)`;
		dragRects.forEach((r, j) => {
			if (j === dragFrom) return;
			const el = itemEls[r.id];
			if (!el) return;
			let shift = 0;
			if (j > dragFrom && draggedMid > r.top + r.height / 2) shift = -dragStep;
			else if (j < dragFrom && draggedMid < r.top + r.height / 2) shift = dragStep;
			el.style.transform = shift ? `translateY(${shift}px)` : '';
		});
	}

	async function endDrag() {
		if (!draggingId || dragFrom < 0) return;
		const ids = visible.map((v) => v.id);
		const [moved] = ids.splice(dragFrom, 1);
		ids.splice(dragTo, 0, moved);

		for (const r of dragRects) {
			const el = itemEls[r.id];
			if (!el) continue;
			el.style.transition = '';
			el.style.zIndex = '';
			el.style.transform = '';
		}
		draggingId = null;
		dragFrom = -1;
		dragTo = -1;
		dragRects = [];
		dragStep = 0;

		if (ids.join() !== visible.map((v) => v.id).join()) {
			moveNote = 'New order saved';
			await commitVisibleOrder(ids);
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

	// the dialog itself now lives in $lib/ConfirmDialog.svelte, shared with Settings
	let ask = $state<Ask | null>(null);

	function askRemoveSet() {
		if (!activeSet) return;
		const set = activeSet;
		ask = {
			heading: `Delete the set “${set.name}”?`,
			detail: 'The prayers themselves are kept.',
			confirmLabel: 'Delete set',
			run: async () => {
				activeSetId = null;
				await deleteSet(set.id);
			}
		};
	}

	function askRemoveTag(id: string) {
		const t = tagById(id);
		if (!t) return;
		ask = {
			heading: `Delete the tag “${t.name}”?`,
			detail: 'Prayers keep their other tags.',
			confirmLabel: 'Delete tag',
			run: async () => {
				if (filterTagId === id) filterTagId = null;
				await deleteTag(id);
			}
		};
	}

	function askRemovePrayer(p: Prayer) {
		ask = {
			heading: `Delete “${p.content.title}” for good?`,
			detail: 'Archiving keeps it instead. This cannot be undone.',
			confirmLabel: 'Delete for good',
			run: () => deletePrayer(p.id)
		};
	}

	// tag editing
	let editingTags = $state(false);
	let tagEdits = $state<Record<string, { name: string; color: string }>>({});

	function toggleTagEditor() {
		editingTags = !editingTags;
		if (editingTags) {
			tagEdits = Object.fromEntries($tags.map((t) => [t.id, { name: t.name, color: t.color }]));
		}
	}

	async function saveTag(id: string) {
		const edit = tagEdits[id];
		if (!edit || !edit.name.trim()) return;
		await updateTag(id, edit.name.trim(), edit.color);
	}
</script>

<svelte:head><title>Prayers — Heartfelt</title></svelte:head>

<section class="page-head">
	<div>
		<p class="rubric">Your prayer book</p>
		<h1>Prayers</h1>
	</div>
	{#if !showArchived}
		<button onclick={startAdd}>Add prayer</button>
	{/if}
</section>

{#if editingId === 'new'}
	{@render editor()}
{/if}

{#if $tags.length > 0}
	<section>
		<div class="rubric-row">
			<p class="rubric">Tags</p>
			<button class="icon" onclick={toggleTagEditor}>
				{editingTags ? 'Done' : 'Edit tags'}
			</button>
		</div>
		{#if editingTags}
			<ul class="tag-editor">
				{#each $tags as t (t.id)}
					{#if tagEdits[t.id]}
						<li>
							<input type="text" bind:value={tagEdits[t.id].name} maxlength="50" aria-label="Tag name" />
							{@render swatches(`colour-${t.id}`, tagEdits[t.id].color, (c) => (tagEdits[t.id].color = c))}
							<button
								class="quiet"
								onclick={() => saveTag(t.id)}
								disabled={!tagEdits[t.id].name.trim() ||
									(tagEdits[t.id].name.trim() === t.name && tagEdits[t.id].color === t.color)}
							>
								Save
							</button>
							<button class="danger" onclick={() => askRemoveTag(t.id)}>Delete</button>
						</li>
					{/if}
				{/each}
			</ul>
		{:else}
			<div class="chips">
				{#each $tags as t (t.id)}
					<!-- The class marks the *selected* chip, not the unselected ones. Marking the
					     others is what made a resting filter row look entirely switched on while
					     aria-pressed was false on every chip in it. -->
					<button
						class="chip"
						class:on={filterTagId === t.id}
						style="--tag: {t.color}"
						aria-pressed={filterTagId === t.id}
						onclick={() => (filterTagId = filterTagId === t.id ? null : t.id)}
					>
						{t.name}
					</button>
				{/each}
			</div>
		{/if}
	</section>
{/if}

<section class="list-head">
	<div>
		<p class="rubric">{showArchived ? 'Archived prayers' : 'Prayers'}</p>
		{#if activeFilters.length > 0}
			<p class="filter-note">
				Showing prayers {activeFilters.join(' and ')}.
				<button class="icon" onclick={clearFilters}>Clear</button>
			</p>
		{/if}
	</div>
	<div class="list-actions">
		<button class="icon" onclick={() => (showArchived = !showArchived)}>
			{showArchived ? 'Back to current' : `Archived (${$prayers.filter((p) => p.archived && !p.answeredAt).length})`}
		</button>
	</div>
</section>

<p class="sr-only" role="status">{moveNote}</p>

{#if visible.length === 0 && editingId !== 'new'}
	<div class="card empty">
		{#if showArchived}
			<p class="muted">Nothing archived{activeFilters.length > 0 ? ` ${activeFilters.join(' and ')}` : ''}.</p>
		{:else if activeFilters.length > 0}
			<p class="muted">No prayers {activeFilters.join(' and ')}.</p>
			<div class="empty-actions"><button class="quiet" onclick={clearFilters}>Clear filters</button></div>
		{:else}
			<p class="muted">No prayers yet. Add the first thing on your heart.</p>
			<div class="empty-actions"><button onclick={startAdd}>Add prayer</button></div>
		{/if}
	</div>
{/if}

<ul class="prayer-list" class:dragging-active={draggingId !== null}>
	{#each visible as p (p.id)}
		<li class="list-row prayer" class:dragging={draggingId === p.id} bind:this={itemEls[p.id]}>
			{#if editingId === p.id}
				{@render editor()}
			{:else}
				<div class="prayer-head">
					<button
						class="drag-handle"
						aria-label="Reorder {p.content.title}. Drag, or use the arrow keys."
						disabled={visible.length < 2}
						title={visible.length < 2 ? 'Nothing to reorder yet' : 'Drag, or use the arrow keys'}
						onpointerdown={(e) => startDrag(e, p.id)}
						onpointermove={onDragMove}
						onpointerup={endDrag}
						onpointercancel={endDrag}
						onkeydown={(e) => handleKey(e, p)}
					>
						<svg viewBox="0 0 16 16" width="14" height="14" aria-hidden="true" fill="currentColor">
							<circle cx="6" cy="3" r="1.3" /><circle cx="10" cy="3" r="1.3" />
							<circle cx="6" cy="8" r="1.3" /><circle cx="10" cy="8" r="1.3" />
							<circle cx="6" cy="13" r="1.3" /><circle cx="10" cy="13" r="1.3" />
						</svg>
					</button>
					<h2>{p.content.title}</h2>
				</div>
				<!-- five permanently visible verbs per row, one of them Delete, became one
				     control: the row is quiet until you ask it for something.
				     Sibling of .prayer-head, not nested in its flex row: the summary is
				     absolutely positioned over the header (anchored on .prayer below), and
				     the opened .prayer-actions is a normal full-width block, so it pushes the
				     body down instead of squeezing into a narrow flex cell and overlapping
				     the title, which is what it did before. -->
				<details class="row-more">
					<summary aria-label="Actions for {p.content.title}">
						<svg viewBox="0 0 16 16" width="16" height="16" aria-hidden="true" fill="currentColor">
							<circle cx="3" cy="8" r="1.4" /><circle cx="8" cy="8" r="1.4" /><circle cx="13" cy="8" r="1.4" />
						</svg>
					</summary>
					<div class="prayer-actions">
						<button class="icon" onclick={() => startEdit(p)}>Edit</button>
						<a class="icon" href="/answered?mark={p.id}">Mark as answered</a>
						{#if activeSet}
							<button class="icon" onclick={() => removeFromSet(p)}>Remove from set</button>
						{/if}
						<button class="icon" onclick={() => updatePrayer(p.id, { archived: !p.archived })}>
							{p.archived ? 'Restore' : 'Archive'}
						</button>
						{#if p.archived}
							<button class="danger" onclick={() => askRemovePrayer(p)}>Delete</button>
						{/if}
					</div>
				</details>
				{#if p.content.body}<p class="body">{p.content.body}</p>{/if}
				{#if p.tagIds.length > 0}
					<div class="chips">
						{#each p.tagIds as tid (tid)}
							{#if tagById(tid)}<span class="chip" style="--tag: {tagById(tid)!.color}">{tagById(tid)!.name}</span>{/if}
						{/each}
					</div>
				{/if}
			{/if}
		</li>
	{/each}
</ul>

<!-- Sets are a way of arranging prayers, so they sit after them rather than above them, and
     they do not exist at all until there is something to arrange. -->
{#if $prayers.length > 0}
	<section class="sets">
		<p class="rubric">Prayer sets</p>
		<div class="chips">
			<button
				class="chip-btn"
				class:active={activeSetId === null}
				aria-pressed={activeSetId === null}
				onclick={() => (activeSetId = null)}
			>
				All prayers
			</button>
			{#each $sets as s (s.id)}
				<button
					class="chip-btn"
					class:active={activeSetId === s.id}
					aria-pressed={activeSetId === s.id}
					onclick={() => (activeSetId = activeSetId === s.id ? null : s.id)}
				>
					{s.name} <span class="count">{s.prayerIds.length}</span>
				</button>
			{/each}
		</div>

		<form class="inline-add" onsubmit={createSet}>
			<label for="new-set">New set</label>
			<div class="inline-add-row">
				<input id="new-set" type="text" bind:value={newSetName} maxlength="50" />
				<!-- the only way to submit this used to be the Enter key, on an unlabelled field -->
				<button class="quiet" type="submit" disabled={!newSetName.trim()}>Create</button>
			</div>
		</form>

		{#if activeSet}
			<div class="set-tools">
				{#if notInActiveSet.length > 0}
					<select bind:value={addToSetId} onchange={addPrayerToSet} aria-label="Add a prayer to this set">
						<option value="">Add a prayer to this set…</option>
						{#each notInActiveSet as p (p.id)}
							<option value={p.id}>{p.content.title}</option>
						{/each}
					</select>
				{/if}
				<button class="danger" onclick={askRemoveSet}>Delete set</button>
			</div>
		{/if}
	</section>
{/if}

<ConfirmDialog bind:ask />

{#snippet swatches(name: string, selected: string, pick: (c: string) => void)}
	<!-- Ten colours were ten 18px targets inside a div with role="radiogroup" whose children
	     were plain buttons with no aria-checked, so the chosen colour could not be determined
	     without sight, and its name was read out as a hex code. Real radios carry the state
	     and the arrow-key handling; the disclosure keeps it to one control until wanted. -->
	<details class="colour-picker">
		<summary>
			<span class="swatch-preview" style="background: {selected}"></span>
			{TAG_NAMES[selected] ?? 'Colour'}
		</summary>
		<fieldset class="swatch-set">
			<legend class="sr-only">Tag colour</legend>
			{#each TAG_COLORS as c (c)}
				<label class="swatch">
					<input type="radio" {name} value={c} checked={selected === c} onchange={() => pick(c)} />
					<span class="disc" style="background: {c}"></span>
					<span class="sr-only">{TAG_NAMES[c] ?? c}</span>
				</label>
			{/each}
		</fieldset>
	</details>
{/snippet}

{#snippet editor()}
	<form class="card editor" onsubmit={saveForm}>
		<label for="p-title">Title</label>
		<input
			id="p-title"
			type="text"
			bind:value={formTitle}
			required
			maxlength="200"
			aria-invalid={!!formError}
			aria-describedby={formError ? 'form-error' : undefined}
		/>
		<label for="p-body">Prayer</label>
		<textarea id="p-body" bind:value={formBody} maxlength="10000"></textarea>
		{#if $tags.length > 0}
			<p class="rubric" style="margin-top: 0.9rem">Tags</p>
			<div class="chips">
				{#each $tags as t (t.id)}
					<button
						type="button"
						class="chip"
						class:on={formTagIds.includes(t.id)}
						style="--tag: {t.color}"
						aria-pressed={formTagIds.includes(t.id)}
						onclick={() => toggleFormTag(t.id)}
					>
						{t.name}
					</button>
				{/each}
			</div>
		{/if}
		<div class="new-tag">
			<label class="sr-only" for="new-tag-name">New tag</label>
			<input id="new-tag-name" type="text" bind:value={newTagName} placeholder="New tag…" maxlength="50" />
			{@render swatches('colour-new', newTagColor, (c) => (newTagColor = c))}
			<button type="button" class="quiet" onclick={createTagInline} disabled={!newTagName.trim()}>Add tag</button>
		</div>
		{#if formError}<p id="form-error" class="error" role="alert">{formError}</p>{/if}
		<div class="editor-actions">
			<button type="submit">{editingId === 'new' ? 'Add prayer' : 'Save'}</button>
			<button type="button" class="quiet" onclick={() => (editingId = null)}>Cancel</button>
		</div>
	</form>
{/snippet}

<script lang="ts" module>
	/* Spoken names for the palette: the swatch label used to be the raw hex, which a screen
	 * reader reads out as "Colour hash a six four b four three c". */
	const TAG_NAMES: Record<string, string> = {
		'#a64b3c': 'Clay',
		'#b8862d': 'Old gold',
		'#6b7a3a': 'Olive',
		'#3e6b4f': 'Pine',
		'#33707a': 'Teal',
		'#4a6285': 'Slate',
		'#5f4b8b': 'Violet',
		'#7a3e66': 'Plum',
		'#a34a5f': 'Rose',
		'#6e675c': 'Stone'
	};
</script>

<style>
	section {
		margin-bottom: 1.25rem;
	}

	.page-head {
		display: flex;
		justify-content: space-between;
		align-items: end;
		gap: 0.75rem;
		flex-wrap: wrap;
		margin-bottom: 1.5rem;
	}

	.page-head h1 {
		font-size: 1.6rem;
		margin: 0;
	}

	.page-head .rubric {
		margin-bottom: 0.1rem;
	}

	.rubric-row {
		display: flex;
		align-items: baseline;
		justify-content: space-between;
		gap: 0.5rem;
	}

	.tag-editor {
		list-style: none;
		padding: 0;
		margin: 0.25rem 0 0;
		display: grid;
		/* the list rhythm, as everywhere else */
		gap: 0.75rem;
	}

	.tag-editor li {
		display: flex;
		flex-wrap: wrap;
		gap: 0.5rem;
		align-items: center;
	}

	.tag-editor input {
		width: 9rem;
	}

	/* 0.5rem, not 0.4rem: chips are the one control tier deliberately kept under 44px, so
	 * they lean on WCAG 2.5.8's spacing allowance and need the 8px to earn it */
	.chips {
		display: flex;
		flex-wrap: wrap;
		gap: 0.5rem;
		align-items: center;
	}

	/* Filled means selected, here and in the editor and in the sets row. A filter row at rest
	 * is a row of outline chips, which is also what tells it apart from the informational tag
	 * chips on the prayer rows below it: those keep the filled tint, because a label is not a
	 * control with a state. */
	button.chip {
		cursor: pointer;
		min-height: 1.75rem;
		padding-inline: 0.6rem;
		color: var(--ink);
		border-color: var(--field-border);
		background: transparent;
	}

	/* The tag's own colour returns, and the edge doubles. Fill-presence plus border weight
	 * means the state is not carried by hue alone, which it was: pressed against unpressed
	 * measured 1.50:1 on the label and 1.48:1 on the border. Padding compensates for the
	 * extra border so the chip does not jump 2px wider when pressed. */
	button.chip.on {
		color: var(--tag-ink);
		border: 2px solid var(--tag-ink);
		background: color-mix(in srgb, var(--tag-ink) 10%, transparent);
		padding-inline: calc(0.6rem - 1px);
	}

	.chip-btn {
		background: transparent;
		color: var(--ink);
		border: 1px solid var(--field-border);
		border-radius: 999px;
		font-size: 0.85rem;
		padding: 0.25rem 0.7rem;
		min-height: 1.75rem;
	}

	.chip-btn.active {
		border-color: var(--gold-text);
		background: color-mix(in srgb, var(--gold) 12%, transparent);
	}

	.count {
		color: var(--ink-soft);
		font-size: 0.72rem;
	}

	.filter-note {
		font-size: 0.85rem;
		color: var(--ink-soft);
		margin: 0.15rem 0 0;
	}

	.inline-add {
		margin-top: 0.75rem;
	}

	.inline-add-row {
		display: flex;
		gap: 0.5rem;
		align-items: center;
	}

	.inline-add input {
		width: 10rem;
	}

	.set-tools {
		display: flex;
		flex-wrap: wrap;
		gap: 0.5rem;
		margin-top: 0.6rem;
		align-items: center;
	}

	.set-tools select {
		width: auto;
		flex: 1;
	}

	.sets {
		margin-top: 2rem;
		padding-top: 1.25rem;
		border-top: 1px solid var(--rule);
	}

	.list-head {
		display: flex;
		justify-content: space-between;
		align-items: baseline;
		gap: 0.75rem;
		flex-wrap: wrap;
		margin-top: 2rem;
	}

	.list-actions {
		display: flex;
		flex-wrap: wrap;
		gap: 0.5rem;
		align-items: baseline;
	}

	.prayer-list {
		list-style: none;
		padding: 0;
		margin: 0.75rem 0 0;
		display: grid;
	}

	.prayer-head {
		display: flex;
		align-items: center;
		gap: 0.35rem;
		/* clears the absolutely positioned "⋯" button below so a long title never
		 * runs under it */
		padding-right: 3rem;
	}

	.prayer-head h2 {
		font-family: var(--display);
		font-size: 1.15rem;
		font-weight: 550;
		line-height: 1.2;
		margin: 0;
		flex: 1;
	}

	/* the containing block for .row-more summary's absolute position below: the row
	 * disclosure sits over the card's own top-right corner rather than in the header's
	 * flex row, so opening it can no longer squeeze .prayer-actions into a sliver of
	 * width and overlap the title. */
	.prayer {
		position: relative;
	}

	/* 44px, both of them: these were 20.8px and 23.2px, the two smallest targets on the
	 * densest surface in the app */
	.drag-handle,
	.row-more summary {
		display: inline-flex;
		align-items: center;
		justify-content: center;
		width: 2.75rem;
		height: 2.75rem;
		flex-shrink: 0;
		background: transparent;
		border: none;
		color: var(--ink-soft);
		border-radius: var(--radius);
		cursor: pointer;
	}

	.drag-handle {
		cursor: grab;
		touch-action: none;
		user-select: none;
		padding: 0;
	}

	.drag-handle:active {
		cursor: grabbing;
	}

	.drag-handle:disabled {
		/* 0.5, the one documented disabled value: 0.35 put this at 1.76:1 */
		opacity: 0.5;
		cursor: default;
	}

	/* card padding is 1rem 1.15rem: these offsets put the button flush with where the
	 * header content itself starts, matching where it sat when it was a flex child */
	.row-more summary {
		position: absolute;
		top: 1rem;
		right: 1.15rem;
	}

	.row-more summary {
		list-style: none;
	}

	.row-more summary::-webkit-details-marker {
		display: none;
	}

	.row-more[open] summary {
		color: var(--ink);
		background: var(--linen-deep);
	}

	.prayer-list.dragging-active li:not(.dragging) {
		transition: transform 150ms ease;
	}

	.prayer.dragging {
		background: var(--paper);
		border-radius: var(--radius);
		padding-inline: 0.85rem;
		box-shadow: 0 12px 28px #23294640;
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

	.prayer-actions .icon {
		padding-inline: 0.5rem;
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
	}

	.colour-picker summary {
		display: inline-flex;
		align-items: center;
		gap: 0.4rem;
		min-height: 2.75rem;
		padding: 0 0.6rem;
		font-size: 0.85rem;
		color: var(--ink-soft);
		border: 1px solid var(--field-border);
		border-radius: var(--radius);
		cursor: pointer;
		list-style: none;
	}

	.colour-picker summary::-webkit-details-marker {
		display: none;
	}

	.swatch-preview {
		width: 0.9rem;
		height: 0.9rem;
		border-radius: 50%;
	}

	.swatch-set {
		display: flex;
		flex-wrap: wrap;
		gap: 0.1rem;
		margin: 0.35rem 0 0;
		padding: 0;
		border: 0;
	}

	/* the disc stays 18px, but the label around it is a 44px target */
	.swatch {
		display: inline-flex;
		align-items: center;
		justify-content: center;
		width: 2.75rem;
		height: 2.75rem;
		cursor: pointer;
	}

	.swatch input {
		position: absolute;
		opacity: 0;
		width: 0;
		height: 0;
	}

	.swatch .disc {
		width: 1.15rem;
		height: 1.15rem;
		border-radius: 50%;
		border: 2px solid transparent;
	}

	.swatch input:checked + .disc {
		border-color: var(--ink);
		outline: 1px solid var(--field-border);
	}

	.swatch input:focus-visible + .disc {
		outline: 2px solid var(--gold-text);
		outline-offset: 2px;
	}

	.editor-actions {
		display: flex;
		flex-wrap: wrap;
		gap: 0.5rem;
		margin-top: 1rem;
	}

	.empty {
		text-align: center;
		padding: 2rem 1rem;
	}

	.empty-actions {
		margin-top: 0.75rem;
	}

</style>
