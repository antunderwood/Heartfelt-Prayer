import { json } from '@sveltejs/kit';
import type { RequestHandler } from './$types';
import { db, isB64, isUuid } from '$lib/server/auth';

export const POST: RequestHandler = async ({ request, locals, platform }) => {
	const d1 = db(platform);
	const body = (await request.json().catch(() => null)) as Record<string, unknown> | null;
	if (
		!body ||
		!isUuid(body.id) ||
		!isB64(body.wrappedDek, 256) ||
		!isB64(body.ciphertext, 100_000) ||
		typeof body.position !== 'number' ||
		!Array.isArray(body.tagIds) ||
		body.tagIds.length > 100 ||
		!(body.tagIds as unknown[]).every(isUuid)
	) {
		return json({ error: 'invalid fields' }, { status: 400 });
	}
	const now = Date.now();
	const stmts = [
		d1
			.prepare(
				'INSERT INTO prayers (id, user_id, wrapped_dek, ciphertext, position, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)'
			)
			.bind(body.id, locals.userId, body.wrappedDek, body.ciphertext, body.position, now, now),
		...(body.tagIds as string[]).map((tagId) =>
			d1
				.prepare(
					'INSERT INTO prayer_tags (prayer_id, tag_id) SELECT ?, id FROM tags WHERE id = ? AND user_id = ?'
				)
				.bind(body.id, tagId, locals.userId)
		)
	];
	await d1.batch(stmts);
	return json({ ok: true });
};
