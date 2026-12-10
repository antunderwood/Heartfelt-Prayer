/* Quiet instrumental tracks bundled in static/music/, hand-picked from Pixabay
 * (Pixabay Content Licence: free to use, no attribution required). The Android app bundles the
 * same files and the car plays whichever one is chosen here. */
export const TRACKS = Array.from({ length: 9 }, (_, i) => ({
	file: `${i + 1}.m4a`,
	name: `Track ${i + 1}`
}));

export function validTrack(file: string | null | undefined): string {
	return TRACKS.some((t) => t.file === file) ? file! : TRACKS[0].file;
}
