<script lang="ts">
	import { tick } from 'svelte';
	import { fly } from 'svelte/transition';
	import { page } from '$app/state';
	import { goto } from '$app/navigation';
	import AnsweredPanel from '$lib/AnsweredPanel.svelte';
	import { dataLoaded, prayers, sets, tags, updatePrayer, type Prayer } from '$lib/stores';

	/* Quiet instrumental tracks bundled in static/music/, hand-picked from Pixabay
	 * (Pixabay Content Licence: free to use, no attribution required). */
	const TRACKS = Array.from({ length: 9 }, (_, i) => ({
		file: `${i + 1}.m4a`,
		name: `Track ${i + 1}`
	}));

	// per device, like the theme override: safe because ssr is off app-wide
	const storedTrack = localStorage.getItem('musicTrack');
	const musicAuto = localStorage.getItem('musicAuto') === '1'; // Settings > Music
	const musicShuffle = localStorage.getItem('musicShuffle') === '1'; // Settings > Music
	let trackFile = $state(TRACKS.some((t) => t.file === storedTrack) ? storedTrack! : TRACKS[0].file);
	let volume = $state(Number(localStorage.getItem('musicVolume') ?? 0.5));
	let playing = $state(false);
	let currentTime = $state(0);
	let duration = $state(0);
	let audio = $state<HTMLAudioElement>();

	$effect(() => localStorage.setItem('musicTrack', trackFile));
	// not while fading out: the fade drives audio.volume, which is bound to `volume`, and the
	// remembered setting should be the one the person chose, not the tail of a fade
	$effect(() => {
		if (!fading) localStorage.setItem('musicVolume', String(volume));
	});

	/* A session's music should end with it, rather than carrying on under the picker or the
	 * page a person has moved to. Fading rather than cutting, since the whole surface is
	 * built to be unhurried. */
	let fading = $state(false);
	function fadeOutMusic() {
		if (!audio || audio.paused || fading) return;
		fading = true;
		const chosen = volume;
		const step = chosen / 20;
		const timer = setInterval(() => {
			if (!audio) return clearInterval(timer);
			if (audio.volume - step <= 0.01) {
				clearInterval(timer);
				audio.pause();
				audio.volume = chosen; // restore, so the next session starts where they left it
				fading = false;
			} else {
				audio.volume -= step;
			}
		}, 60);
	}

	async function trackChanged() {
		if (!playing) return;
		await tick(); // let the new src reach the DOM before resuming
		audio?.play();
	}

	// Called on natural end of a track (no `loop` attribute so this fires); advances
	// to a random track when shuffle is on, otherwise the next one in TRACKS order.
	async function trackEnded() {
		const i = TRACKS.findIndex((t) => t.file === trackFile);
		trackFile = musicShuffle
			? TRACKS[Math.floor(Math.random() * TRACKS.length)].file
			: TRACKS[(i + 1) % TRACKS.length].file;
		await tick();
		audio?.play();
	}

	/* Session entry points. Starting playback here, inside the click gesture, is what
	 * keeps autoplay policies (especially Safari's) happy. */
	function startSession(url: string) {
		if (musicAuto && audio?.paused) audio.play().catch(() => {});
		goto(url);
	}

	// Arriving mid-gesture-less (e.g. Today's "Pray now" shortcuts): best effort,
	// a blocked attempt just leaves the player paused for a manual tap.
	let autoTried = false;
	$effect(() => {
		if (!inSession || autoTried) return;
		autoTried = true;
		if (musicAuto && audio?.paused) audio.play().catch(() => {});
	});

	let order = $state<string[]>([]);
	let idx = $state(0);
	let builtFor = $state<string | null>(null);
	let answering = $state(false);
	let note = $state('');
	let answeredDate = $state(new Date().toISOString().slice(0, 10));
	/* Editing here, not just at the answer, is what lets a thought caught mid-prayer ("as
	 * God speaks") get written into the prayer itself, instead of waiting for the list. */
	let editingPrayer = $state(false);
	let editTitle = $state('');
	let editBody = $state('');
	let editError = $state('');
	/* Set once a prayer has been marked answered, and held until the person chooses to move
	 * on. Without it the answer is acknowledged by a 250ms slide to the next card, which is
	 * indistinguishable from pressing Next: the rarest event in the app given the same
	 * response as the most routine one. */
	let acknowledged = $state<{ title: string; note: string; date: string } | null>(null);

	/* Where you are in a session is per-tab, not per-device: backgrounding the PWA, taking a
	 * call or a reload used to silently restart a 20-prayer session at the first card. */
	const SESSION_KEY = 'praySession';

	interface SavedSession {
		key: string;
		order: string[];
		idx: number;
		answering: boolean;
		note: string;
		answeredDate: string;
		acknowledged: { title: string; note: string; date: string } | null;
		editingPrayer: boolean;
		editTitle: string;
		editBody: string;
	}

	function saveSession() {
		if (builtFor === null) return;
		const saved: SavedSession = {
			key: builtFor,
			order,
			idx,
			answering,
			note,
			answeredDate,
			acknowledged,
			editingPrayer,
			editTitle,
			editBody
		};
		sessionStorage.setItem(SESSION_KEY, JSON.stringify(saved));
	}

	/* The half-written answer (or edit) travels with the session. Only order and idx used to
	 * be saved, so a person could type two paragraphs about how a prayer was answered, take a
	 * call, and come back to an empty textarea: the most considered moment in the app, lost
	 * to an interruption the app already knew how to survive. */
	$effect(() => {
		void note;
		void answering;
		void answeredDate;
		void acknowledged;
		void editingPrayer;
		void editTitle;
		void editBody;
		saveSession();
	});

	function restoreSession(key: string): Omit<SavedSession, 'key'> | null {
		try {
			const raw = sessionStorage.getItem(SESSION_KEY);
			if (!raw) return null;
			const saved = JSON.parse(raw) as SavedSession;
			if (saved.key !== key || !Array.isArray(saved.order)) return null;
			// drop anything deleted since, but keep answered prayers in place: a session's
			// order is fixed once built, exactly as it is when no reload happens
			const kept = saved.order.filter((id) => $prayers.some((p) => p.id === id));
			if (kept.length === 0) return null;
			return {
				order: kept,
				idx: Math.min(Math.max(saved.idx, 0), kept.length),
				answering: saved.answering ?? false,
				note: saved.note ?? '',
				answeredDate: saved.answeredDate ?? new Date().toISOString().slice(0, 10),
				acknowledged: saved.acknowledged ?? null,
				editingPrayer: saved.editingPrayer ?? false,
				editTitle: saved.editTitle ?? '',
				editBody: saved.editBody ?? ''
			};
		} catch {
			return null; // unparseable or storage blocked: just start the session fresh
		}
	}

	function shuffle<T>(arr: T[]): T[] {
		// ponytail: Math.random Fisher-Yates; devotional shuffle, not cryptography
		const a = [...arr];
		for (let i = a.length - 1; i > 0; i--) {
			const j = Math.floor(Math.random() * (i + 1));
			[a[i], a[j]] = [a[j], a[i]];
		}
		return a;
	}

	$effect(() => {
		const key = page.url.search;
		/* Waiting on the load, not on a non-empty result. The old guard also returned when
		 * `all` was empty, which left builtFor null, which made `finished` false, which meant
		 * a person with no prayers who tapped "In order" fell through every branch to
		 * "Gathering your prayers…" and stayed there for good, with the empty panel written
		 * for exactly that case sitting unreachable below. */
		if (!$dataLoaded) return;
		const all = $prayers.filter((p) => !p.archived && p.answeredAt === null);
		if (builtFor === key) return;
		const resumed = restoreSession(key);
		if (resumed) {
			order = resumed.order;
			idx = resumed.idx;
			answering = resumed.answering;
			note = resumed.note;
			answeredDate = resumed.answeredDate;
			acknowledged = resumed.acknowledged;
			editingPrayer = resumed.editingPrayer;
			editTitle = resumed.editTitle;
			editBody = resumed.editBody;
			builtFor = key;
			return;
		}
		const params = page.url.searchParams;
		const setId = params.get('set');
		const tagId = params.get('tag');
		let ids: string[];
		if (setId) {
			const s = $sets.find((x) => x.id === setId);
			ids = (s?.prayerIds ?? []).filter((id) => all.some((p) => p.id === id));
		} else if (tagId) {
			ids = all.filter((p) => p.tagIds.includes(tagId)).map((p) => p.id);
		} else {
			ids = all.map((p) => p.id);
		}
		if (params.get('shuffle') === '1') ids = shuffle(ids);
		order = ids;
		idx = 0;
		builtFor = key;
		saveSession();
	});

	const inSession = $derived(
		page.url.searchParams.has('all') || page.url.searchParams.has('set') || page.url.searchParams.has('tag')
	);
	const current = $derived(order[idx] ? $prayers.find((p) => p.id === order[idx]) : undefined);
	const finished = $derived(inSession && builtFor !== null && (order.length === 0 || idx >= order.length));

	$effect(() => {
		if (finished) fadeOutMusic();
	});

	// what the session title should read: "All prayers", a set's name, or a tag's name
	const sessionLabel = $derived.by(() => {
		const params = page.url.searchParams;
		const setId = params.get('set');
		const tagId = params.get('tag');
		if (setId) return $sets.find((s) => s.id === setId)?.name ?? 'Set';
		if (tagId) return $tags.find((t) => t.id === tagId)?.name ?? 'Tag';
		return 'All prayers';
	});

	const activeCount = $derived($prayers.filter((p) => !p.archived && !p.answeredAt).length);
	const tagsWithPrayers = $derived(
		$tags
			.map((t) => ({
				tag: t,
				count: $prayers.filter((p) => !p.archived && !p.answeredAt && p.tagIds.includes(t.id)).length
			}))
			.filter((x) => x.count > 0)
	);

	function next() {
		if (idx < order.length) idx += 1;
		answering = false;
		editingPrayer = false;
		saveSession();
	}

	function prev() {
		if (idx > 0) idx -= 1;
		answering = false;
		editingPrayer = false;
		saveSession();
	}

	function startAnswer() {
		note = '';
		answeredDate = new Date().toISOString().slice(0, 10);
		answering = true;
	}

	async function confirmAnswer(p: Prayer) {
		await updatePrayer(p.id, {
			content: { ...p.content, answeredNote: note.trim() || null },
			answeredAt: new Date(answeredDate + 'T12:00:00').getTime()
		});
		answering = false;
		acknowledged = { title: p.content.title, note: note.trim(), date: answeredDate };
	}

	function continueAfterAnswer() {
		acknowledged = null;
		next();
	}

	function startEdit(p: Prayer) {
		editTitle = p.content.title;
		editBody = p.content.body;
		editError = '';
		editingPrayer = true;
	}

	async function saveEdit(p: Prayer) {
		const title = editTitle.trim();
		if (!title) {
			editError = 'Give the prayer a title.';
			return;
		}
		try {
			await updatePrayer(p.id, { content: { ...p.content, title, body: editBody.trim() } });
			editingPrayer = false;
		} catch {
			// not a connection problem: a lost connection queues the write instead of failing
			editError = 'Could not save that. Nothing was lost, so try again.';
		}
	}

	/* Arrows only, and only when the focus is on the page itself. Bound on window this used to
	 * fire while the focus sat on a control: Space on "Mark as answered" ran next() on keydown
	 * and then the button's own click on keyup, so the note was written about one prayer and
	 * committed to the following one. Arrows inside the music select and volume slider moved
	 * the session too. */
	function onKey(e: KeyboardEvent) {
		if (!inSession || answering || editingPrayer || acknowledged) return;
		if ((e.target as HTMLElement | null)?.closest('button, select, input, textarea, a')) return;
		if (e.key === 'ArrowRight') {
			e.preventDefault();
			next();
		}
		if (e.key === 'ArrowLeft') {
			e.preventDefault();
			prev();
		}
	}

	/* Horizontal swipe, guarded: touch-action lets the page scroll vertically but the pointer
	 * events still fire, so an unguarded 40px horizontal delta meant a one-handed scroll that
	 * drifted sideways skipped a prayer mid-sentence. A swipe now has to be mostly sideways,
	 * and quick. */
	let touchX: number | null = null;
	let touchY = 0;
	let touchAt = 0;
	function pointerDown(e: PointerEvent) {
		touchX = e.clientX;
		touchY = e.clientY;
		touchAt = e.timeStamp;
	}
	function pointerUp(e: PointerEvent) {
		if (touchX === null || answering || editingPrayer) return;
		const dx = e.clientX - touchX;
		const dy = e.clientY - touchY;
		touchX = null;
		if (e.timeStamp - touchAt > 600) return; // a slow drag is not a swipe
		if (Math.abs(dx) < 60 || Math.abs(dx) < Math.abs(dy) * 2) return;
		if (dx < 0) next();
		else prev();
	}

	function tagOf(id: string) {
		return $tags.find((t) => t.id === id);
	}
