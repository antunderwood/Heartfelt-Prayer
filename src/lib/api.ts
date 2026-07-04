export class ApiError extends Error {
	constructor(
		public status: number,
		message: string
	) {
		super(message);
	}
}

export async function api<T = unknown>(method: string, path: string, body?: unknown): Promise<T> {
	const res = await fetch(path, {
		method,
		headers: body === undefined ? undefined : { 'content-type': 'application/json' },
		body: body === undefined ? undefined : JSON.stringify(body)
	});
	if (!res.ok) {
		let message = res.statusText;
		try {
			message = ((await res.json()) as { error?: string }).error ?? message;
		} catch {
			// keep statusText
		}
		throw new ApiError(res.status, message);
	}
	return res.json() as Promise<T>;
}
