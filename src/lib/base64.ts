/** Byte array <-> base64 string. Native on both the browser and Workers' V8 (baseline since ~2025). */
export function b64(bytes: Uint8Array): string {
	return bytes.toBase64();
}

export function unb64(s: string): Uint8Array {
	return Uint8Array.fromBase64(s);
}
