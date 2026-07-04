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
