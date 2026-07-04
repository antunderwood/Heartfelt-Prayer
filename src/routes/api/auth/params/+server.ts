import { json } from '@sveltejs/kit';
import type { RequestHandler } from './$types';
import { db, fakeSalt, isEmail } from '$lib/server/auth';

/** KDF parameters for an email. Unknown emails get deterministic fake salts so
 *  account existence cannot be probed from this endpoint. */
export const GET: RequestHandler = async ({ url, platform }) => {
	const d1 = db(platform);
	const email = (url.searchParams.get('email') ?? '').trim().toLowerCase();
	if (!isEmail(email)) return json({ error: 'invalid email' }, { status: 400 });

	const row = await d1
		.prepare('SELECT kdf_salt, kdf_iterations, recovery_salt FROM users WHERE email = ?')
		.bind(email)
		.first<{ kdf_salt: string; kdf_iterations: number; recovery_salt: string }>();

	if (row) {
		return json({ kdfSalt: row.kdf_salt, kdfIterations: row.kdf_iterations, recoverySalt: row.recovery_salt });
	}
	const secret = platform!.env.ENUM_SECRET;
	return json({
		kdfSalt: await fakeSalt(secret, email, 'kdf'),
		kdfIterations: 600_000,
		recoverySalt: await fakeSalt(secret, email, 'rec')
	});
};
