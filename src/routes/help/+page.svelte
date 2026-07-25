<script lang="ts">
</script>

<svelte:head><title>Help — Heartfelt</title></svelte:head>

<p class="rubric">Guide</p>
<h1>Using Heartfelt</h1>
<p class="muted intro">
	Heartfelt is a private prayer list. Everything you write is encrypted before it leaves your
	device, so nobody else, not those who host this app, can read it.
</p>

<section class="card block">
	<h2>Today</h2>
	<p>
		The first page you see each day. It shows a verse of the day and, underneath, the fuller
		daily Bible reading (which section you get is your choice, see Settings below). Below that
		sits a shortcut into "Pray now" for whatever is on your list.
	</p>
</section>

<section class="card block">
	<h2>Prayers</h2>
	<p>Your prayer list lives here.</p>
	<ul>
		<li><strong>Add a prayer</strong> with a title and, optionally, a longer note.</li>
		<li>
			<strong>Tags</strong> are coloured labels ("Family", "Work") you create as you go. Tap a tag
			to filter the list down to just that tag.
		</li>
		<li>
			<strong>Sets</strong> group prayers together, for example a fixed order you like to pray
			through each morning. A prayer can belong to more than one set.
		</li>
		<li>
			<strong>Reorder</strong> by dragging the handle at the left of a prayer, or by selecting it
			with the keyboard and using the up and down arrow keys.
		</li>
		<li>
			<strong>Archive</strong> puts a prayer aside without deleting it; archived prayers have
			their own view and can be restored or deleted for good from there.
		</li>
		<li>
			<strong>Edit, archive, mark answered</strong> and the rest live behind the ⋯ button at the
			right of each prayer, so the list stays quiet until you need them.
		</li>
	</ul>
</section>

<section class="card block">
	<h2>Pray now</h2>
	<p>
		A focused, one-at-a-time view for going through prayers: all of them, one set, or one tag,
		in order or shuffled. Move between prayers with the on-screen buttons, the arrow keys, or by
		swiping. Mark a prayer answered right from here, with an optional note on how; the prayer
		and your note are held on screen until you choose to move on. If you are interrupted, the
		session picks up where you left it.
	</p>
	<p>
		Quiet instrumental music can play while you pray. The small player at the foot of the page
		picks the track, starts and pauses it, sets the volume, and shows how far through the track
		is; when a track ends the next one follows (at random, if you have turned on shuffling in
		Settings), and your choice and volume are remembered on this device. The music fades out
		when a session ends. It comes from
		<a href="https://pixabay.com/music/" target="_blank" rel="noopener">Pixabay</a>.
	</p>
</section>

<section class="card block">
	<h2>Answered</h2>
	<p>
		A record of everything marked answered, newest first, each with its date and note. Marked
		the wrong prayer, or want to keep praying for it? Unmark it and it returns to your active
		list.
	</p>
</section>

<section class="card block">
	<h2>Settings</h2>
	<ul>
		<li>
			<strong>Appearance:</strong> match this device, or force light/dark. The same choice is one
			tap away from the sun/moon icon in the header, next to this help icon.
		</li>
		<li>
			<strong>Daily reading:</strong> choose whether Today shows the verse of the day, the fuller
			reading, or both, and which sections of the fuller reading appear.
		</li>
		<li>
			<strong>Music:</strong> start music automatically whenever a prayer session begins, and
			shuffle the tracks. Both off unless you turn them on, and this device only; the player on
			the Pray page works either way.
		</li>
		<li>
			<strong>Keep me unlocked:</strong> on this device only. On, your prayers open without a
			password each visit. Off, you enter your password whenever the app reloads.
		</li>
		<li><strong>Change password</strong> and <strong>sign out</strong> are also here.</li>
	</ul>
</section>

<section class="card block">
	<h2>Privacy and your recovery phrase</h2>
	<p>
		Your prayers are end-to-end encrypted: they are locked and unlocked with keys derived from
		your password, entirely on your own device. Nobody with access to the server can read them.
	</p>
	<p>
		That privacy has one consequence worth knowing: if you forget your password, the twelve-word
		recovery phrase you were given at signup is the <strong>only</strong> way back in. Losing both
		the password and the phrase means the prayers are gone for good, by design. Keep the phrase
		somewhere safe.
	</p>
</section>

<section class="card block">
	<h2>Install and offline</h2>
	<p>
		Heartfelt can be installed like an app, from your browser's "Add to Home Screen" or "Install"
		option. Once installed, or even just visited before, your prayers stay readable offline, and
		anything you add or change is kept on the device and sent the moment you are back online. The
		one exception is changing your password, which needs a connection at the time.
	</p>
</section>

<style>
	h1 {
		font-size: 1.6rem;
		margin-bottom: 0.5rem;
	}

	.intro {
		margin-bottom: 1.5rem;
	}

	.block {
		margin-bottom: 1rem;
	}

	/* the Title step, as in Settings: this was 1.05rem, which is the citation size */
	.block h2 {
		font-size: 1.15rem;
		margin: 0 0 0.5rem;
	}

	.block p {
		margin: 0 0 0.5rem;
	}

	.block p:last-child {
		margin-bottom: 0;
	}

	.block ul {
		margin: 0;
		padding-left: 1.2rem;
		display: grid;
		gap: 0.4rem;
	}
</style>
