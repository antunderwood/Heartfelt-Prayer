<script lang="ts">
	import { onMount } from 'svelte';
	import { goto } from '$app/navigation';
	import ConfirmDialog, { type Ask } from '$lib/ConfirmDialog.svelte';
	import {
		MIN_PASSWORD_LENGTH,
		changePassword,
		getEmail,
		getKeepUnlocked,
		logout,
		offline,
		readingPrefs,
		setDailyReadingMode,
		setKeepUnlocked,
		setReadingSectionEnabled
	} from '$lib/stores';
	import { READING_SECTIONS, dailyReadingMode, isSectionEnabled, type DailyReadingMode } from '$lib/prefs';
	import { hasKeystore, wipeNativeKey } from '$lib/keystore';
	import { TRACKS, validTrack } from '$lib/music';
	import {
		CAR_TEXT_KEY,
		TITLES_ONLY_KEY,
		hasDeviceSettings,
		pushDeviceSettings
	} from '$lib/devicesettings';
	import { theme, setTheme, type Theme } from '$lib/theme';

	const DAILY_READING_OPTIONS: { mode: DailyReadingMode; label: string }[] = [
		{ mode: 'verse', label: 'Verse of the day only' },
		{ mode: 'full', label: 'The fuller Bible reading only' },
		{ mode: 'both', label: 'Both' }
	];

	const THEME_OPTIONS: { theme: Theme; label: string }[] = [
		{ theme: 'system', label: 'Match this device' },
		{ theme: 'light', label: 'Light' },
		{ theme: 'dark', label: 'Dark' }
	];

	let email = $state<string | null>(null);
	let keepUnlocked = $state(true);
	// per device, like the theme override (ssr is off, so localStorage is safe here)
	let musicAuto = $state(localStorage.getItem('musicAuto') === '1');
	let carMusic = $state(localStorage.getItem('carMusic') !== '0');
	let musicShuffle = $state(localStorage.getItem('musicShuffle') === '1');
	let musicTrack = $state(validTrack(localStorage.getItem('musicTrack')));
	let carTitlesOnly = $state(localStorage.getItem(TITLES_ONLY_KEY) === '1');
	let carText = $state(localStorage.getItem(CAR_TEXT_KEY) === '1');
	let shufflePrayers = $state(localStorage.getItem('shufflePrayers') === '1');
	let oldPw = $state('');
	let newPw = $state('');
	let confirmPw = $state('');
	let pwMsg = $state('');
	let pwError = $state(false);
	let busy = $state(false);

	onMount(async () => {
		email = await getEmail();
		keepUnlocked = await getKeepUnlocked();
	});

	function toggleSection(type: string) {
		const on = !isSectionEnabled($readingPrefs, type);
		setReadingSectionEnabled(type, on);
		note(`Reading sections updated.`);
	}

	/* Every toggle on this page was silent, including one that is a network write. */
	let saved = $state('');
	function note(message: string) {
		saved = message;
	}

	async function toggleKeep() {
		keepUnlocked = !keepUnlocked;
		await setKeepUnlocked(keepUnlocked);
		note(keepUnlocked ? 'This device will stay unlocked.' : 'This device will ask for your password.');
	}

	function toggleMusicAuto() {
		musicAuto = !musicAuto;
		localStorage.setItem('musicAuto', musicAuto ? '1' : '0');
		note(musicAuto ? 'Music will start with a session.' : 'Music will wait for you to start it.');
		pushDeviceSettings();
	}

	function toggleCarMusic() {
		carMusic = !carMusic;
		localStorage.setItem('carMusic', carMusic ? '1' : '0');
		note(carMusic ? 'Music will play in the car.' : 'The car will play the voice only.');
		pushDeviceSettings();
	}

	function toggleMusicShuffle() {
		musicShuffle = !musicShuffle;
		localStorage.setItem('musicShuffle', musicShuffle ? '1' : '0');
		note(musicShuffle ? 'Tracks will shuffle.' : 'Tracks will play in order.');
		pushDeviceSettings();
	}

	function chooseTrack() {
		localStorage.setItem('musicTrack', musicTrack);
		note('Music track saved.');
		pushDeviceSettings();
	}

	function toggleTitlesOnly() {
		carTitlesOnly = !carTitlesOnly;
		localStorage.setItem(TITLES_ONLY_KEY, carTitlesOnly ? '1' : '0');
		note(carTitlesOnly ? 'The car will read titles only.' : 'The car will read full prayers.');
		pushDeviceSettings();
	}

	function toggleCarText() {
		carText = !carText;
		localStorage.setItem(CAR_TEXT_KEY, carText ? '1' : '0');
		note(carText ? 'The car screen will show the words being read.' : 'The car screen will show a status line.');
		pushDeviceSettings();
	}

	function toggleShufflePrayers() {
		shufflePrayers = !shufflePrayers;
		localStorage.setItem('shufflePrayers', shufflePrayers ? '1' : '0');
		note(shufflePrayers ? 'The car will shuffle prayers after the reading.' : 'The car will pray in order after the reading.');
		pushDeviceSettings();
	}

	async function submitPassword(e: SubmitEvent) {
		e.preventDefault();
		pwMsg = '';
		pwError = false;
		if (newPw.length < MIN_PASSWORD_LENGTH) {
			pwMsg = `Use at least ${MIN_PASSWORD_LENGTH} characters.`;
			pwError = true;
			return;
		}
		if (newPw !== confirmPw) {
			pwMsg = 'New passwords do not match.';
			pwError = true;
			return;
		}
		busy = true;
		try {
			await changePassword(oldPw, newPw);
			pwMsg = 'Password changed. Other devices have been signed out.';
			oldPw = newPw = confirmPw = '';
		} catch (err) {
			pwError = true;
			pwMsg = err instanceof Error ? err.message : 'Could not change the password.';
		} finally {
			busy = false;
		}
	}

	let ask = $state<Ask | null>(null);

	/* Wiping the keys off this device deserves at least the guard that deleting one archived
	 * prayer gets. If the person relied on "keep me unlocked" and cannot recall their password,
	 * this plus a mislaid recovery phrase is everything they have written, gone. */
	function askSignOut() {
		ask = {
			heading: 'Sign out of Heartfelt on this device?',
			detail:
				'Your prayers stay encrypted on the server. To get back in you will need your password, or your recovery phrase.',
			confirmLabel: 'Sign out',
			run: async () => {
				await logout();
				goto('/login');
			}
		};
	}
