import { json } from '@sveltejs/kit';
import type { RequestHandler } from './$types';
import {
	createSession,
	db,
	deleteAllSessions,
	hashAuthKey,
	isB64,
	SESSION_COOKIE,
	sessionCookieOpts,
	timingSafeEqualB64
} from '$lib/server/auth';

/** Change password: verify the old auth key, store new KDF material.
 *  The account key itself is unchanged, so content and the recovery wrap are untouched. */
export const POST: RequestHandler = async ({ request, locals, platform, cookies }) => {
	if (!locals.userId || locals.resetOnly) return json({ error: 'unauthorised' }, { status: 401 });
	const d1 = db(platform);
	const body = (await request.json().catch(() => null)) as Record<string, unknown> | null;
	if (
		!body ||
		!isB64(body.oldAuthKey, 64) ||
		!isB64(body.kdfSalt, 64) ||
		typeof body.kdfIterations !== 'number' ||
		body.kdfIterations < 100_000 ||
		body.kdfIterations > 5_000_000 ||
		!isB64(body.newAuthKey, 64) ||
		!isB64(body.wrappedAkPw, 256)
	) {
		return json({ error: 'invalid fields' }, { status: 400 });
	}

	const user = await d1
		.prepare('SELECT auth_salt, auth_hash FROM users WHERE id = ?')
		.bind(locals.userId)
		.first<{ auth_salt: string; auth_hash: string }>();
	if (!user) return json({ error: 'unauthorised' }, { status: 401 });

	const candidate = await hashAuthKey(body.oldAuthKey as string, user.auth_salt);
	if (!timingSafeEqualB64(candidate, user.auth_hash)) {
		return json({ error: 'current password is not right' }, { status: 401 });
	}

	await d1
		.prepare('UPDATE users SET kdf_salt = ?, kdf_iterations = ?, auth_hash = ?, wrapped_ak_pw = ? WHERE id = ?')
		.bind(
			body.kdfSalt,
			body.kdfIterations,
			await hashAuthKey(body.newAuthKey as string, user.auth_salt),
			body.wrappedAkPw,
			locals.userId
		)
		.run();
	await deleteAllSessions(d1, locals.userId);
	const { token, expiresAt } = await createSession(d1, locals.userId);
	cookies.set(SESSION_COOKIE, token, sessionCookieOpts(expiresAt));
	return json({ ok: true });
};
