/** Raw IndexedDB, one object store of blobs keyed by string. */
const DB_NAME = 'heartfelt';
const STORE = 'blobs';

function open(): Promise<IDBDatabase> {
	return new Promise((resolve, reject) => {
		const req = indexedDB.open(DB_NAME, 1);
		req.onupgradeneeded = () => req.result.createObjectStore(STORE);
		req.onsuccess = () => resolve(req.result);
		req.onerror = () => reject(req.error);
	});
}

async function tx<T>(mode: IDBTransactionMode, fn: (store: IDBObjectStore) => IDBRequest<T>): Promise<T> {
	const db = await open();
	try {
		return await new Promise<T>((resolve, reject) => {
			const req = fn(db.transaction(STORE, mode).objectStore(STORE));
			req.onsuccess = () => resolve(req.result);
			req.onerror = () => reject(req.error);
		});
	} finally {
		db.close();
	}
}

export function idbGet<T>(key: string): Promise<T | undefined> {
	return tx('readonly', (s) => s.get(key) as IDBRequest<T | undefined>);
}

export function idbPut(key: string, value: unknown): Promise<IDBValidKey> {
	return tx('readwrite', (s) => s.put(value, key));
}

export function idbDel(key: string): Promise<undefined> {
	return tx('readwrite', (s) => s.delete(key));
}

export function idbClear(): Promise<undefined> {
	return tx('readwrite', (s) => s.clear());
}
