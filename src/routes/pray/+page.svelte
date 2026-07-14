<script lang="ts">
	import { tick } from 'svelte';
	import { fly } from 'svelte/transition';
	import { page } from '$app/state';
	import { goto } from '$app/navigation';
	import { offline, prayers, sets, tags, updatePrayer, type Prayer } from '$lib/stores';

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
	$effect(() => localStorage.setItem('musicVolume', String(volume)));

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
		const all = $prayers.filter((p) => !p.archived && p.answeredAt === null);
		if (builtFor === key || all.length === 0) return;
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
	});

	const inSession = $derived(
		page.url.searchParams.has('all') || page.url.searchParams.has('set') || page.url.searchParams.has('tag')
	);
	const current = $derived(order[idx] ? $prayers.find((p) => p.id === order[idx]) : undefined);
	const finished = $derived(inSession && builtFor !== null && (order.length === 0 || idx >= order.length));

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
	}

	function prev() {
		if (idx > 0) idx -= 1;
		answering = false;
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
		next();
	}

	function onKey(e: KeyboardEvent) {
		if (!inSession || answering) return;
		if (e.key === 'ArrowRight' || e.key === ' ') next();
		if (e.key === 'ArrowLeft') prev();
	}

	// simple horizontal swipe
	let touchX: number | null = null;
	function pointerDown(e: PointerEvent) {
		touchX = e.clientX;
	}
	function pointerUp(e: PointerEvent) {
		if (touchX === null || answering) return;
		const dx = e.clientX - touchX;
		if (dx < -40) next();
		if (dx > 40) prev();
		touchX = null;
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

	<section class="picker-group">
		<p class="rubric">Everything</p>
		<div class="card choice">
			<h3>All prayers</h3>
			<p class="muted">{activeCount} {activeCount === 1 ? 'prayer' : 'prayers'}</p>
			<div class="btns">
				<button onclick={() => startSession('/pray?all=1')}>In order</button>
				<button class="gold" onclick={() => startSession('/pray?all=1&shuffle=1')}>🎲 Shuffled</button>
			</div>
		</div>
	</section>

	{#if $sets.length > 0}
		<section class="picker-group">
			<p class="rubric">By set</p>
			<div class="choices">
				{#each $sets as s (s.id)}
					<div class="card choice">
						<h3>{s.name}</h3>
						<p class="muted">{s.prayerIds.length} {s.prayerIds.length === 1 ? 'prayer' : 'prayers'}</p>
						<div class="btns">
							<button onclick={() => startSession(`/pray?set=${s.id}`)}>In order</button>
							<button class="gold" onclick={() => startSession(`/pray?set=${s.id}&shuffle=1`)}>🎲 Shuffled</button>
						</div>
					</div>
				{/each}
			</div>
		</section>
	{/if}

	{#if tagsWithPrayers.length > 0}
		<section class="picker-group">
			<p class="rubric">By tag</p>
			<div class="choices">
				{#each tagsWithPrayers as { tag, count } (tag.id)}
					<div class="card choice">
						<h3><span class="chip" style="--tag: {tag.color}">{tag.name}</span></h3>
						<p class="muted">{count} {count === 1 ? 'prayer' : 'prayers'}</p>
						<div class="btns">
							<button onclick={() => startSession(`/pray?tag=${tag.id}`)}>In order</button>
							<button class="gold" onclick={() => startSession(`/pray?tag=${tag.id}&shuffle=1`)}>🎲 Shuffled</button>
						</div>
					</div>
				{/each}
			</div>
		</section>
	{/if}
{:else if finished}
	<div class="session">
		<div class="pray-card amen">
			<p class="rubric-light">{order.length === 0 ? sessionLabel : `Amen · ${sessionLabel}`}</p>
			<h2>{order.length === 0 ? 'Nothing to pray through here yet.' : 'You have prayed through them all.'}</h2>
			<div class="btns">
				<button class="on-dark" onclick={() => goto('/pray')}>Choose again</button>
				<button class="on-dark quiet-dark" onclick={() => goto('/')}>Done</button>
			</div>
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
		{#key current.id}
			<div class="pray-card" in:fly={{ x: 40, duration: 250 }}>
				<p class="rubric-light">{sessionLabel} · {idx + 1} of {order.length}</p>
				<h2>{current.content.title}</h2>
				{#if current.content.body}<p class="body">{current.content.body}</p>{/if}
				{#if current.tagIds.length > 0}
					<div class="chips">
						{#each current.tagIds as tid (tid)}
							{#if tagOf(tid)}<span class="chip-dark">{tagOf(tid)!.name}</span>{/if}
						{/each}
					</div>
				{/if}
				<hr class="gold-rule" />
				{#if answering}
					<div class="answer-form">
						<label class="on-dark-label" for="a-note">How was it answered? (optional)</label>
						<textarea id="a-note" bind:value={note} maxlength="2000"></textarea>
						<label class="on-dark-label" for="a-date">When</label>
						<input id="a-date" type="date" bind:value={answeredDate} />
						<div class="btns">
							<button class="on-dark" onclick={() => current && confirmAnswer(current)}>Mark answered</button>
							<button class="on-dark quiet-dark" onclick={() => (answering = false)}>Cancel</button>
						</div>
					</div>
				{:else}
					<div class="controls">
						<button class="on-dark answered-btn full-width" onclick={startAnswer} disabled={$offline}>
							Mark as answered
						</button>
						<div class="nav-row">
							<button class="on-dark quiet-dark" onclick={prev} disabled={idx === 0}>Previous</button>
							<button class="on-dark" onclick={next}>{idx === order.length - 1 ? 'Finish' : 'Next'}</button>
						</div>
					</div>
				{/if}
			</div>
		{/key}
	</div>
{:else}
	<p class="muted">Gathering your prayers…</p>
{/if}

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
		<progress class="track-progress" value={currentTime} max={duration} aria-label="Track position"
		></progress>
	{/if}
</section>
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
	h1 {
		font-size: 1.5rem;
	}

	.picker-group {
		margin-top: 1.5rem;
	}

	.picker-group:first-of-type {
		margin-top: 1rem;
	}

	.choices {
		display: grid;
		gap: 0.75rem;
		margin-top: 0.5rem;
	}

	.choice h3 .chip {
		font-size: 0.9rem;
	}

	.choice h3 {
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
		--twilight-linen-border: #f6f4ee44;
		--twilight-gold-border: #d4a04966;
		--twilight-shadow: #23294640;

		background: var(--twilight-ink);
		color: var(--twilight-linen);
		border-radius: 10px;
		padding: 2.25rem 1.75rem;
		min-height: 22rem;
		display: flex;
		flex-direction: column;
		box-shadow: 0 8px 32px var(--twilight-shadow);
	}

	.rubric-light {
		font-size: 0.72rem;
		font-weight: 600;
		letter-spacing: 0.14em;
		text-transform: uppercase;
		color: var(--twilight-gold);
		margin: 0 0 1rem;
	}

	.pray-card h2 {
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
	}

	.chips {
		display: flex;
		gap: 0.4rem;
		flex-wrap: wrap;
		margin-top: 1rem;
	}

	.chip-dark {
		font-size: 0.72rem;
		letter-spacing: 0.05em;
		padding: 0.1rem 0.6rem;
		border-radius: 999px;
		border: 1px solid var(--twilight-linen-border);
		color: var(--twilight-linen-soft);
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

	.full-width {
		width: 100%;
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

	.amen h2 {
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
		font-size: 0.8rem;
		padding: 0.3rem 0.55rem;
	}

	.music .play {
		padding: 0.4rem 0.55rem;
		line-height: 0; /* svg-only content: stop line box inflating the button */
	}

	.music input[type='range'] {
		width: 5.5rem;
		accent-color: var(--gold);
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
		background: var(--gold);
	}

	.track-progress::-moz-progress-bar {
		background: var(--gold);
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
