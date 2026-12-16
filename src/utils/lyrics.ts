export type LyricSyncMode = "word" | "line" | "plain" | "instrumental";

export interface LyricWord {
  text: string;
  start: number;
  end: number;
}

export interface LyricLine {
  text: string;
  start: number;
  end: number;
  words: LyricWord[];
  hasNativeWordTiming: boolean;
}

export interface ParsedLyrics {
  mode: LyricSyncMode;
  source: "lrclib" | "local";
  trackName?: string;
  artistName?: string;
  lines: LyricLine[];
  plainLines: string[];
}

export interface LrclibRecord {
  id: number;
  name?: string;
  trackName?: string;
  artistName?: string;
  albumName?: string;
  duration?: number;
  instrumental?: boolean;
  hasWordSync?: boolean;
  plainLyrics?: string | null;
  syncedLyrics?: string | null;
  lyricsfile?: string | null;
}

export interface ActiveLyricState {
  lineIndex: number;
  wordIndex: number;
  wordProgress: number; // 0..1
  inInterlude: boolean;
  nextLineIndex: number;
  interludeProgress: number; // 0..1
}

const LRCLIB_BASE = "https://lrclib.net/api";
const ENHANCED_TAG_RE = /<(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?>/g;
const LINE_TAG_RE = /\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?\]/g;
const CJK_RE = /[\u3040-\u30ff\u3400-\u9fff\uf900-\ufaff\uac00-\ud7af]/;

const lyricsCache = new Map<string, ParsedLyrics | null>();

function parseTimestamp(
  minStr: string,
  secStr: string,
  fracStr?: string,
): number {
  const min = Number(minStr) || 0;
  const sec = Number(secStr) || 0;
  let frac = 0;
  if (fracStr) {
    if (fracStr.length === 1) frac = Number(fracStr) / 10;
    else if (fracStr.length === 2) frac = Number(fracStr) / 100;
    else frac = Number(fracStr.slice(0, 3)) / 1000;
  }
  return min * 60 + sec + frac;
}