</script>

<svelte:head><title>Pray — Heartfelt</title></svelte:head>
<svelte:window onkeydown={onKey} />

{#if !inSession}
	<p class="rubric">Pray now</p>
	<h1>How would you like to pray?</h1>

	{#if $dataLoaded && activeCount === 0}
		<!-- the picker used to offer "All prayers · 0 prayers" with both buttons live, which
		     walked a first-timer into a session that could never start -->
		<div class="card empty">
			<p class="muted">Nothing is waiting to be prayed through yet.</p>
			<div class="btns">
				<button onclick={() => goto('/prayers?add=1')}>Add a prayer</button>
			</div>
		</div>
	{:else}
		<section class="picker-group">
			<p class="rubric">Everything</p>
			<div class="card choice outline">
				<h2>All prayers</h2>
				<p class="muted">{activeCount} {activeCount === 1 ? 'prayer' : 'prayers'}</p>
				<div class="btns">
					<button onclick={() => startSession('/pray?all=1')}>In order</button>
					<button class="gold" onclick={() => startSession('/pray?all=1&shuffle=1')}>Shuffled</button>
				</div>
			</div>
		</section>

		{#if $sets.length > 0}
			<section class="picker-group">
				<p class="rubric">By set</p>
				<div class="choice-list">
					{#each $sets as s (s.id)}
						<div class="choice-row">
							<div>
								<span class="choice-name">{s.name}</span>
								<span class="muted">{s.prayerIds.length} {s.prayerIds.length === 1 ? 'prayer' : 'prayers'}</span>
							</div>
							<div class="btns">
								<button onclick={() => startSession(`/pray?set=${s.id}`)}>In order</button>
								<button class="gold" onclick={() => startSession(`/pray?set=${s.id}&shuffle=1`)}>Shuffled</button>
							</div>
						</div>
					{/each}
				</div>
			</section>
		{/if}

		{#if tagsWithPrayers.length > 0}
			<section class="picker-group">
				<p class="rubric">By tag</p>
				<div class="choice-list">
					{#each tagsWithPrayers as { tag, count } (tag.id)}
						<div class="choice-row">
							<div>
								<span class="chip" style="--tag: {tag.color}">{tag.name}</span>
								<span class="muted">{count} {count === 1 ? 'prayer' : 'prayers'}</span>
							</div>
							<div class="btns">
								<button onclick={() => startSession(`/pray?tag=${tag.id}`)}>In order</button>
								<button class="gold" onclick={() => startSession(`/pray?tag=${tag.id}&shuffle=1`)}>Shuffled</button>
							</div>
						</div>
					{/each}
				</div>
			</section>
		{/if}
	{/if}
{:else if acknowledged}
	<AnsweredPanel
		title={acknowledged.title}
		note={acknowledged.note}
		date={acknowledged.date}
		onContinue={continueAfterAnswer}
	/>
{:else if finished}
	<div class="session">
		<div class="pray-card amen">
			{#if order.length === 0}
				<p class="rubric-light">{sessionLabel}</p>
				<h1>Nothing to pray through here yet.</h1>
				<div class="btns">
					<!-- the old version offered only "Choose again" and "Done", so a first-timer
					     with no prayers was walked into a dead end with no way out of it -->
					<a class="on-dark link-btn" href="/prayers?add=1">Add a prayer</a>
					<button class="on-dark quiet-dark" onclick={() => goto('/pray')}>Choose again</button>
				</div>
			{:else}
				<p class="rubric-light">Amen · {sessionLabel}</p>
				<h1>You have prayed through them all.</h1>
				<div class="btns">
					<!-- leaving is the primary act here: this app does not push you back into a picker -->
					<button class="on-dark" onclick={() => goto('/')}>Done</button>
					<button class="on-dark quiet-dark" onclick={() => goto('/pray')}>Choose again</button>
				</div>
			{/if}
		</div>
	</div>
{:else if current}
	<div
		class="session"
		role="group"
		aria-label="Prayer card, swipe or use the buttons to move between prayers"
		onpointerdown={pointerDown}
		onpointerup={pointerUp}
	>
		<div class="pray-card">
			<!-- The keyed block used to wrap the whole card, controls included, so advancing
			     destroyed and rebuilt the buttons and threw keyboard focus back to the top of
			     the page on every prayer. It now wraps only the prayer itself, which is all the
			     fly transition was ever for. The region around it is stable, so it can also be
			     the live region that announces each new prayer. -->
			<div class="prayer-region" aria-live="polite">
				<p class="rubric-light">{sessionLabel} · {idx + 1} of {order.length}</p>
				{#key current.id}
					<div class="prayer-text" in:fly={{ x: 40, duration: 250 }}>
						<h1>{current.content.title}</h1>
						{#if current.content.body}<p class="body">{current.content.body}</p>{/if}
						{#if current.tagIds.length > 0}
							<div class="chips">
								{#each current.tagIds as tid (tid)}
									{#if tagOf(tid)}<span class="chip-dark" style="--tag: {tagOf(tid)!.color}">{tagOf(tid)!.name}</span>{/if}
								{/each}
							</div>
						{/if}
					</div>
				{/key}
			</div>
			<hr class="gold-rule" />
			{#if answering}
				<div class="answer-form">
					<label class="on-dark-label" for="a-note">How was it answered? (optional)</label>
					<textarea id="a-note" bind:value={note} maxlength="2000"></textarea>
					<label class="on-dark-label" for="a-date">When</label>
					<input id="a-date" type="date" bind:value={answeredDate} />
					<div class="btns">
						<!-- gold marks the act of committing an answer, and nothing else on this card -->
						<button class="on-dark answered-btn" onclick={() => current && confirmAnswer(current)}>
							Mark answered
						</button>
						<button class="on-dark quiet-dark" onclick={() => (answering = false)}>Cancel</button>
					</div>
				</div>
			{:else if editingPrayer}
				<div class="answer-form">
					<label class="on-dark-label" for="e-title">Title</label>
					<input id="e-title" type="text" bind:value={editTitle} maxlength="200" />
					<label class="on-dark-label" for="e-body">Prayer</label>
					<textarea id="e-body" bind:value={editBody} maxlength="10000"></textarea>
					{#if editError}<p class="on-dark-error" role="alert">{editError}</p>{/if}
					<div class="btns">
						<button class="on-dark" onclick={() => current && saveEdit(current)}>Save</button>
						<button class="on-dark quiet-dark" onclick={() => (editingPrayer = false)}>Cancel</button>
					</div>
				</div>
			{:else}
				<div class="controls">
					<!-- moving through the prayers is what happens on every card, so it leads and
					     sits nearest the thumb; editing or marking one answered are rarer, so
					     neither takes the full-width gold fill Next used to have -->
					<div class="nav-row">
						<button class="on-dark quiet-dark" onclick={prev} disabled={idx === 0}>Previous</button>
						<button class="on-dark" onclick={next}>{idx === order.length - 1 ? 'Finish' : 'Next'}</button>
					</div>
					<div class="nav-row">
						<button class="on-dark quiet-dark" onclick={() => current && startEdit(current)}>Edit</button>
						<button class="on-dark quiet-dark" onclick={startAnswer}>Mark as answered</button>
					</div>
				</div>
			{/if}
		</div>
	</div>
{:else}
	<p class="muted">Gathering your prayers…</p>
{/if}

<!-- Only while actually praying: the player used to render on the picker (a chooser, not
     prayer) and under the Amen panel, so a session ended with a volume slider beneath it. -->
{#if inSession && !finished && !acknowledged}
	<section class="music" aria-label="Prayer music">
	<div class="music-row">
		<!-- inline SVG rather than ▶/⏸ text: Android renders those as coloured
		     emoji, ignoring CSS colour entirely -->
		<button
			class="quiet play"
			onclick={() => (playing ? audio?.pause() : audio?.play())}
			aria-label={playing ? 'Pause music' : 'Play music'}
		>
			<svg viewBox="0 0 16 16" width="13" height="13" aria-hidden="true">
				{#if playing}
					<path d="M3 2h4v12H3zM9 2h4v12H9z" fill="currentColor" />
				{:else}
					<path d="M4 2l9 6-9 6z" fill="currentColor" />
				{/if}
			</svg>
		</button>
		<select bind:value={trackFile} onchange={trackChanged} aria-label="Choose music">
			{#each TRACKS as t (t.file)}
				<option value={t.file}>{t.name}</option>
			{/each}
		</select>
		<input type="range" min="0" max="1" step="0.05" bind:value={volume} aria-label="Music volume" />
	</div>
		{#if duration > 0}
			<progress
				class="track-progress"
				value={currentTime}
				max={duration}
				aria-label="Track position"
				aria-valuetext="{Math.round(currentTime)} of {Math.round(duration)} seconds"
			></progress>
		{/if}
	</section>
{/if}

<!-- kept mounted outside the block above so moving between prayers never tears down
     playback mid-session; the session's end fades it out instead -->
<audio
	bind:this={audio}
	src="/music/{trackFile}"
	preload="none"
	bind:volume
	bind:currentTime
	bind:duration
	onplay={() => (playing = true)}
	onpause={() => (playing = false)}
	onended={trackEnded}
></audio>

<style>
	/* the declared headline step: DESIGN.md names this very question as its example and the
	 * page was setting it one step smaller */
	h1 {
		font-size: 1.6rem;
	}

	.picker-group {
		margin-top: 0.75rem;
	}

	.picker-group:first-of-type {
		margin-top: 0.6rem;
	}

	.choice-list {
		margin-top: 0.5rem;
	}

	.choice-name {
		font-family: var(--display);
		font-weight: 550;
		font-size: 1rem;
		color: var(--ink);
		margin-right: 0.5rem;
	}

	.empty {
		padding: 0.7rem 0.85rem;
	}

	.picker-group .btns button {
		padding: 0.4rem 0.7rem;
	}

	.choice {
		padding: 0.7rem 0.85rem;
	}

	.choice h2 {
		font-size: 1.15rem;
		margin-bottom: 0.1rem;
	}

	.choice .muted {
		margin: 0 0 0.75rem;
	}

	.btns {
		display: flex;
		gap: 0.5rem;
		flex-wrap: wrap;
	}

	/* The signature: one prayer at a time on twilight ground with a gold hairline */
	.session {
		touch-action: pan-y;
	}

	.pray-card {
		/* Deliberately theme-invariant: always this twilight ground regardless of the
		 * app's light/dark setting, so named here rather than reusing --ink/--linen/--gold
		 * (which do change with theme). Named once, referenced by every rule below instead
		 * of each restating its own hex literal. */
		--twilight-ink: #232946;
		--twilight-linen: #f6f4ee;
		--twilight-gold: #d4a049;
		--twilight-linen-soft: #f6f4eecc;
		/* 40% not 27%: an outlined button's edge is the only thing identifying it, and at
		 * 27% it measured 2.29:1 against this ground, under the 3:1 a control border needs */
		--twilight-linen-border: #f6f4ee66;
		--twilight-gold-border: #d4a04966;
		--twilight-shadow: #23294640;
		/* The app's own --danger flips per theme (dark theme's is legible here, light
		 * theme's measures 2.5:1 against this always-dark ground), so it can't be reused
		 * directly. Dark theme's value already clears 5.36:1 here, pinned as its own
		 * constant for the same reason the other twilight-* tokens are. */
		--twilight-danger: #d98b78;

		background: var(--twilight-ink);
		color: var(--twilight-linen);
		border-radius: 10px;
		padding: 2.25rem 1.75rem;
		min-height: 22rem;
		display: flex;
		flex-direction: column;
		box-shadow: 0 8px 32px var(--twilight-shadow);
	}

	/* This card keeps its own ground in either theme, so it also keeps its own focus ring:
	 * the global one resolves to --gold-text, which is the darkened light-theme gold and
	 * would all but vanish against twilight. The brighter gold measures 6.04:1 here. */
	.pray-card :global(button:focus-visible),
	.pray-card :global(a:focus-visible),
	.pray-card :global(textarea:focus-visible),
	.pray-card :global(input:focus-visible) {
		outline: 2px solid var(--twilight-gold);
		outline-offset: 1px;
	}

	.prayer-region {
		flex: 1;
		display: flex;
		flex-direction: column;
	}

	.prayer-text {
		flex: 1;
		display: flex;
		flex-direction: column;
	}

	.rubric-light {
		font-size: 0.72rem;
		font-weight: 600;
		letter-spacing: 0.14em;
		text-transform: uppercase;
		color: var(--twilight-gold);
		margin: 0 0 1rem;
	}

	.pray-card h1 {
		font-family: var(--display);
		font-weight: 500;
		font-size: 1.75rem;
		margin: 0 0 0.75rem;
	}

	.pray-card .body {
		font-family: var(--display);
		font-weight: 380;
		font-size: 1.15rem;
		line-height: 1.7;
		white-space: pre-wrap;
		margin: 0;
		flex: 1;
		/* a long prayer used to grow the card with no ceiling, pushing Previous and Next
		 * off the bottom of a phone screen; the words scroll, the controls stay put */
		max-height: 46vh;
		overflow-y: auto;
	}

	/* The answered panel lives in $lib/AnsweredPanel.svelte, so that marking a prayer answered
	 * from the list reaches the same ending this surface does. */

	.link-btn {
		display: inline-flex;
		align-items: center;
		min-height: 2.75rem;
		font-family: var(--ui);
		font-size: 0.9rem;
		font-weight: 550;
		padding: 0.45rem 0.9rem;
		border-radius: var(--radius);
		border: 1px solid transparent;
		text-decoration: none;
	}

	.chips {
		display: flex;
		gap: 0.5rem;
		flex-wrap: wrap;
		margin-top: 1rem;
	}

	/* Same wash formula as the site-wide .chip (fill 26%, border 70%), but mixed toward
	 * --twilight-linen rather than --ink: this card's text is always light on always-dark
	 * ground, regardless of the app's own light/dark theme, so the mix has to lighten
	 * toward linen rather than darken toward ink. 40% is --tag-weight's own dark-theme
	 * value (not the lighter 25% first tried here): that first pass cleared contrast with
	 * room to spare but read as barely tinted next to the site's other dark-ground chips,
	 * which mix at 40%. At 40% the worst of the ten still clears 3.9:1 for the label
	 * against its own fill and 4:1 for the border against the card, matching the real
	 * contrast the app's existing dark-theme chips already ship at. */
	.chip-dark {
		--tag-ink-twilight: color-mix(in srgb, var(--tag, var(--twilight-linen-soft)) 40%, var(--twilight-linen));
		font-size: 0.72rem;
		font-weight: 550;
		letter-spacing: 0.05em;
		padding: 0.1rem 0.6rem;
		border-radius: 999px;
		color: var(--tag-ink-twilight);
		border: 1px solid color-mix(in srgb, var(--tag-ink-twilight) 70%, transparent);
		background: color-mix(in srgb, var(--tag-ink-twilight) 26%, transparent);
	}

	.gold-rule {
		border: 0;
		border-top: 1px solid var(--twilight-gold-border);
		margin: 1.5rem 0 1rem;
		width: 100%;
	}

	.controls {
		display: flex;
		flex-direction: column;
		gap: 0.6rem;
	}

	/* Smaller label, same 44px floor: the buttons themselves were never the point of this
	 * card, and at the global control size (0.9rem) "Mark as answered" wrapped to two lines
	 * and read as loud as the prayer above it. Drops to the label step (0.85rem, DESIGN.md's
	 * typography scale) instead of an arbitrary value; min-height still holds the tap target. */
	.controls button {
		font-size: 0.85rem;
	}

	.nav-row {
		display: flex;
		justify-content: space-between;
		gap: 0.5rem;
	}

	.on-dark {
		background: var(--twilight-linen);
		color: var(--twilight-ink);
	}

	.quiet-dark {
		background: transparent;
		color: var(--twilight-linen-soft);
		border: 1px solid var(--twilight-linen-border);
	}

	.answered-btn {
		background: var(--twilight-gold);
		color: var(--twilight-ink);
	}

	.on-dark-label {
		color: var(--twilight-linen-soft);
	}

	.on-dark-error {
		color: var(--twilight-danger);
		font-size: 0.9rem;
		margin: 0.75rem 0 0;
	}

	.answer-form textarea,
	.answer-form input {
		background: var(--twilight-linen);
		color: var(--twilight-ink);
	}

	.answer-form .btns {
		margin-top: 1rem;
	}

	.amen {
		text-align: center;
		justify-content: center;
		align-items: center;
	}

	.amen h1 {
		font-style: italic;
	}

	.amen .btns {
		justify-content: center;
		margin-top: 1.5rem;
	}

	.music {
		margin-top: 1.75rem;
		text-align: center;
	}

	.music-row {
		display: flex;
		align-items: center;
		justify-content: center;
		gap: 0.5rem;
		flex-wrap: wrap;
		max-width: 26rem;
		margin: 0 auto;
	}

	.music select {
		width: auto;
		flex: 1 1 8rem;
		/* a select's implicit min-width:auto stops it shrinking, which is what
		 * pushed the row past the viewport on phones */
		min-width: 0;
		max-width: 11rem;
		font-size: 0.85rem;
		min-height: 2.75rem;
		padding: 0.3rem 0.55rem;
	}

	.music .play {
		min-width: 2.75rem;
		padding: 0.4rem 0.55rem;
		line-height: 0; /* svg-only content: stop line box inflating the button */
	}

	/* the thumb is the target and the UA sets its size, so the reach comes from the row */
	.music input[type='range'] {
		width: 5.5rem;
		height: 2.75rem;
		accent-color: var(--gold-text);
	}

	.track-progress {
		display: block;
		width: 100%;
		max-width: 26rem;
		margin: 0.5rem auto 0;
		height: 3px;
		appearance: none;
		border: none;
		background: var(--linen-deep);
		border-radius: 999px;
		overflow: hidden;
	}

	.track-progress::-webkit-progress-bar {
		background: var(--linen-deep);
	}

	.track-progress::-webkit-progress-value {
		background: var(--gold-text);
	}

	.track-progress::-moz-progress-bar {
		background: var(--gold-text);
	}

	/* On phones, give the slider its own line: a wider track is easier to grab
	 * and the select gets the full first row alongside the play button. */
	@media (max-width: 480px) {
		.music input[type='range'] {
			flex-basis: 100%;
			width: auto;
			max-width: 14rem;
		}
	}
</style>
