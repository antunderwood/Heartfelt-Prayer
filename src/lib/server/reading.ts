/**
 * Daily scripture: today's Revised Common Lectionary citations from lectio-api.org,
 * resolved to Berean Standard Bible text via bible.helloao.org, cached one row per date in D1.
 */

// ---------- citation parsing ----------

/** from/to null = whole chapter. to null with from set = from..end of chapter. */
export interface Segment {
	chapter: number;
	from: number | null;
	to: number | null;
}

export interface ParsedPassage {
	book: string; // USFM id, e.g. 'JHN'
	segments: Segment[];
}

const BOOKS: Record<string, string> = {
	genesis: 'GEN', exodus: 'EXO', leviticus: 'LEV', numbers: 'NUM', deuteronomy: 'DEU',
	joshua: 'JOS', judges: 'JDG', ruth: 'RUT', '1 samuel': '1SA', '2 samuel': '2SA',
	'1 kings': '1KI', '2 kings': '2KI', '1 chronicles': '1CH', '2 chronicles': '2CH',
	ezra: 'EZR', nehemiah: 'NEH', esther: 'EST', job: 'JOB', psalm: 'PSA', psalms: 'PSA',
	proverbs: 'PRO', ecclesiastes: 'ECC', qoheleth: 'ECC', 'song of solomon': 'SNG',
	'song of songs': 'SNG', canticles: 'SNG', isaiah: 'ISA', jeremiah: 'JER',
	lamentations: 'LAM', ezekiel: 'EZK', daniel: 'DAN', hosea: 'HOS', joel: 'JOL',
	amos: 'AMO', obadiah: 'OBA', jonah: 'JON', micah: 'MIC', nahum: 'NAM', habakkuk: 'HAB',
	zephaniah: 'ZEP', haggai: 'HAG', zechariah: 'ZEC', malachi: 'MAL',
	matthew: 'MAT', mark: 'MRK', luke: 'LUK', john: 'JHN', acts: 'ACT', romans: 'ROM',
	'1 corinthians': '1CO', '2 corinthians': '2CO', galatians: 'GAL', ephesians: 'EPH',
	philippians: 'PHP', colossians: 'COL', '1 thessalonians': '1TH', '2 thessalonians': '2TH',
	'1 timothy': '1TI', '2 timothy': '2TI', titus: 'TIT', philemon: 'PHM', hebrews: 'HEB',
	james: 'JAS', '1 peter': '1PE', '2 peter': '2PE', '1 john': '1JN', '2 john': '2JN',
	'3 john': '3JN', jude: 'JUD', revelation: 'REV', apocalypse: 'REV'
};

/** strip verse-letter suffixes like 8a / 8b */
function num(s: string): number {
	return parseInt(s.replace(/[a-z]+$/i, ''), 10);
}

/**
 * Parse one passage like "John 3:1-8, 14-16", "Psalm 42-43", "Genesis 1:1-2:3".
 * Returns null for anything unrecognised (unknown book, junk input).
 */
