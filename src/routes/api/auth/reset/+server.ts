import { json } from '@sveltejs/kit';
import type { RequestHandler } from './$types';
import {
	createSession,
	db,
	deleteAllSessions,
	hashAuthKey,
	isB64,
	isEmail,
	SESSION_COOKIE,
	sessionCookieOpts,
	timingSafeEqualB64
} from '$lib/server/auth';

/**
 * Recovery-phrase password reset, two steps:
 *  1. {email, recoveryAuthKey} -> verify, issue a 15-minute reset-only session,
 *     return wrapped_ak_rec so the client can unwrap the account key.
 *  2. {kdfSalt, kdfIterations, authKey, wrappedAkPw} with the reset session ->
 *     store the new password material, invalidate every session, start a fresh one.
 */
export const POST: RequestHandler = async ({ request, locals, platform, cookies }) => {
	const d1 = db(platform);
	const body = (await request.json().catch(() => null)) as Record<string, unknown> | null;
	if (!body) return json({ error: 'invalid body' }, { status: 400 });

	// step 1: phrase verification
	if (body.recoveryAuthKey !== undefined) {
		if (!isEmail(body.email) || !isB64(body.recoveryAuthKey, 64)) {
			return json({ error: 'invalid fields' }, { status: 400 });
		}
		const row = await d1
			.prepare('SELECT id, auth_salt, recovery_auth_hash, wrapped_ak_rec FROM users WHERE email = ?')
			.bind((body.email as string).trim().toLowerCase())
			.first<{ id: string; auth_salt: string; recovery_auth_hash: string; wrapped_ak_rec: string }>();
		const candidate = await hashAuthKey(
			body.recoveryAuthKey as string,
			row?.auth_salt ?? 'AAAAAAAAAAAAAAAAAAAAAA=='
		);
		if (!row || !timingSafeEqualB64(candidate, row.recovery_auth_hash)) {
			return json({ error: 'that recovery phrase does not match' }, { status: 401 });
		}
		const { token, expiresAt } = await createSession(d1, row.id, { resetOnly: true, ttlMs: 15 * 60_000 });
		cookies.set(SESSION_COOKIE, token, sessionCookieOpts(expiresAt));
		return json({ wrappedAkRec: row.wrapped_ak_rec });
	}

	// step 2: store new password material (requires the reset-only session)
	if (!locals.userId || !locals.resetOnly) return json({ error: 'unauthorised' }, { status: 401 });
	if (
		!isB64(body.kdfSalt, 64) ||
		typeof body.kdfIterations !== 'number' ||
		body.kdfIterations < 100_000 ||
		body.kdfIterations > 5_000_000 ||
		!isB64(body.authKey, 64) ||
		!isB64(body.wrappedAkPw, 256)
	) {
		return json({ error: 'invalid fields' }, { status: 400 });
	}
	const user = await d1
		.prepare('SELECT auth_salt FROM users WHERE id = ?')
		.bind(locals.userId)
		.first<{ auth_salt: string }>();
	if (!user) return json({ error: 'unauthorised' }, { status: 401 });

	await d1
		.prepare('UPDATE users SET kdf_salt = ?, kdf_iterations = ?, auth_hash = ?, wrapped_ak_pw = ? WHERE id = ?')
		.bind(
			body.kdfSalt,
			body.kdfIterations,
			await hashAuthKey(body.authKey as string, user.auth_salt),
			body.wrappedAkPw,
			locals.userId
		)
		.run();
	await deleteAllSessions(d1, locals.userId);
	const { token, expiresAt } = await createSession(d1, locals.userId);
	cookies.set(SESSION_COOKIE, token, sessionCookieOpts(expiresAt));
	return json({ ok: true });
};