function unquoteYamlScalar(raw: string): string {
  const trimmed = raw.trim();
  if (trimmed.length >= 2 && trimmed.startsWith("'") && trimmed.endsWith("'")) {
    return trimmed.slice(1, -1).replace(/''/g, "'");
  }
  if (trimmed.length >= 2 && trimmed.startsWith('"') && trimmed.endsWith('"')) {
    return trimmed
      .slice(1, -1)
      .replace(/\\"/g, '"')
      .replace(/\\n/g, " ")
      .replace(/\\\\/g, "\\");
  }
  return trimmed;
}

/**
 * Segment a lyric line into readable word tokens for smooth word-by-word highlight.
 * Uses Intl.Segmenter for Japanese/CJK clauses when available, and whitespace tokens for Latin/Vietnamese.
 */
export function segmentLineIntoTokens(text: string): string[] {
  const cleaned = text.trim();
  if (!cleaned) return [];

  if (CJK_RE.test(cleaned)) {
    const SegmenterCtor = (
      Intl as unknown as {
        Segmenter?: new (
          locale: string,
          opts: { granularity: "word" | "grapheme" },
        ) => { segment: (input: string) => Iterable<{ segment: string }> };
      }
    ).Segmenter;

    if (SegmenterCtor) {
      try {
        const segmenter = new SegmenterCtor("ja", { granularity: "word" });
        const rawTokens: string[] = [];
        for (const part of segmenter.segment(cleaned)) {
          rawTokens.push(part.segment);
        }
        // Merge standalone punctuation / spaces onto the neighboring token so highlights stay calm
        const merged: string[] = [];
        for (const tok of rawTokens) {
          if (
            /^[\s、。,.!?！？・」』）】》]+$/.test(tok) &&
            merged.length > 0
          ) {
            merged[merged.length - 1] += tok;
          } else if (
            merged.length > 0 &&
            /^[「『（【《]+$/.test(merged[merged.length - 1])
          ) {
            merged[merged.length - 1] += tok;
          } else {
            merged.push(tok);
          }
        }
        if (merged.length > 0) return merged;
      } catch {
        // Fallback below
      }
    }

    // Lightweight CJK fallback: split on whitespace or 2-3 char chunks
    const bySpace = cleaned.split(/(\s+)/).filter(Boolean);
    if (bySpace.length > 2) return bySpace;
    const chunks: string[] = [];
    for (let i = 0; i < cleaned.length; i += 2) {
      chunks.push(cleaned.slice(i, i + 2));
    }
    return chunks;
  }

  // Space-delimited languages (Vietnamese, English, etc.): keep trailing space attached to each word
  const matches = cleaned.match(/\S+\s*/g);
  return matches && matches.length > 0 ? matches : [cleaned];
}

function synthesizeWordTimings(
  text: string,
  start: number,
  end: number,
): LyricWord[] {
  const tokens = segmentLineIntoTokens(text);
  if (!tokens.length) return [];

  const safeEnd = Math.max(start + 0.35, end);
  // Leave a subtle breath tail (~6%) on longer lines so the last word finishes cleanly
  const span = Math.max(0.25, (safeEnd - start) * 0.94);

  const weights = tokens.map((tok) => {
    const core = tok.trim();
    const punctPenalty = /^[（(「『【.,!?]+$/.test(core) ? 0.35 : 0;
    return Math.max(0.5, core.length - punctPenalty);
  });
  const totalWeight = weights.reduce((a, b) => a + b, 0) || 1;

  let cursor = start;
  return tokens.map((token, idx) => {
    const slice = (weights[idx] / totalWeight) * span;
    const wStart = cursor;
    const wEnd = idx === tokens.length - 1 ? start + span : cursor + slice;
    cursor = wEnd;
    return { text: token, start: wStart, end: Math.max(wStart + 0.05, wEnd) };
  });
}

function finalizeLineEnds(
  rawLines: Array<{
    text: string;
    start: number;
    end?: number;
    words?: Array<{ text: string; start: number; end?: number }>;
  }>,
  trackDuration?: number,
): LyricLine[] {
  const sorted = [...rawLines].sort((a, b) => a.start - b.start);
  const out: LyricLine[] = [];

  for (let i = 0; i < sorted.length; i++) {
    const cur = sorted[i];
    const nextStart = sorted[i + 1]?.start;
    const defaultEnd =
      nextStart !== undefined
        ? Math.max(cur.start + 0.15, Math.min(nextStart, cur.start + 12))
        : trackDuration && trackDuration > cur.start
          ? Math.min(trackDuration, cur.start + 8)
          : cur.start + 5;

    const lineEnd =
      cur.end !== undefined && cur.end > cur.start ? cur.end : defaultEnd;

    const trimmed = cur.text.trim();
    if (!trimmed) {
      // Preserve explicit empty interlude marker lines so the UI knows when vocals pause
      out.push({
        text: "",
        start: cur.start,
        end: lineEnd,
        words: [],
        hasNativeWordTiming: false,
      });
      continue;
    }

    if (cur.words && cur.words.length > 0) {
      const normalizedWords: LyricWord[] = cur.words.map((w, wi) => {
        const nextWordStart = cur.words![wi + 1]?.start;
        const wEnd =
          w.end !== undefined && w.end > w.start
            ? w.end
            : nextWordStart !== undefined && nextWordStart > w.start
              ? nextWordStart
              : Math.max(w.start + 0.12, lineEnd);
        return {
          text: w.text,
          start: w.start,
          end: Math.max(w.start + 0.04, wEnd),
        };
      });
      out.push({
        text: trimmed,
        start: cur.start,
        end: Math.max(
          lineEnd,
          normalizedWords[normalizedWords.length - 1]?.end ?? lineEnd,
        ),
        words: normalizedWords,
        hasNativeWordTiming: true,
      });
    } else {
      out.push({
        text: trimmed,
        start: cur.start,
        end: lineEnd,
        words: synthesizeWordTimings(trimmed, cur.start, lineEnd),
        hasNativeWordTiming: false,
      });
    }
  }

  return out;
}

/**
 * Parse LRCLIB v1 YAML `lyricsfile` (supports both word-synced `words:` and line-synced `lines:`).
 */
export function parseLrclibLyricsfile(
  yaml: string,
  trackDuration?: number,
): { lines: LyricLine[]; hasWordSync: boolean } | null {
  if (!yaml || !yaml.includes("lines:")) return null;

  const rawLines: Array<{
    text: string;
    start: number;
    end?: number;
    words?: Array<{ text: string; start: number; end?: number }>;
  }> = [];

  const rows = yaml.split(/\r?\n/);
  let inLines = false;
  let inWords = false;
  let currentLine: {
    text: string;
    start: number;
    end?: number;
    words?: Array<{ text: string; start: number; end?: number }>;
  } | null = null;
  let currentWord: { text: string; start: number; end?: number } | null = null;

  const flushWord = () => {
    if (currentWord && currentLine) {
      if (!currentLine.words) currentLine.words = [];
      currentLine.words.push(currentWord);
    }
    currentWord = null;
  };

  const flushLine = () => {
    flushWord();
    if (currentLine && Number.isFinite(currentLine.start)) {
      rawLines.push(currentLine);
    }
    currentLine = null;
  };

  for (const rawRow of rows) {
    if (!inLines) {
      if (/^lines:\s*$/.test(rawRow.trim())) inLines = true;
      continue;
    }

    if (/^- /.test(rawRow)) {
      flushLine();
      inWords = false;
      currentLine = { text: "", start: Number.NaN };
      const kv = rawRow.slice(2);
      const colonIdx = kv.indexOf(":");
      if (colonIdx !== -1) {
        const key = kv.slice(0, colonIdx).trim();
        const val = kv.slice(colonIdx + 1);
        if (key === "text") currentLine.text = unquoteYamlScalar(val);
        else if (key === "start_ms")
          currentLine.start = Number(val.trim()) / 1000;
        else if (key === "end_ms") currentLine.end = Number(val.trim()) / 1000;
      }
      continue;
    }

    if (!currentLine) continue;

    if (/^  words:\s*$/.test(rawRow)) {
      inWords = true;
      continue;
    }

    if (inWords && /^  - /.test(rawRow)) {
      flushWord();
      currentWord = { text: "", start: Number.NaN };
      const kv = rawRow.slice(4);
      const colonIdx = kv.indexOf(":");
      if (colonIdx !== -1) {
        const key = kv.slice(0, colonIdx).trim();
        const val = kv.slice(colonIdx + 1);
        if (key === "text") currentWord.text = unquoteYamlScalar(val);
        else if (key === "start_ms")
          currentWord.start = Number(val.trim()) / 1000;
        else if (key === "end_ms") currentWord.end = Number(val.trim()) / 1000;
      }
      continue;
    }

    if (inWords && /^    [a-z_]+:/.test(rawRow) && currentWord) {
      const trimmed = rawRow.trim();
      const colonIdx = trimmed.indexOf(":");
      const key = trimmed.slice(0, colonIdx).trim();
      const val = trimmed.slice(colonIdx + 1);
      if (key === "text") currentWord.text = unquoteYamlScalar(val);
      else if (key === "start_ms")
        currentWord.start = Number(val.trim()) / 1000;
      else if (key === "end_ms") currentWord.end = Number(val.trim()) / 1000;
      continue;
    }

    if (/^  [a-z_]+:/.test(rawRow)) {
      inWords = false;
      flushWord();
      const trimmed = rawRow.trim();
      const colonIdx = trimmed.indexOf(":");
      const key = trimmed.slice(0, colonIdx).trim();
      const val = trimmed.slice(colonIdx + 1);
      if (key === "text") currentLine.text = unquoteYamlScalar(val);
      else if (key === "start_ms")
        currentLine.start = Number(val.trim()) / 1000;
      else if (key === "end_ms") currentLine.end = Number(val.trim()) / 1000;
    }
  }

  flushLine();
  if (!rawLines.length) return null;

  const lines = finalizeLineEnds(rawLines, trackDuration);
  const hasWordSync = lines.some((l) => l.hasNativeWordTiming);
  return { lines, hasWordSync };
}

/**
 * Parse standard LRC `[mm:ss.xx] line` and Enhanced LRC `[mm:ss.xx] <mm:ss.xx>word ...`.
 */
export function parseLrc(
  lrc: string,
  trackDuration?: number,
): { lines: LyricLine[]; hasWordSync: boolean } {
  const rawLines: Array<{
    text: string;
    start: number;
    end?: number;
    words?: Array<{ text: string; start: number }>;
  }> = [];

  for (const row of lrc.split(/\r?\n/)) {
    const trimmedRow = row.trim();
    if (!trimmedRow) continue;

    LINE_TAG_RE.lastIndex = 0;
    const timestamps: number[] = [];
    let lastTagEnd = 0;
    let m: RegExpExecArray | null;
    while ((m = LINE_TAG_RE.exec(trimmedRow)) !== null) {
      timestamps.push(parseTimestamp(m[1], m[2], m[3]));
      lastTagEnd = LINE_TAG_RE.lastIndex;
    }
    if (!timestamps.length) continue;

    const body = trimmedRow.slice(lastTagEnd).trim();

    // Check Enhanced LRC word-level tags: <mm:ss.xx>word
    ENHANCED_TAG_RE.lastIndex = 0;
    const wordMatches = Array.from(body.matchAll(ENHANCED_TAG_RE));

    if (wordMatches.length > 0) {
      const words: Array<{ text: string; start: number }> = [];
      const prefix = body.slice(0, wordMatches[0].index);
      if (prefix.trim()) words.push({ text: prefix, start: timestamps[0] });
      let explicitEnd: number | undefined;
      for (let wi = 0; wi < wordMatches.length; wi++) {
        const wm = wordMatches[wi];
        const wStart = parseTimestamp(wm[1], wm[2], wm[3]);
        const textStart = (wm.index ?? 0) + wm[0].length;
        const textEnd =
          wi + 1 < wordMatches.length
            ? (wordMatches[wi + 1].index ?? body.length)
            : body.length;
        const wText = body.slice(textStart, textEnd);
        if (wText.length > 0) {
          words.push({ text: wText, start: wStart });
        } else if (wi === wordMatches.length - 1) explicitEnd = wStart;
      }
      const plainText = words
        .map((w) => w.text)
        .join("")
        .trim();
      for (const ts of timestamps) {
        rawLines.push({
          text: plainText,
          start: ts,
          end:
            explicitEnd === undefined
              ? undefined
              : explicitEnd + (ts - timestamps[0]),
          words:
            words.length > 0
              ? words.map((w) => ({
                  ...w,
                  start: w.start + (ts - timestamps[0]),
                }))
              : undefined,
        });
      }
    } else {
      for (const ts of timestamps) {
        rawLines.push({ text: body, start: ts });
      }
    }
  }

  const offset =
    Number(lrc.match(/\[offset:\s*([+-]?\d+)\s*\]/i)?.[1] ?? 0) / 1000;
  if (offset)
    for (const l of rawLines) {
      l.start = Math.max(0, l.start - offset);
      if (l.end !== undefined) l.end = Math.max(0, l.end - offset);
      if (l.words)
        l.words = l.words.map((w) => ({
          ...w,
          start: Math.max(0, w.start - offset),
        }));
    }
  const lines = finalizeLineEnds(rawLines, trackDuration);
  const hasWordSync = lines.some((l) => l.hasNativeWordTiming);
  return { lines, hasWordSync };
}

export function parseLrclibRecord(
  record: LrclibRecord,
  fallbackDuration?: number,
): ParsedLyrics | null {
  const duration = record.duration || fallbackDuration;

  if (
    record.instrumental &&
    !record.syncedLyrics &&
    !record.plainLyrics &&
    !record.lyricsfile
  ) {
    return {
      mode: "instrumental",
      source: "lrclib",
      trackName: record.trackName || record.name,
      artistName: record.artistName,
      lines: [],
      plainLines: [],
    };
  }

  // Priority 1: LRCLIB YAML lyricsfile with true word-by-word timestamps
  if (record.lyricsfile) {
    const parsedFile = parseLrclibLyricsfile(record.lyricsfile, duration);
    if (parsedFile && parsedFile.lines.length > 0 && parsedFile.hasWordSync) {
      return {
        mode: "word",
        source: "lrclib",
        trackName: record.trackName || record.name,
        artistName: record.artistName,
        lines: parsedFile.lines,
        plainLines: parsedFile.lines.map((l) => l.text).filter(Boolean),
      };
    }
  }

  // Priority 2: Enhanced LRC (<mm:ss.xx>word) or standard synced LRC
  if (record.syncedLyrics && record.syncedLyrics.trim()) {
    const parsedLrc = parseLrc(record.syncedLyrics, duration);
    if (parsedLrc.lines.length > 0) {
      return {
        mode: parsedLrc.hasWordSync ? "word" : "line",
        source: "lrclib",
        trackName: record.trackName || record.name,
        artistName: record.artistName,
        lines: parsedLrc.lines,
        plainLines: parsedLrc.lines.map((l) => l.text).filter(Boolean),
      };
    }
  }

  // Priority 3: Line-synced YAML lyricsfile if syncedLyrics was absent
  if (record.lyricsfile) {
    const parsedFile = parseLrclibLyricsfile(record.lyricsfile, duration);
    if (parsedFile && parsedFile.lines.length > 0) {
      return {
        mode: parsedFile.hasWordSync ? "word" : "line",
        source: "lrclib",
        trackName: record.trackName || record.name,
        artistName: record.artistName,
        lines: parsedFile.lines,
        plainLines: parsedFile.lines.map((l) => l.text).filter(Boolean),
      };
    }
  }

  // Priority 4: Plain lyrics
  if (record.plainLyrics && record.plainLyrics.trim()) {
    const plainLines = record.plainLyrics
      .split(/\r?\n/)
      .map((s) => s.trim())
      .filter(Boolean);
    if (plainLines.length > 0) {
      return {
        mode: "plain",
        source: "lrclib",
        trackName: record.trackName || record.name,
        artistName: record.artistName,
        lines: [],
        plainLines,
      };
    }
  }

  return null;
}

function normalizeMatchText(s: string): string {
  return s
    .toLowerCase()
    .replace(/[\[\]()（）【】「」『』\-–—_.,!?！？:;'"]/g, " ")
    .replace(/\s+/g, " ")
    .trim();
}

function hasEnhancedWordTags(synced?: string | null): boolean {
  if (!synced) return false;
  ENHANCED_TAG_RE.lastIndex = 0;
  return ENHANCED_TAG_RE.test(synced);
}

/**
 * Score LRCLIB candidates — strictly prioritizes word-by-word sync first,
 * then synced lines, then accurate duration & metadata match.
 */
export function pickBestLrclibCandidate(
  candidates: LrclibRecord[],
  query: { title: string; artist?: string; duration?: number },
): LrclibRecord | null {
  if (!candidates.length) return null;

  const normTitle = normalizeMatchText(query.title);
  const normArtist = normalizeMatchText(query.artist || "");
  const wantsInstrumental =
    normTitle.includes("instrumental") || normTitle.includes("off vocal");

  let best: LrclibRecord | null = null;
  let bestScore = -Infinity;

  for (const item of candidates) {
    let score = 0;
    const itemTitle = normalizeMatchText(item.trackName || item.name || "");
    const itemArtist = normalizeMatchText(item.artistName || "");

    const isWordSynced =
      Boolean(item.hasWordSync) ||
      Boolean(item.lyricsfile && item.lyricsfile.includes("\n  words:")) ||
      hasEnhancedWordTags(item.syncedLyrics);
    const hasSynced = Boolean(
      item.syncedLyrics?.trim() || item.lyricsfile?.includes("start_ms:"),
    );
    const hasPlain = Boolean(item.plainLyrics?.trim());

    if (isWordSynced) score += 200;
    else if (hasSynced) score += 100;
    else if (hasPlain) score += 25;
    else if (item.instrumental) score += wantsInstrumental ? 20 : -80;

    // Penalize accidental instrumental variants when searching for vocal track
    if (
      !wantsInstrumental &&
      (item.instrumental ||
        itemTitle.includes("instrumental") ||
        itemTitle.includes("off vocal"))
    ) {
      score -= 45;
    }

    // Duration proximity is the strongest signal for sync alignment
    if (
      query.duration &&
      query.duration > 10 &&
      item.duration &&
      item.duration > 10
    ) {
      const diff = Math.abs(item.duration - query.duration);
      if (diff <= 1.5) score += 45;
      else if (diff <= 3.5) score += 32;
      else if (diff <= 7) score += 14;
      else if (diff <= 15) score -= 10;
      else score -= 45;
    }

    // Title overlap
    if (normTitle && itemTitle) {
      if (itemTitle === normTitle) score += 28;
      else if (itemTitle.includes(normTitle) || normTitle.includes(itemTitle))
        score += 18;
      else {
        const tokens = normTitle.split(" ").filter((t) => t.length >= 2);
        const hits = tokens.filter((t) => itemTitle.includes(t)).length;
        if (tokens.length > 0) score += Math.round((hits / tokens.length) * 16);
      }
    }

    // Artist match
    if (normArtist && itemArtist) {
      if (itemArtist === normArtist) score += 22;
      else if (
        itemArtist.includes(normArtist) ||
        normArtist.includes(itemArtist)
      )
        score += 14;
    }

    // Slightly favor finer-grained synced lines (more line breaks = cleaner phrase pacing)
    if (!isWordSynced && item.syncedLyrics) {
      const lineCount = item.syncedLyrics
        .split(/\r?\n/)
        .filter((l) => l.trim()).length;
      score += Math.min(12, Math.floor(lineCount / 6));
    }

    if (score > bestScore) {
      bestScore = score;
      best = item;
    }
  }

  return bestScore > 0 ? best : null;
}

/**
 * Build smart LRCLIB search queries from raw track titles (handles bilingual Japanese/English titles
 * like "大地の閾を探して -Looking for Edge of Ground-").
 */
export function buildSearchQueries(title: string, artist?: string): string[] {
  const cleanArtist =
    artist &&
    artist !== "Nhạc trên máy" &&
    artist !== "Âm thanh hệ thống" &&
    artist !== "Không mở được tệp"
      ? artist.trim()
      : "";

  const queries: string[] = [];
  const pushUnique = (q: string) => {
    const trimmed = q.replace(/\s+/g, " ").trim();
    if (trimmed.length >= 2 && !queries.includes(trimmed))
      queries.push(trimmed);
  };

  // Extract subtitle between dashes or brackets (e.g. "-Looking for Edge of Ground-" or "[Looking for Edge of Ground]")
  const dashSub = title.match(/[-–—]\s*([^-–—]{3,})\s*[-–—]?$/);
  const bracketSub = title.match(/[\[(（]([^[\]()（）]{3,})[\])）]/);
  const primaryPart = title
    .replace(/[-–—]\s*[^-–—]{3,}\s*[-–—]?$/, "")
    .replace(/[\[(（][^[\]()（）]{3,}[\])）]/g, "")
    .trim();

  if (cleanArtist) {
    pushUnique(`${title} ${cleanArtist}`);
    if (dashSub?.[1]) pushUnique(`${dashSub[1].trim()} ${cleanArtist}`);
    if (bracketSub?.[1]) pushUnique(`${bracketSub[1].trim()} ${cleanArtist}`);
    if (primaryPart && primaryPart !== title)
      pushUnique(`${primaryPart} ${cleanArtist}`);
  } else {
    pushUnique(title);
  }

  if (dashSub?.[1]) pushUnique(dashSub[1].trim());
  if (bracketSub?.[1]) pushUnique(bracketSub[1].trim());
  if (primaryPart && primaryPart !== title) pushUnique(primaryPart);
  pushUnique(title);

  return queries.slice(0, 4);
}

let requestId = 0;
function androidSearch(query: string, signal?: AbortSignal): Promise<LrclibRecord[]> {
  const host = window as any;
  const id = ++requestId;
  return new Promise((resolve, reject) => {
    const cleanup = () => {
      clearTimeout(timer);
      signal?.removeEventListener("abort", abort);
      if (host.pawResult === receive) delete host.pawResult;
    };
    const abort = () => {
      cleanup();
      reject(new DOMException("Cancelled", "AbortError"));
    };
    const receive = (token: number, data: string | null) => {
      if (id !== token) return;
      cleanup();
      try {
        const rows = data && JSON.parse(data);
        if (!Array.isArray(rows)) throw new Error("LRCLIB unavailable");
        resolve(rows);
      } catch (err) { reject(err); }
    };
    const timer = window.setTimeout(() => receive(id, null), 13000);
    signal?.addEventListener("abort", abort, { once: true });
    host.pawResult = receive;
    host.PawAndroid.searchLyrics(id, query);
  });
}

export async function fetchLrclibLyrics(params: {
  title: string;
  artist?: string;
  duration?: number;
  signal?: AbortSignal;
}): Promise<ParsedLyrics | null> {
  const title = params.title.trim();
  const artist = (params.artist || "").trim();
  const duration =
    params.duration && Number.isFinite(params.duration) && params.duration > 0
      ? Math.round(params.duration)
      : undefined;

  if (!title) return null;

  const cacheKey = `${normalizeMatchText(title)}::${normalizeMatchText(artist)}::${duration ?? 0}`;
  if (lyricsCache.has(cacheKey)) {
    return lyricsCache.get(cacheKey) ?? null;
  }

  const headers = {
    Accept: "application/json",
  };

  const candidates: LrclibRecord[] = [];
  const seenIds = new Set<number>();

  const addRecord = (rec: LrclibRecord | null | undefined) => {
    if (!rec || typeof rec !== "object" || typeof rec.id !== "number") return;
    if (seenIds.has(rec.id)) return;
    seenIds.add(rec.id);
    candidates.push(rec);
  };

  // Search across normalized & bilingual variants via /api/search (returns 200 OK with all variants
  // so we can compare and strictly prioritize true word-by-word sync entries).
  const validArtist =
    artist &&
    artist !== "Nhạc trên máy" &&
    artist !== "Âm thanh hệ thống" &&
    artist !== "Không mở được tệp";

  const queries = buildSearchQueries(title, validArtist ? artist : undefined);
  for (const q of queries) {
    if (params.signal?.aborted) break;
    try {
      let list: LrclibRecord[];
      if (typeof window !== "undefined" && (window as any).PawAndroid) {
        list = await androidSearch(q, params.signal);
      } else {
        const res = await fetch(
          `${LRCLIB_BASE}/search?q=${encodeURIComponent(q)}`,
          { headers, signal: params.signal },
        );
        if (!res.ok) continue;
        list = await res.json();
      }
      if (Array.isArray(list)) {
        for (const item of list) addRecord(item);
      }
      // If we already found a true word-synced match with close duration, stop searching early
      const earlyBest = pickBestLrclibCandidate(candidates, {
        title,
        artist: validArtist ? artist : undefined,
        duration,
      });
      if (
        earlyBest &&
        (earlyBest.hasWordSync || hasEnhancedWordTags(earlyBest.syncedLyrics))
      ) {
        break;
      }
    } catch (err) {
      if ((err as Error).name === "AbortError") throw err;
      if (typeof window !== "undefined" && (window as any).PawAndroid) {
        if (!candidates.length) throw err;
        break;
      }
    }
  }

  const best = pickBestLrclibCandidate(candidates, {
    title,
    artist: validArtist ? artist : undefined,
    duration,
  });

  const parsed = best ? parseLrclibRecord(best, duration) : null;
  if (parsed && !params.signal?.aborted) lyricsCache.set(cacheKey, parsed);
  return parsed;
}

/**
 * Pure lookup: compute active line, active word, and smooth 0..1 fill progress for `currentTime`.
 */
export function getActiveLyricState(
  lyrics: ParsedLyrics | null,
  currentTime: number,
): ActiveLyricState {
  if (!lyrics || !lyrics.lines.length) {
    return {
      lineIndex: -1,
      wordIndex: -1,
      wordProgress: 0,
      inInterlude: false,
      nextLineIndex: -1,
      interludeProgress: 0,
    };
  }

  const lines = lyrics.lines;
  const t = Math.max(0, currentTime);

  // Before first lyric line (intro)
  const firstNonEmpty = lines.findIndex((l) => l.text.length > 0);
  if (firstNonEmpty === -1) {
    return {
      lineIndex: -1,
      wordIndex: -1,
      wordProgress: 0,
      inInterlude: true,
      nextLineIndex: -1,
      interludeProgress: 0,
    };
  }

  if (t < lines[firstNonEmpty].start) {
    const startWait = Math.max(0.1, lines[firstNonEmpty].start);
    return {
      lineIndex: -1,
      wordIndex: -1,
      wordProgress: 0,
      inInterlude: true,
      nextLineIndex: firstNonEmpty,
      interludeProgress: Math.max(0, Math.min(1, t / startWait)),
    };
  }

  // Binary search for the latest line with start <= t
  let lo = 0;
  let hi = lines.length - 1;
  let idx = 0;
  while (lo <= hi) {
    const mid = (lo + hi) >> 1;
    if (lines[mid].start <= t) {
      idx = mid;
      lo = mid + 1;
    } else {
      hi = mid - 1;
    }
  }

  const line = lines[idx];

  // Explicit empty interlude marker line or long gap after line.end
  if (!line.text || t > line.end + 1.2) {
    let nextIdx = -1;
    for (let i = idx + 1; i < lines.length; i++) {
      if (lines[i].text.length > 0) {
        nextIdx = i;
        break;
      }
    }
    const gapStart = line.text ? line.end : line.start;
    const gapEnd = nextIdx !== -1 ? lines[nextIdx].start : gapStart + 4;
    const interludeProgress =
      gapEnd > gapStart
        ? Math.max(0, Math.min(1, (t - gapStart) / (gapEnd - gapStart)))
        : 0;

    return {
      lineIndex: line.text ? idx : -1,
      wordIndex: line.text ? line.words.length : -1,
      wordProgress: 1,
      inInterlude: true,
      nextLineIndex: nextIdx,
      interludeProgress,
    };
  }

  // Find active word inside the line
  const words = line.words;
  if (!words.length) {
    return {
      lineIndex: idx,
      wordIndex: -1,
      wordProgress: 0,
      inInterlude: false,
      nextLineIndex: idx + 1 < lines.length ? idx + 1 : -1,
      interludeProgress: 0,
    };
  }

  let wordIndex = 0;
  for (let wi = 0; wi < words.length; wi++) {
    if (t >= words[wi].start) wordIndex = wi;
    else break;
  }

  const word = words[wordIndex];
  const span = Math.max(0.05, word.end - word.start);
  const wordProgress = Math.max(0, Math.min(1, (t - word.start) / span));

  return {
    lineIndex: idx,
    wordIndex,
    wordProgress,
    inInterlude: false,
    nextLineIndex: idx + 1 < lines.length ? idx + 1 : -1,
    interludeProgress: 0,
  };
}
