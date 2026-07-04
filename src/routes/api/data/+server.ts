import { json } from '@sveltejs/kit';
import type { RequestHandler } from './$types';
import { db } from '$lib/server/auth';

/** Everything the client needs, in one payload. Content stays encrypted. */
export const GET: RequestHandler = async ({ locals, platform }) => {
	const d1 = db(platform);
	const uid = locals.userId!;
	const [prayers, tags, sets, prayerTags, setPrayers, user] = await d1.batch([
		d1
			.prepare(
				'SELECT id, wrapped_dek, ciphertext, position, answered_at, archived, created_at, updated_at FROM prayers WHERE user_id = ? ORDER BY position'
			)
			.bind(uid),
		d1.prepare('SELECT id, name_ct, color FROM tags WHERE user_id = ?').bind(uid),
		d1.prepare('SELECT id, name_ct, position FROM prayer_sets WHERE user_id = ? ORDER BY position').bind(uid),
		d1
			.prepare(
				'SELECT pt.prayer_id, pt.tag_id FROM prayer_tags pt JOIN prayers p ON p.id = pt.prayer_id WHERE p.user_id = ?'
			)
			.bind(uid),
		d1
			.prepare(
				'SELECT sp.set_id, sp.prayer_id, sp.position FROM set_prayers sp JOIN prayer_sets s ON s.id = sp.set_id WHERE s.user_id = ?'
			)
			.bind(uid),
		d1.prepare('SELECT reading_prefs FROM users WHERE id = ?').bind(uid)
	]);

	let readingPrefs: Record<string, boolean> = {};
	try {
		readingPrefs = JSON.parse((user.results[0] as { reading_prefs?: string } | undefined)?.reading_prefs ?? '{}');
	} catch {
		// corrupt/missing prefs: fall back to all-enabled defaults rather than error
	}

	return json({
		prayers: prayers.results,
		tags: tags.results,
		sets: sets.results,
		prayerTags: prayerTags.results,
		setPrayers: setPrayers.results,
		readingPrefs
	});
};
