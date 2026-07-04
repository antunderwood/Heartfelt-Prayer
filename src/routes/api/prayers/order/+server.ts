import { json } from '@sveltejs/kit';
import type { RequestHandler } from './$types';
import { db, isUuid } from '$lib/server/auth';

/** Full ordered id list -> positions 0..n-1. Integer reindex, one batch. */
export const PUT: RequestHandler = async ({ request, locals, platform }) => {
	const d1 = db(platform);
	const body = (await request.json().catch(() => null)) as { orderedIds?: unknown } | null;
	if (
		!body ||
		!Array.isArray(body.orderedIds) ||
		body.orderedIds.length > 5000 ||
		!(body.orderedIds as unknown[]).every(isUuid)
	) {
		return json({ error: 'invalid fields' }, { status: 400 });
	}
	await d1.batch(
		(body.orderedIds as string[]).map((id, i) =>
			d1.prepare('UPDATE prayers SET position = ? WHERE id = ? AND user_id = ?').bind(i, id, locals.userId)
		)
	);
	return json({ ok: true });
};
