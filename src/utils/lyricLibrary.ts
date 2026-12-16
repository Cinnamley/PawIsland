// Private to this WebView / browser profile. Only user-imported LRC text is stored.
const DATABASE = "PawIsland.Lyrics";
const TABLE = "imports";
const fallback = new Map<string, string>();
let opening: Promise<IDBDatabase> | undefined;

function openLibrary() {
  if (!opening) {
    opening = new Promise<IDBDatabase>((resolve, reject) => {
      const request = indexedDB.open(DATABASE, 1);
      request.onupgradeneeded = () => request.result.createObjectStore(TABLE);
      request.onsuccess = () => {
        request.result.onversionchange = () => { request.result.close(); opening = undefined; };
        resolve(request.result);
      };
      request.onerror = () => reject(request.error);
    });
    opening.catch(() => { opening = undefined; });
  }
  return opening;
}

async function run<T>(mode: IDBTransactionMode, perform: (table: IDBObjectStore) => IDBRequest<T>) {
  const db = await openLibrary();
  return new Promise<T>((resolve, reject) => {
    const tx = db.transaction(TABLE, mode);
    const request = perform(tx.objectStore(TABLE));
    tx.oncomplete = () => resolve(request.result);
    tx.onabort = () => reject(tx.error);
  });
}

export async function readLrc(key: string): Promise<string | undefined> {
  if (fallback.has(key)) return fallback.get(key);
  try {
    return await run("readonly", table => table.get(key));
  } catch {
    return undefined;
  }
}

export async function saveLrc(key: string, text: string) {
  try {
    await run("readwrite", table => table.put(text, key));
    fallback.delete(key);
    return true;
  } catch {
    // A blocked storage context still permits a session-only import.
    fallback.set(key, text);
    return false;
  }
}

export async function removeLrc(key: string) {
  try {
    await run("readwrite", table => table.delete(key));
  } catch (error) {
    if (!fallback.has(key)) throw error;
  }
  fallback.delete(key);
}

export async function libraryTracks() {
  const keys = new Set(fallback.keys());
  try {
    for (const key of await run("readonly", table => table.getAllKeys())) {
      if (typeof key === "string") keys.add(key);
    }
  } catch {
    if (!keys.size) throw new Error("Thư viện chưa khả dụng");
  }
  return Array.from(keys, key => {
    const [title, artist] = JSON.parse(key) as [string,string];
    return { key, title, artist };
  }).sort((a,b) => a.title.localeCompare(b.title, "vi"));
}

export interface SongMatch { title: string; artist: string; id?: number }
const MATCHES = "paw.recordings";
export function recordingFor(key: string, update?: SongMatch | null): SongMatch | null {
  try {
    const entries = new Map<string,SongMatch>(JSON.parse(localStorage.getItem(MATCHES) || "[]"));
    if (update !== undefined) {
      entries.delete(key);
      if (update) entries.set(key, update);
      localStorage.setItem(MATCHES, JSON.stringify([...entries].slice(-150)));
    }
    const match = entries.get(key);
    if (match && typeof match.title === "string" && typeof match.artist === "string") return match;
  } catch { /* Session-only if storage is unavailable. */ }
  return null;
}
