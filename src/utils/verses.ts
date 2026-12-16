import type { LyricLine } from "./lyrics";

export function simplify(text: string) {
  return text
    .normalize("NFD")
    .replace(/\p{M}/gu, "")
    .toLowerCase()
    .replaceAll("đ", "d")
    .trim();
}

export function loopRange(line: LyricLine, shift: number, duration: number) {
  const start = Math.max(0, line.start - shift / 1000);
  const end = Math.min(duration, line.end - shift / 1000);
  if (!line.text.trim() || !(end - start >= 0.8)) return null;
  return { start, end };
}

// Save only manually changed offsets, bounded to the 64 most recent tracks.
export function timing(
  key: string,
  value?: number,
  store?: Pick<Storage, "getItem" | "setItem">,
) {
  try {
    const db = store ?? localStorage;
    const saved = new Map<string, number>(
      JSON.parse(db.getItem("paw.timing") || "[]"),
    );
    if (value !== undefined) {
      saved.delete(key);
      if (value) saved.set(key, value);
      db.setItem("paw.timing", JSON.stringify([...saved].slice(-64)));
    }
    const shift = saved.get(key);
    return typeof shift === "number" && Math.abs(shift) <= 120000 ? shift : 0;
  } catch {
    return 0;
  }
}

// Keep just the timestamps, not a copy of the lyrics.
export function marksFor(
  key: string,
  update?: number[],
  store?: Pick<Storage, "getItem" | "setItem">,
) {
  try {
    const db = store ?? localStorage;
    const entries = new Map<string, number[]>(
      JSON.parse(db.getItem("paw.marks") || "[]"),
    );
    if (update) {
      entries.delete(key);
      if (update.length) entries.set(key, update);
      db.setItem("paw.marks", JSON.stringify([...entries].slice(-100)));
    }
    const data = entries.get(key);
    return Array.isArray(data) ? data.filter(Number.isFinite) : [];
  } catch {
    return [];
  }
}

// A positive offset advances lyrics relative to the OS playhead.
export function alignVerse(start: number, position: number): number | null {
  const delta = Math.round((start - position) * 1000);
  return Number.isFinite(delta) && Math.abs(delta) <= 120000 ? delta : null;
}
