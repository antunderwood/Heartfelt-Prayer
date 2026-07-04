import { json } from '@sveltejs/kit';
import type { RequestHandler } from './$types';
import { db, isB64, isUuid } from '$lib/server/auth';

/** Update a set's name and/or its full membership + order in one call. */
export const PUT: RequestHandler = async ({ request, params, locals, platform }) => {
	const d1 = db(platform);
	if (!isUuid(params.id)) return json({ error: 'invalid id' }, { status: 400 });
	const body = (await request.json().catch(() => null)) as Record<string, unknown> | null;
	if (!body) return json({ error: 'invalid body' }, { status: 400 });

	const owned = await d1
		.prepare('SELECT 1 FROM prayer_sets WHERE id = ? AND user_id = ?')
		.bind(params.id, locals.userId)
		.first();
	if (!owned) return json({ error: 'not found' }, { status: 404 });

	const stmts = [];
	if (body.nameCt !== undefined) {
		if (!isB64(body.nameCt, 1024)) return json({ error: 'invalid nameCt' }, { status: 400 });
		stmts.push(
			d1.prepare('UPDATE prayer_sets SET name_ct = ? WHERE id = ? AND user_id = ?').bind(body.nameCt, params.id, locals.userId)
		);
	}
	if (body.prayerIds !== undefined) {
		if (
			!Array.isArray(body.prayerIds) ||
			body.prayerIds.length > 5000 ||
			!(body.prayerIds as unknown[]).every(isUuid)
		) {
			return json({ error: 'invalid prayerIds' }, { status: 400 });
		}
		stmts.push(d1.prepare('DELETE FROM set_prayers WHERE set_id = ?').bind(params.id));
		(body.prayerIds as string[]).forEach((prayerId, i) => {
			stmts.push(
				d1
					.prepare(
						'INSERT INTO set_prayers (set_id, prayer_id, position) SELECT ?, id, ? FROM prayers WHERE id = ? AND user_id = ?'
					)
					.bind(params.id, i, prayerId, locals.userId)
			);
		});
	}
	if (stmts.length > 0) await d1.batch(stmts);
	return json({ ok: true });
};

export const DELETE: RequestHandler = async ({ params, locals, platform }) => {
	const d1 = db(platform);
	if (!isUuid(params.id)) return json({ error: 'invalid id' }, { status: 400 });
	await d1.prepare('DELETE FROM prayer_sets WHERE id = ? AND user_id = ?').bind(params.id, locals.userId).run();
	return json({ ok: true });
};
