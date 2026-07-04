import { describe, it, expect } from 'vitest';
import { parseCitation } from '../src/lib/server/reading';

describe('parseCitation', () => {
	it('whole chapter: Psalm 7', () => {
		expect(parseCitation('Psalm 7')).toEqual({
			book: 'PSA',
			segments: [{ chapter: 7, from: null, to: null }]
		});
	});

	it('single verse: John 3:16', () => {
		expect(parseCitation('John 3:16')).toEqual({
			book: 'JHN',
			segments: [{ chapter: 3, from: 16, to: 16 }]
		});
	});

	it('verse range: John 3:1-8', () => {
		expect(parseCitation('John 3:1-8')).toEqual({
			book: 'JHN',
			segments: [{ chapter: 3, from: 1, to: 8 }]
		});
	});

	it('comma ranges in one chapter: John 3:1-8, 14-16', () => {
		expect(parseCitation('John 3:1-8, 14-16')).toEqual({
			book: 'JHN',
			segments: [
				{ chapter: 3, from: 1, to: 8 },
				{ chapter: 3, from: 14, to: 16 }
			]
		});
	});

	it('comma single verse continuing context: Psalm 118:1-2, 19', () => {
		expect(parseCitation('Psalm 118:1-2, 19')).toEqual({
			book: 'PSA',
			segments: [
				{ chapter: 118, from: 1, to: 2 },
				{ chapter: 118, from: 19, to: 19 }
			]
		});
	});

	it('cross-chapter range: Genesis 1:1-2:3', () => {
		expect(parseCitation('Genesis 1:1-2:3')).toEqual({
			book: 'GEN',
			segments: [
				{ chapter: 1, from: 1, to: null },
				{ chapter: 2, from: 1, to: 3 }
			]
		});
	});

	it('long cross-chapter range fills whole middle chapters: Exodus 1:8-3:15', () => {
		expect(parseCitation('Exodus 1:8-3:15')).toEqual({
			book: 'EXO',
			segments: [
				{ chapter: 1, from: 8, to: null },
				{ chapter: 2, from: null, to: null },
				{ chapter: 3, from: 1, to: 15 }
			]
		});
	});

	it('whole-chapter range: Psalm 42-43', () => {
		expect(parseCitation('Psalm 42-43')).toEqual({
			book: 'PSA',
			segments: [
				{ chapter: 42, from: null, to: null },
				{ chapter: 43, from: null, to: null }
			]
		});
	});

	it('verse letter suffixes stripped: Isaiah 52:13-53:12 and Psalm 118:1-2, 19-29', () => {
		expect(parseCitation('Micah 6:1-8a')).toEqual({
			book: 'MIC',
			segments: [{ chapter: 6, from: 1, to: 8 }]
		});
		expect(parseCitation('Psalm 118:1-2, 19-29')).toEqual({
			book: 'PSA',
			segments: [
				{ chapter: 118, from: 1, to: 2 },
				{ chapter: 118, from: 19, to: 29 }
			]
		});
	});

	it('numbered books: 1 Corinthians 13:1-3', () => {
		expect(parseCitation('1 Corinthians 13:1-3')).toEqual({
			book: '1CO',
			segments: [{ chapter: 13, from: 1, to: 3 }]
		});
	});

	it('multi-word books: Song of Solomon 2:8-13', () => {
		expect(parseCitation('Song of Solomon 2:8-13')?.book).toBe('SNG');
		expect(parseCitation('Song of Songs 2:8-13')?.book).toBe('SNG');
	});

	it('aliases: Psalms/Psalm, Qoheleth, Apocalypse', () => {
		expect(parseCitation('Psalms 23')?.book).toBe('PSA');
		expect(parseCitation('Qoheleth 3:1')?.book).toBe('ECC');
		expect(parseCitation('Apocalypse 21:1-4')?.book).toBe('REV');
	});

	it('en-dash ranges: John 3:1–8', () => {
		expect(parseCitation('John 3:1–8')).toEqual({
			book: 'JHN',
			segments: [{ chapter: 3, from: 1, to: 8 }]
		});
	});

	it('junk returns null, never throws', () => {
		expect(parseCitation('')).toBeNull();
		expect(parseCitation('Wisdom 3:1-9')).toBeNull(); // apocrypha, not in BSB
		expect(parseCitation('John')).toBeNull();
		expect(parseCitation('John 3:1-2:1')).toBeNull(); // backwards chapter range
		expect(parseCitation('12345')).toBeNull();
		expect(parseCitation('John x:y')).toBeNull();
	});
});
