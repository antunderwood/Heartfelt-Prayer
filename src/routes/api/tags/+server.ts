import { json } from '@sveltejs/kit';
import type { RequestHandler } from './$types';
import { db, isB64, isUuid } from '$lib/server/auth';

const COLOR = /^#[0-9a-f]{6}$/;

export const POST: RequestHandler = async ({ request, locals, platform }) => {
	const d1 = db(platform);
	const body = (await request.json().catch(() => null)) as Record<string, unknown> | null;
	if (!body || !isUuid(body.id) || !isB64(body.nameCt, 1024) || typeof body.color !== 'string' || !COLOR.test(body.color)) {
		return json({ error: 'invalid fields' }, { status: 400 });
	}
	await d1
		.prepare('INSERT INTO tags (id, user_id, name_ct, color, created_at) VALUES (?, ?, ?, ?, ?)')
		.bind(body.id, locals.userId, body.nameCt, body.color, Date.now())
		.run();
	return json({ ok: true });
};
