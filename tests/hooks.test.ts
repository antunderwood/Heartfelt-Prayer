import { describe, it, expect, vi } from 'vitest';

vi.mock('$lib/server/auth', () => ({ getSession: vi.fn(async () => null), SESSION_COOKIE: 'session' }));

import { handle } from '../src/hooks.server';

async function status(pathname: string): Promise<number> {
	const event = {
		locals: {} as Record<string, unknown>,
		cookies: { get: () => undefined },
		url: new URL('https://example.test' + pathname),
		platform: undefined
	};
	const res = await handle({
		event: event as never,
		resolve: async () => new Response('ok')
	});
	return res.status;
}

describe('api auth gate', () => {
	it('keeps user data private without a session', async () => {
		expect(await status('/api/data')).toBe(401);
		expect(await status('/api/readings-extra')).toBe(401);
	});

	it('lets the public reading through, so the car can fetch it with no cookie', async () => {
		expect(await status('/api/reading')).toBe(200);
	});

	it('still leaves auth routes open', async () => {
		expect(await status('/api/auth/login')).toBe(200);
	});
});