export function parseCitation(citation: string): ParsedPassage | null {
	const m = citation
		.trim()
		.replace(/\s+/g, ' ')
		.match(/^((?:[1-3] )?[A-Za-z. ]+?) (\d.*)$/);
	if (!m) return null;
	const book = BOOKS[m[1].replace(/\./g, '').trim().toLowerCase()];
	if (!book) return null;

	const segments: Segment[] = [];
	let chapterCtx: number | null = null;
	for (const token of m[2].split(',').map((t) => t.trim())) {
		if (!token) return null;
		let t: RegExpMatchArray | null;
		if ((t = token.match(/^(\d+):(\d+[a-z]*)\s*[-–]\s*(\d+):(\d+[a-z]*)$/))) {
			// cross-chapter range 1:1-2:3
			const [c1, v1, c2, v2] = [num(t[1]), num(t[2]), num(t[3]), num(t[4])];
			if (c2 < c1) return null;
			segments.push({ chapter: c1, from: v1, to: c2 > c1 ? null : v2 });
			for (let c = c1 + 1; c < c2; c++) segments.push({ chapter: c, from: null, to: null });
			if (c2 > c1) segments.push({ chapter: c2, from: 1, to: v2 });
			chapterCtx = c2;
		} else if ((t = token.match(/^(\d+):(\d+[a-z]*)\s*[-–]\s*(\d+[a-z]*)$/))) {
			// verse range 3:1-8
			segments.push({ chapter: num(t[1]), from: num(t[2]), to: num(t[3]) });
			chapterCtx = num(t[1]);
		} else if ((t = token.match(/^(\d+):(\d+[a-z]*)$/))) {
			// single verse 3:16
			segments.push({ chapter: num(t[1]), from: num(t[2]), to: num(t[2]) });
			chapterCtx = num(t[1]);
		} else if ((t = token.match(/^(\d+[a-z]*)\s*[-–]\s*(\d+[a-z]*)$/))) {
			if (chapterCtx !== null) {
				// verse range continuing the chapter context: "…, 14-16"
				segments.push({ chapter: chapterCtx, from: num(t[1]), to: num(t[2]) });
			} else {
				// whole-chapter range "42-43"
				for (let c = num(t[1]); c <= num(t[2]); c++) segments.push({ chapter: c, from: null, to: null });
			}
		} else if ((t = token.match(/^(\d+[a-z]*)$/))) {
			if (chapterCtx !== null) {
				segments.push({ chapter: chapterCtx, from: num(t[1]), to: num(t[1]) });
			} else {
				segments.push({ chapter: num(t[1]), from: null, to: null });
			}
		} else {
			return null;
		}
	}
	if (segments.length === 0 || segments.some((s) => Number.isNaN(s.chapter) || s.chapter < 1)) return null;
	return { book, segments };
}

// ---------- resolution against the Bible API ----------

interface ChapterJson {
	chapter: {
		content: {
			type: string;
			number?: number;
			content?: (string | { text?: string; noteId?: number })[];
		}[];
	};
}

export interface ResolvedReading {
	type: string;
	office: string;
	citation: string;
	verses: { v: string; t: string }[];
}

function verseText(content: (string | { text?: string; noteId?: number })[]): string {
	return content
		.map((c) => (typeof c === 'string' ? c : (c.text ?? '')))
		.filter(Boolean)
		.join(' ')
		.replace(/\s+/g, ' ')
		.trim();
}

async function fetchWithTimeout(url: string, ms = 5000): Promise<Response> {
	return fetch(url, { signal: AbortSignal.timeout(ms) });
}

async function resolvePassage(passage: ParsedPassage, citation: string): Promise<{ v: string; t: string }[]> {
	const chapters = [...new Set(passage.segments.map((s) => s.chapter))];
	const fetched = new Map<number, ChapterJson>();
	await Promise.all(
		chapters.map(async (c) => {
			const res = await fetchWithTimeout(`https://bible.helloao.org/api/BSB/${passage.book}/${c}.json`);
			if (!res.ok) throw new Error(`bible api ${res.status} for ${citation}`);
			fetched.set(c, (await res.json()) as ChapterJson);
		})
	);
	const verses: { v: string; t: string }[] = [];
	const multiChapter = chapters.length > 1;
	for (const seg of passage.segments) {
		for (const item of fetched.get(seg.chapter)!.chapter.content) {
			if (item.type !== 'verse' || item.number === undefined || !item.content) continue;
			if (seg.from !== null && item.number < seg.from) continue;
			if (seg.to !== null && item.number > seg.to) continue;
			verses.push({
				v: multiChapter ? `${seg.chapter}:${item.number}` : String(item.number),
				t: verseText(item.content)
			});
		}
	}
	return verses;
}

// ---------- the daily pipeline ----------

interface LectioReading {
	type: string;
	citation: string;
	office: string;
	isAlternative: boolean;
}

