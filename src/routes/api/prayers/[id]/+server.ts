import { json } from '@sveltejs/kit';
import type { RequestHandler } from './$types';
import { db, isB64, isUuid } from '$lib/server/auth';

export const PUT: RequestHandler = async ({ request, params, locals, platform }) => {
	const d1 = db(platform);
	if (!isUuid(params.id)) return json({ error: 'invalid id' }, { status: 400 });
	const body = (await request.json().catch(() => null)) as Record<string, unknown> | null;
	if (!body) return json({ error: 'invalid body' }, { status: 400 });

	const owned = await d1
		.prepare('SELECT 1 FROM prayers WHERE id = ? AND user_id = ?')
		.bind(params.id, locals.userId)
		.first();
	if (!owned) return json({ error: 'not found' }, { status: 404 });

	const fields: string[] = [];
	const values: unknown[] = [];
	if (body.ciphertext !== undefined) {
		if (!isB64(body.ciphertext, 100_000)) return json({ error: 'invalid ciphertext' }, { status: 400 });
		fields.push('ciphertext = ?');
		values.push(body.ciphertext);
	}
	if (body.answeredAt !== undefined) {
		if (body.answeredAt !== null && typeof body.answeredAt !== 'number')
			return json({ error: 'invalid answeredAt' }, { status: 400 });
		fields.push('answered_at = ?');
		values.push(body.answeredAt);
	}
	if (body.archived !== undefined) {
		if (typeof body.archived !== 'boolean') return json({ error: 'invalid archived' }, { status: 400 });
		fields.push('archived = ?');
		values.push(body.archived ? 1 : 0);
	}

	const stmts = [];
	if (fields.length > 0) {
		fields.push('updated_at = ?');
		values.push(Date.now());
		stmts.push(
			d1.prepare(`UPDATE prayers SET ${fields.join(', ')} WHERE id = ? AND user_id = ?`).bind(...values, params.id, locals.userId)
		);
	}
	if (body.tagIds !== undefined) {
		if (!Array.isArray(body.tagIds) || body.tagIds.length > 100 || !(body.tagIds as unknown[]).every(isUuid))
			return json({ error: 'invalid tagIds' }, { status: 400 });
		stmts.push(d1.prepare('DELETE FROM prayer_tags WHERE prayer_id = ?').bind(params.id));
		for (const tagId of body.tagIds as string[]) {
			stmts.push(
				d1
					.prepare(
						'INSERT INTO prayer_tags (prayer_id, tag_id) SELECT ?, id FROM tags WHERE id = ? AND user_id = ?'
					)
					.bind(params.id, tagId, locals.userId)
			);
		}
	}
	if (stmts.length > 0) await d1.batch(stmts);
	return json({ ok: true });
};

export const DELETE: RequestHandler = async ({ params, locals, platform }) => {
	const d1 = db(platform);
	if (!isUuid(params.id)) return json({ error: 'invalid id' }, { status: 400 });
	await d1.prepare('DELETE FROM prayers WHERE id = ? AND user_id = ?').bind(params.id, locals.userId).run();
	return json({ ok: true });
};
