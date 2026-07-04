// Client-rendered SPA: every page needs in-memory decryption keys, so SSR of
// ciphertext is useless and prerendering the shell keeps the Worker out of page loads.
export const ssr = false;
export const prerender = false;