export async function getDailyReading(d1: D1Database, date: string): Promise<ResolvedReading[] | null> {
	const cached = await d1
		.prepare('SELECT json FROM daily_readings WHERE date = ?')
		.bind(date)
		.first<{ json: string }>();
	if (cached) return JSON.parse(cached.json) as ResolvedReading[];

	try {
		// RCL proper only covers Sundays and festivals; 'episcopal' is the composite
		// tradition (RCL Sundays + BCP daily office weekdays), so fall back to it.
		let res: Response | null = null;
		for (const tradition of ['rcl', 'episcopal']) {
			try {
				res = await fetchWithTimeout(`https://lectio-api.org/api/v1/readings?date=${date}&tradition=${tradition}`);
			} catch {
				res = await fetchWithTimeout(`http://lectio-api.org/api/v1/readings?date=${date}&tradition=${tradition}`);
			}
			if (res.ok) break;
		}
		if (!res?.ok) return null;
		const lectio = (await res.json()) as { data?: { readings?: LectioReading[] } };
		const readings = (lectio.data?.readings ?? []).filter((r) => !r.isAlternative);
		if (readings.length === 0) return null;

		const resolved: ResolvedReading[] = [];
		for (const r of readings) {
			// a passage may join several book citations with ';'
			const verses: { v: string; t: string }[] = [];
			for (const part of r.citation.split(';')) {
				const parsed = parseCitation(part);
				if (!parsed) {
					console.log(`skipping unparseable citation part: ${part}`);
					continue;
				}
				verses.push(...(await resolvePassage(parsed, r.citation)));
			}
			if (verses.length > 0) resolved.push({ type: r.type, office: r.office, citation: r.citation, verses });
		}
		if (resolved.length === 0) return null;

		await d1
			.prepare('INSERT OR IGNORE INTO daily_readings (date, json, created_at) VALUES (?, ?, ?)')
			.bind(date, JSON.stringify(resolved), Date.now())
			.run();
		return resolved;
	} catch (e) {
		console.log(`daily reading failed for ${date}: ${e}`);
		return null; // never let the reading break the app
	}
}

// ---------- verse of the day ----------

/** A fixed rotation of well-known verses, one per day-of-year (wraps after 366, so it
 *  repeats yearly rather than needing fresh curation forever). References only — the
 *  actual text is resolved fresh from the BSB, same as the lectionary reading above, so
 *  there is no separate translation or licensing concern to track. */
const VERSE_OF_DAY_REFS: string[] = [
	'John 3:16', 'Psalm 23:1', 'Psalm 23:4', 'Philippians 4:13', 'Philippians 4:6-7',
	'Jeremiah 29:11', 'Romans 8:28', 'Romans 8:38-39', 'Romans 12:2', 'Proverbs 3:5-6',
	'Isaiah 41:10', 'Isaiah 40:31', 'Isaiah 53:5', 'Isaiah 26:3', 'Joshua 1:9',
	'2 Corinthians 5:17', '2 Corinthians 12:9', 'Psalm 46:1', 'Psalm 46:10', 'Matthew 11:28',
	'Matthew 6:33', 'Matthew 28:19-20', 'Matthew 5:14-16', 'Psalm 119:105', 'Galatians 2:20',
	'Galatians 5:22-23', '1 Peter 5:7', 'Psalm 27:1', 'Deuteronomy 31:6', 'Romans 15:13',
	'Romans 10:9', '2 Timothy 1:7', 'Psalm 34:18', 'Hebrews 11:1', 'Hebrews 13:5',
	'John 14:6', 'John 14:27', 'John 16:33', 'John 15:5', 'John 1:1',
	'Psalm 91:1-2', 'Ephesians 2:8-9', 'Ephesians 6:10-11', 'James 1:2-3', 'James 4:7',
	'1 Corinthians 13:4-7', '1 Corinthians 10:13', 'Psalm 37:4', 'Psalm 121:1-2', 'Psalm 139:14',
	'Colossians 3:23', 'Proverbs 16:3', 'Lamentations 3:22-23', '1 John 4:19', '1 John 1:9',
	'Zephaniah 3:17', 'Psalm 55:22', 'Romans 5:8', 'Micah 6:8', 'Genesis 1:1',
	'Exodus 14:14', 'Numbers 6:24-26', 'Psalm 100:1-3', 'Psalm 103:1-2', 'Psalm 118:24',
	'Proverbs 22:6', 'Ecclesiastes 3:1', 'Isaiah 55:8-9', 'Isaiah 9:6', 'Jeremiah 17:7-8',
	'Habakkuk 3:19', 'Malachi 3:10', 'Matthew 7:7', 'Matthew 22:37-39', 'Mark 11:24',
	'Luke 1:37', 'Luke 6:31', 'John 8:32', 'John 10:10', 'John 13:34-35',
	'Acts 1:8', 'Romans 1:16', 'Romans 6:23', 'Romans 12:12', '1 Corinthians 15:58',
	'2 Corinthians 4:16-18', '2 Corinthians 9:7', 'Galatians 6:9', 'Ephesians 3:20', 'Ephesians 4:32',
	'Philippians 1:6', 'Philippians 2:3-4', 'Philippians 4:8', 'Colossians 3:2', '1 Thessalonians 5:16-18',
	'1 Timothy 4:12', '2 Timothy 3:16-17', 'Titus 3:5', 'Hebrews 4:12', 'Hebrews 12:1-2',
	'James 1:5', 'James 1:17', '1 Peter 2:9', '1 Peter 3:15', '2 Peter 1:3',
	'1 John 3:1', '1 John 4:7-8', 'Revelation 21:4', 'Revelation 3:20'
];

