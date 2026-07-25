<script lang="ts" module>
	export interface Ask {
		heading: string;
		detail: string;
		confirmLabel: string;
		run: () => Promise<void> | void;
	}
</script>

<script lang="ts">
	/* The one confirmation surface in the app. Native <dialog> with showModal(), so the focus
	 * trap and Escape are the platform's rather than ours, and shared rather than per-page: it
	 * lived inside /prayers, which is how Sign out (the single most destructive button in the
	 * product) ended up with no confirmation at all while deleting one archived prayer had one.
	 *
	 * Cancel comes first in the DOM deliberately. showModal() focuses the first focusable
	 * child, so with the destructive button first, opening the safety mechanism and pressing
	 * Enter destroyed the thing it was protecting. */
	let { ask = $bindable() }: { ask: Ask | null } = $props();

	let dialogEl = $state<HTMLDialogElement>();

	$effect(() => {
		if (ask) dialogEl?.showModal();
		else dialogEl?.close();
	});

	async function confirmAsk() {
		const pending = ask;
		ask = null;
		await pending?.run();
	}
</script>

<dialog
	bind:this={dialogEl}
	class="confirm"
	aria-labelledby="confirm-heading"
	onclose={() => (ask = null)}
>
	{#if ask}
		<h2 id="confirm-heading">{ask.heading}</h2>
		<p class="muted">{ask.detail}</p>
		<div class="confirm-actions">
			<button class="quiet" onclick={() => (ask = null)}>Cancel</button>
			<button class="danger" onclick={confirmAsk}>{ask.confirmLabel}</button>
		</div>
	{/if}
</dialog>

<style>
	.confirm {
		border: none;
		border-radius: var(--radius);
		background: var(--paper);
		color: var(--ink);
		box-shadow: var(--shadow);
		padding: 1.25rem 1.35rem;
		width: min(24rem, calc(100vw - 2rem));
	}

	.confirm::backdrop {
		background: #23294699;
	}

	.confirm h2 {
		font-family: var(--display);
		font-size: 1.15rem;
		font-weight: 550;
		line-height: 1.2;
		margin: 0 0 0.35rem;
	}

	.confirm .muted {
		margin: 0;
	}

	.confirm-actions {
		display: flex;
		flex-wrap: wrap;
		gap: 0.5rem;
		margin-top: 1.25rem;
	}
</style>
