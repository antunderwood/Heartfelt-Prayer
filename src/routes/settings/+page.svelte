<script lang="ts">
	import { onMount } from 'svelte';
	import { goto } from '$app/navigation';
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
	let musicShuffle = $state(localStorage.getItem('musicShuffle') === '1');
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
		setReadingSectionEnabled(type, !isSectionEnabled($readingPrefs, type));
	}

	async function toggleKeep() {
		keepUnlocked = !keepUnlocked;
		await setKeepUnlocked(keepUnlocked);
	}

	function toggleMusicAuto() {
		musicAuto = !musicAuto;
		localStorage.setItem('musicAuto', musicAuto ? '1' : '0');
	}

	function toggleMusicShuffle() {
		musicShuffle = !musicShuffle;
		localStorage.setItem('musicShuffle', musicShuffle ? '1' : '0');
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

	async function signOut() {
		await logout();
		goto('/login');
	}
</script>

<svelte:head><title>Settings — Heartfelt</title></svelte:head>

<p class="rubric">Settings</p>
{#if email}<p class="muted">Signed in as {email}</p>{/if}

<div class="card block">
	<h3>This device</h3>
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
	<h3>Appearance</h3>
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
	<p class="muted small">
		Also just this device, like the unlock setting above. The same icon in the header switches
		between these too.
	</p>
</div>

<div class="card block">
	<h3>Music</h3>
	<label class="check">
		<input type="checkbox" checked={musicAuto} onchange={toggleMusicAuto} />
		Start music automatically when praying
	</label>
	<label class="check">
		<input type="checkbox" checked={musicShuffle} onchange={toggleMusicShuffle} />
		Shuffle tracks
	</label>
	<p class="muted small">
		Also just this device. Either way, the player on the Pray page can start or stop the music
		during any session.
	</p>
</div>

<div class="card block">
	<h3>Daily reading</h3>
	<p class="muted small">On the Today page, show:</p>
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

	{#if dailyReadingMode($readingPrefs) !== 'verse'}
		<p class="muted small subsection">
			Which parts of the fuller reading appear. Weekdays follow the daily office (Old
			Testament, psalms, New Testament, Gospel); Sundays follow the Revised Common
			Lectionary (First Reading, Psalm, Second Reading, Gospel).
		</p>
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
	{/if}
</div>

<form class="card block" onsubmit={submitPassword}>
	<h3>Change password</h3>
	<p class="muted small">
		Your prayers stay as they are; only the password that unlocks them changes. Your recovery
		phrase keeps working.
	</p>
	<label for="old-pw">Current password</label>
	<input id="old-pw" type="password" bind:value={oldPw} autocomplete="current-password" required disabled={$offline} />
	<label for="new-pw">New password</label>
	<input id="new-pw" type="password" bind:value={newPw} autocomplete="new-password" required disabled={$offline} />
	<label for="confirm-pw">Confirm new password</label>
	<input id="confirm-pw" type="password" bind:value={confirmPw} autocomplete="new-password" required disabled={$offline} />
	{#if pwMsg}<p class={pwError ? 'error' : 'ok'}>{pwMsg}</p>{/if}
	<div class="actions">
		<button type="submit" disabled={busy || $offline}>{busy ? 'Changing…' : 'Change password'}</button>
	</div>
</form>

<div class="card block">
	<h3>Sign out</h3>
	<p class="muted small">Signing out removes your prayers and keys from this device.</p>
	<button class="danger" onclick={signOut}>Sign out</button>
</div>

<style>
	.block {
		margin-top: 1rem;
	}

	.block h3 {
		margin-bottom: 0.35rem;
	}

	.check {
		display: flex;
		gap: 0.5rem;
		align-items: baseline;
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
		color: #3e6b4f;
		font-size: 0.9rem;
		margin: 0.75rem 0 0;
	}

	.actions {
		margin-top: 1rem;
	}
</style>
