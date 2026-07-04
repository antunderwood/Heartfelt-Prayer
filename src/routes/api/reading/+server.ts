import { json } from '@sveltejs/kit';
import type { RequestHandler } from './$types';
import { db } from '$lib/server/auth';
import { getDailyReading } from '$lib/server/reading';

/** Daily reading for the client's local date. Returns {readings: null} on any
 *  upstream failure; this endpoint must never break the prayer list. */
export const GET: RequestHandler = async ({ url, platform }) => {
	const date = url.searchParams.get('date') ?? '';
	if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) return json({ error: 'invalid date' }, { status: 400 });
	// client clocks are trusted only within 2 days of server UTC (timezones + drift)
	const diff = Math.abs(new Date(date + 'T00:00:00Z').getTime() - Date.now());
	if (Number.isNaN(diff) || diff > 2 * 86_400_000) return json({ error: 'invalid date' }, { status: 400 });

	return json({ readings: await getDailyReading(db(platform), date) });
};
