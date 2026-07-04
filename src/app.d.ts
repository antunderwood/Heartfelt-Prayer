// See https://svelte.dev/docs/kit/types#app.d.ts
declare global {
	namespace App {
		interface Locals {
			userId: string | null;
			/** true when the session was issued by the recovery flow and may only call /api/auth/reset */
			resetOnly: boolean;
		}
		interface Platform {
			env: {
				DB: D1Database;
				ASSETS: Fetcher;
				ENUM_SECRET: string;
			};
		}
	}
}

export {};