</script>

<svelte:head><title>Settings — Heartfelt</title></svelte:head>

<!-- this page had no h1 either: "Settings" was a rubric -->
<p class="rubric">Heartfelt</p>
<h1>Settings</h1>
{#if email}<p class="muted">Signed in as {email}</p>{/if}
<p class="sr-only" role="status">{saved}</p>
<!-- said once, instead of three cards each repeating a variant of "also just this device" -->
<p class="muted small scope-note">
	Everything except daily reading is for this device alone. Reading choices follow your account.
</p>

<div class="card block">
	<h2>This device</h2>
	<label class="check">
		<input type="checkbox" checked={keepUnlocked} onchange={toggleKeep} />
		Keep me unlocked on this device
	</label>
	<p class="muted small">
		On: your prayers open without a password on this device. Off: the key is held in memory only
		and you re-enter your password whenever the app reloads.
	</p>
</div>

<div class="card block">
	<h2>Appearance</h2>
	<fieldset>
		<legend class="sr-only">Appearance</legend>
	{#each THEME_OPTIONS as o (o.theme)}
		<label class="check">
			<input
				type="radio"
				name="theme"
				checked={$theme === o.theme}
				onchange={() => setTheme(o.theme)}
			/>
			{o.label}
		</label>
	{/each}
	</fieldset>
	<p class="muted small">The same icon in the header switches between these too.</p>
</div>

<div class="card block">
	<h2>Music</h2>
	<!-- the radio groups got a fieldset in the last pass and the checkbox groups did not,
	     which left two related checkboxes announced as two unrelated ones -->
	<fieldset>
		<legend class="sr-only">Music</legend>
		<label class="check">
			<input type="checkbox" checked={musicAuto} onchange={toggleMusicAuto} />
			Start music automatically when praying
		</label>
		<label class="check">
			<input type="checkbox" checked={musicShuffle} onchange={toggleMusicShuffle} />
			Shuffle tracks
		</label>
	</fieldset>
	<label class="field">
		Track
		<select bind:value={musicTrack} onchange={chooseTrack}>
			{#each TRACKS as t (t.file)}
				<option value={t.file}>{t.name}</option>
			{/each}
		</select>
	</label>
</div>

{#if hasDeviceSettings()}
	<div class="card block">
		<h2>Android Auto</h2>
		<p class="muted small">
			In the car, play reads each prayer and moves on by itself. While paused, next and previous read one prayer at a time. These switches are also on the car's own Settings screen.
		</p>
		<fieldset>
			<legend class="sr-only">Android Auto</legend>
			<label class="check">
				<input type="checkbox" checked={carMusic} onchange={toggleCarMusic} />
				Play music in the car
			</label>
			<label class="check">
				<input type="checkbox" checked={carTitlesOnly} onchange={toggleTitlesOnly} />
				Read titles only, so passengers do not hear your prayers
			</label>
			<label class="check">
				<input type="checkbox" checked={carText} onchange={toggleCarText} />
				Show the words being read on the car screen
			</label>
			<label class="check">
				<input type="checkbox" checked={shufflePrayers} onchange={toggleShufflePrayers} />
				Shuffle prayers in the car after the daily reading
			</label>
		</fieldset>
		<p class="muted small">
			Android Auto shows only a line or two and may hide it while the car is moving, so the full prayer cannot be shown.
		</p>
		{#if hasKeystore()}
			<button type="button" class="secondary" onclick={() => wipeNativeKey()}>
				Remove key from Android Auto
			</button>
		{/if}
	</div>
{/if}

<div class="card block">
	<h2>Daily reading</h2>
	<fieldset>
		<legend class="muted small reading-legend">On the Today page, show:</legend>
	{#each DAILY_READING_OPTIONS as o (o.mode)}
		<label class="check">
			<input
				type="radio"
				name="daily-reading-mode"
				checked={dailyReadingMode($readingPrefs) === o.mode}
				onchange={() => setDailyReadingMode(o.mode)}
			/>
			{o.label}
		</label>
	{/each}
	</fieldset>

	{#if dailyReadingMode($readingPrefs) !== 'verse'}
		<p class="muted small subsection">
			Which parts of the fuller reading appear. Weekdays follow the daily office (Old
			Testament, psalms, New Testament, Gospel); Sundays follow the Revised Common
			Lectionary (First Reading, Psalm, Second Reading, Gospel).
		</p>
		<fieldset>
			<legend class="sr-only">Sections of the fuller reading</legend>
			{#each READING_SECTIONS as s (s.type)}
				<label class="check">
					<input
						type="checkbox"
						checked={isSectionEnabled($readingPrefs, s.type)}
						onchange={() => toggleSection(s.type)}
					/>
					{s.label}
				</label>
			{/each}
		</fieldset>
	{/if}
</div>

<form class="card block" onsubmit={submitPassword}>
	<h2>Change password</h2>
	<p class="muted small">
		Your prayers stay as they are; only the password that unlocks them changes. Your recovery
		phrase keeps working.
	</p>
	<!-- the one thing here that genuinely cannot be queued, so it says why rather than
	     just fading out -->
	{#if $offline}
		<p class="muted small">Changing your password needs a connection. Everything else works offline.</p>
	{/if}
	<label for="old-pw">Current password</label>
	<input
		id="old-pw"
		type="password"
		bind:value={oldPw}
		autocomplete="current-password"
		required
		disabled={$offline}
		aria-invalid={pwError}
		aria-describedby={pwMsg ? 'pw-msg' : undefined}
	/>
	<label for="new-pw">New password</label>
	<input
		id="new-pw"
		type="password"
		bind:value={newPw}
		autocomplete="new-password"
		required
		disabled={$offline}
		aria-invalid={pwError}
		aria-describedby={pwMsg ? 'pw-msg' : undefined}
	/>
	<label for="confirm-pw">Confirm new password</label>
	<input
		id="confirm-pw"
		type="password"
		bind:value={confirmPw}
		autocomplete="new-password"
		required
		disabled={$offline}
		aria-invalid={pwError}
		aria-describedby={pwMsg ? 'pw-msg' : undefined}
	/>
	{#if pwMsg}
		<p id="pw-msg" class={pwError ? 'error' : 'ok'} role={pwError ? 'alert' : 'status'}>{pwMsg}</p>
	{/if}
	<div class="actions">
		<button type="submit" disabled={busy || $offline}>{busy ? 'Changing…' : 'Change password'}</button>
	</div>
</form>

<div class="card block">
	<h2>Sign out</h2>
	<p class="muted small">Signing out removes your prayers and keys from this device.</p>
	<button class="danger" onclick={askSignOut}>Sign out</button>
</div>

<ConfirmDialog bind:ask />

<style>
	.field {
		display: flex;
		flex-direction: column;
		gap: 0.25rem;
		margin-top: 0.75rem;
	}
	h1 {
		font-size: 1.6rem;
		margin-bottom: 0.35rem;
	}

	.scope-note {
		margin: 0.35rem 0 0;
	}

	fieldset {
		border: 0;
		padding: 0;
		margin: 0;
		min-inline-size: 0;
	}

	.reading-legend {
		padding: 0;
	}

	.block {
		margin-top: 1rem;
	}

	/* a card heading, not a page heading: promoted from h3 to h2 to close the h1-to-h3
	 * gap, and held at the title size so nothing looks louder than it is */
	.block h2 {
		font-size: 1.15rem;
		margin-bottom: 0.35rem;
	}

	.check {
		display: flex;
		gap: 0.5rem;
		align-items: baseline;
		min-height: 2.75rem;
		font-weight: 500;
		color: var(--ink);
		margin-top: 0.5rem;
	}

	.check input {
		width: auto;
	}

	.small {
		font-size: 0.85rem;
	}

	.subsection {
		margin-top: 1rem;
		padding-top: 0.75rem;
		border-top: 1px solid var(--linen-deep);
	}

	.ok {
		color: var(--affirm);
		font-size: 0.9rem;
		margin: 0.75rem 0 0;
	}

	.actions {
		margin-top: 1rem;
	}
</style>
