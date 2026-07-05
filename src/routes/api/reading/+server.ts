import { json } from '@sveltejs/kit';
import type { RequestHandler } from './$types';
import { db } from '$lib/server/auth';
import { getDailyReading, getVerseOfDay } from '$lib/server/reading';

/** Daily reading and verse of the day for the client's local date. Either can come back
 *  null on an upstream failure; this endpoint must never break the prayer list. */
export const GET: RequestHandler = async ({ url, platform }) => {
	const date = url.searchParams.get('date') ?? '';
	if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) return json({ error: 'invalid date' }, { status: 400 });
	// client clocks are trusted only within 2 days of server UTC (timezones + drift)
	const diff = Math.abs(new Date(date + 'T00:00:00Z').getTime() - Date.now());
	if (Number.isNaN(diff) || diff > 2 * 86_400_000) return json({ error: 'invalid date' }, { status: 400 });

	const d1 = db(platform);
	const [readings, verseOfDay] = await Promise.all([getDailyReading(d1, date), getVerseOfDay(d1, date)]);
	return json({ readings, verseOfDay });
};
