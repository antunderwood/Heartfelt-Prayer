import type { Handle } from '@sveltejs/kit';
import { json } from '@sveltejs/kit';
import { getSession, SESSION_COOKIE } from '$lib/server/auth';

export const handle: Handle = async ({ event, resolve }) => {
	event.locals.userId = null;
	event.locals.resetOnly = false;

	const token = event.cookies.get(SESSION_COOKIE);
	if (token && event.platform?.env?.DB) {
		const session = await getSession(event.platform.env.DB, token);
		if (session) {
			event.locals.userId = session.userId;
			event.locals.resetOnly = session.resetOnly;
		}
	}

	const path = event.url.pathname;
	// /api/reading is public scripture text with no user data. The Android Auto service fetches it
	// with no session cookie when the phone app has not been opened today, so it must not need one.
	const isPublic = path.startsWith('/api/auth/') || path === '/api/reading';
	if (path.startsWith('/api/') && !isPublic) {
		if (!event.locals.userId || event.locals.resetOnly) {
			return json({ error: 'unauthorised' }, { status: 401 });
		}
	}

	return resolve(event);
};
