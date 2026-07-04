import { json } from '@sveltejs/kit';
import type { RequestHandler } from './$types';
import { db, isB64, isUuid } from '$lib/server/auth';

const COLOR = /^#[0-9a-f]{6}$/;

export const PUT: RequestHandler = async ({ request, params, locals, platform }) => {
	const d1 = db(platform);
	if (!isUuid(params.id)) return json({ error: 'invalid id' }, { status: 400 });
	const body = (await request.json().catch(() => null)) as Record<string, unknown> | null;
	if (!body || !isB64(body.nameCt, 1024) || typeof body.color !== 'string' || !COLOR.test(body.color)) {
		return json({ error: 'invalid fields' }, { status: 400 });
	}
	await d1
		.prepare('UPDATE tags SET name_ct = ?, color = ? WHERE id = ? AND user_id = ?')
		.bind(body.nameCt, body.color, params.id, locals.userId)
		.run();
	return json({ ok: true });
};

export const DELETE: RequestHandler = async ({ params, locals, platform }) => {
	const d1 = db(platform);
	if (!isUuid(params.id)) return json({ error: 'invalid id' }, { status: 400 });
	await d1.prepare('DELETE FROM tags WHERE id = ? AND user_id = ?').bind(params.id, locals.userId).run();
	return json({ ok: true });
};
