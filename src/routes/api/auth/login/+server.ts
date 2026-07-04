import { json } from '@sveltejs/kit';
import type { RequestHandler } from './$types';
import {
	createSession,
	db,
	hashAuthKey,
	isB64,
	isEmail,
	SESSION_COOKIE,
	sessionCookieOpts,
	timingSafeEqualB64
} from '$lib/server/auth';

export const POST: RequestHandler = async ({ request, platform, cookies }) => {
	const d1 = db(platform);
	const body = await request.json().catch(() => null) as Record<string, unknown> | null;
	if (!body || !isEmail(body.email) || !isB64(body.authKey, 64)) {
		return json({ error: 'invalid fields' }, { status: 400 });
	}

	const row = await d1
		.prepare('SELECT id, auth_salt, auth_hash, wrapped_ak_pw FROM users WHERE email = ?')
		.bind((body.email as string).trim().toLowerCase())
		.first<{ id: string; auth_salt: string; auth_hash: string; wrapped_ak_pw: string }>();

	// hash even when the user is unknown to keep timing comparable
	const candidate = await hashAuthKey(body.authKey as string, row?.auth_salt ?? 'AAAAAAAAAAAAAAAAAAAAAA==');
	if (!row || !timingSafeEqualB64(candidate, row.auth_hash)) {
		return json({ error: 'invalid credentials' }, { status: 401 });
	}

	const { token, expiresAt } = await createSession(d1, row.id);
	cookies.set(SESSION_COOKIE, token, sessionCookieOpts(expiresAt));
	return json({ wrappedAkPw: row.wrapped_ak_pw });
};
