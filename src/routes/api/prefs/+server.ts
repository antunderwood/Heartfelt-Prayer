import { json } from '@sveltejs/kit';
import type { RequestHandler } from './$types';
import { db } from '$lib/server/auth';

function isPrefsMap(v: unknown): v is Record<string, boolean> {
	if (typeof v !== 'object' || v === null || Array.isArray(v)) return false;
	const entries = Object.entries(v as Record<string, unknown>);
	if (entries.length > 50) return false;
	return entries.every(([k, val]) => typeof k === 'string' && k.length <= 50 && typeof val === 'boolean');
}

/** Non-sensitive UI preferences (currently just which reading sections show), synced
 *  in plaintext across a user's devices, same as tag colours and positions. */
export const PUT: RequestHandler = async ({ request, locals, platform }) => {
	const d1 = db(platform);
	const body = (await request.json().catch(() => null)) as Record<string, unknown> | null;
	if (!body || !isPrefsMap(body.readingSections)) {
		return json({ error: 'invalid fields' }, { status: 400 });
	}
	await d1
		.prepare('UPDATE users SET reading_prefs = ? WHERE id = ?')
		.bind(JSON.stringify(body.readingSections), locals.userId)
		.run();
	return json({ ok: true });
};
