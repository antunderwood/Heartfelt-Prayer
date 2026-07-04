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
	if (path.startsWith('/api/') && !path.startsWith('/api/auth/')) {
		if (!event.locals.userId || event.locals.resetOnly) {
			return json({ error: 'unauthorised' }, { status: 401 });
		}
	}

	return resolve(event);
};