function dayOfYear(date: string): number {
	const d = new Date(date + 'T00:00:00Z');
	const start = Date.UTC(d.getUTCFullYear(), 0, 1);
	return Math.floor((d.getTime() - start) / 86_400_000) + 1;
}

export interface VerseOfDay extends ResolvedReading {
	/** The rest of the containing chapter, in reading order, split around the core
	 *  verse(s) — free to include in full since resolving the core verse already
	 *  required fetching the whole chapter. The client reveals these progressively. */
	before: { v: string; t: string }[];
	after: { v: string; t: string }[];
}

export async function getVerseOfDay(d1: D1Database, date: string): Promise<VerseOfDay | null> {
	const doy = dayOfYear(date);
	const cached = await d1
		.prepare('SELECT json FROM verse_of_day_cache WHERE day_of_year = ?')
		.bind(doy)
		.first<{ json: string }>();
	if (cached) return JSON.parse(cached.json) as VerseOfDay;

	const citation = VERSE_OF_DAY_REFS[(doy - 1) % VERSE_OF_DAY_REFS.length];
	try {
		const parsed = parseCitation(citation);
		// verse-of-day references are curated to always be a single segment in one
		// chapter, so there is always exactly one chapter to fetch and slice around
		const seg = parsed?.segments[0];
		if (!parsed || !seg) return null; // shouldn't happen against our own curated list

		const res = await fetchWithTimeout(`https://bible.helloao.org/api/BSB/${parsed.book}/${seg.chapter}.json`);
		if (!res.ok) throw new Error(`bible api ${res.status} for ${citation}`);
		const chapterJson = (await res.json()) as ChapterJson;

		const before: { v: string; t: string }[] = [];
		const core: { v: string; t: string }[] = [];
		const after: { v: string; t: string }[] = [];
		for (const item of chapterJson.chapter.content) {
			if (item.type !== 'verse' || item.number === undefined || !item.content) continue;
			const entry = { v: String(item.number), t: verseText(item.content) };
			if (seg.from !== null && item.number < seg.from) before.push(entry);
			else if (seg.to !== null && item.number > seg.to) after.push(entry);
			else core.push(entry);
		}
		if (core.length === 0) return null;

		const resolved: VerseOfDay = { type: 'verse_of_day', office: 'daily', citation, verses: core, before, after };
		await d1
			.prepare('INSERT OR IGNORE INTO verse_of_day_cache (day_of_year, json, created_at) VALUES (?, ?, ?)')
			.bind(doy, JSON.stringify(resolved), Date.now())
			.run();
		return resolved;
	} catch (e) {
		console.log(`verse of the day failed for day ${doy}: ${e}`);
		return null; // never let this break the app
	}
}
