import { json } from '@sveltejs/kit';
import type { RequestHandler } from './$types';
import {
	b64,
	createSession,
	db,
	hashAuthKey,
	isB64,
	isEmail,
	SESSION_COOKIE,
	sessionCookieOpts
} from '$lib/server/auth';

export const POST: RequestHandler = async ({ request, platform, cookies }) => {
	const d1 = db(platform);
	const body = await request.json().catch(() => null) as Record<string, unknown> | null;
	if (!body) return json({ error: 'invalid body' }, { status: 400 });

	const { email, kdfIterations, kdfSalt, authKey, recoverySalt, recoveryAuthKey, wrappedAkPw, wrappedAkRec } = body;
	if (
		!isEmail(email) ||
		typeof kdfIterations !== 'number' ||
		kdfIterations < 100_000 ||
		kdfIterations > 5_000_000 ||
		!isB64(kdfSalt, 64) ||
		!isB64(authKey, 64) ||
		!isB64(recoverySalt, 64) ||
		!isB64(recoveryAuthKey, 64) ||
		!isB64(wrappedAkPw, 256) ||
		!isB64(wrappedAkRec, 256)
	) {
		return json({ error: 'invalid fields' }, { status: 400 });
	}

	const authSalt = b64(crypto.getRandomValues(new Uint8Array(16)));
	const userId = crypto.randomUUID();
	try {
		await d1
			.prepare(
				`INSERT INTO users (id, email, kdf_iterations, kdf_salt, auth_salt, auth_hash,
					recovery_salt, recovery_auth_hash, wrapped_ak_pw, wrapped_ak_rec, created_at)
				 VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`
			)
			.bind(
				userId,
				(email as string).trim().toLowerCase(),
				kdfIterations,
				kdfSalt,
				authSalt,
				await hashAuthKey(authKey as string, authSalt),
				recoverySalt,
				await hashAuthKey(recoveryAuthKey as string, authSalt),
				wrappedAkPw,
				wrappedAkRec,
				Date.now()
			)
			.run();
	} catch (e) {
		if (String(e).includes('UNIQUE')) return json({ error: 'email already registered' }, { status: 409 });
		throw e;
	}

	const { token, expiresAt } = await createSession(d1, userId);
	cookies.set(SESSION_COOKIE, token, sessionCookieOpts(expiresAt));
	return json({ ok: true });
};
