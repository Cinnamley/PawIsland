import test from "node:test";
import assert from "node:assert/strict";
import {
  parseLrclibLyricsfile,
  parseLrc,
  parseLrclibRecord,
  pickBestLrclibCandidate,
  buildSearchQueries,
  getActiveLyricState,
  segmentLineIntoTokens,
  type LrclibRecord,
} from "./lyrics";

test("parseLrclibLyricsfile parses LRCLIB YAML word-by-word timestamps accurately", () => {
  const sampleYaml = `version: '1.0'
metadata:
  title: Idol
  artist: YOASOBI
  duration_ms: 213000
lines:
- text: Couldn't beat her smile
  start_ms: 550
  end_ms: 3454
  words:
  - text: 'Couldn''t '
    start_ms: 550
  - text: 'beat '
    start_ms: 1123
  - text: 'her '
    start_ms: 1326
  - text: smile
    start_ms: 1430
- text: So mysterious
  start_ms: 5000
  end_ms: 6018
  words:
  - text: 'So '
    start_ms: 5000
  - text: mysterious
    start_ms: 5219
`;
  const parsed = parseLrclibLyricsfile(sampleYaml, 213);
  assert.ok(parsed);
  assert.equal(parsed.hasWordSync, true);
  assert.equal(parsed.lines.length, 2);
  assert.equal(parsed.lines[0].words[0].text, "Couldn't ");
  assert.equal(parsed.lines[0].words[0].start, 0.55);
  assert.equal(parsed.lines[0].words[0].end, 1.123);
  assert.equal(parsed.lines[0].words[3].text, "smile");
  assert.equal(parsed.lines[0].words[3].end, 3.454);
});

test("parseLrc handles Enhanced LRC <mm:ss.xx> word tags with native word timing", () => {
  const elrc =
    "[00:10.00] <00:10.00>Hello <00:10.60>world <00:11.20>again\n[00:13.00] <00:13.00>Next <00:13.50>line";
  const parsed = parseLrc(elrc, 30);
  assert.equal(parsed.hasWordSync, true);
  assert.equal(parsed.lines.length, 2);
  assert.equal(parsed.lines[0].words.length, 3);
  assert.equal(parsed.lines[0].words[1].text, "world ");
  assert.equal(parsed.lines[0].words[1].start, 10.6);
  assert.equal(parsed.lines[0].words[1].end, 11.2);
});

test("parseLrc synthesizes smooth word-by-word timing for standard Japanese LRC", () => {
  const lrc =
    "[00:20.30] 醒めない正夢\n[00:25.73] 止まないおとぎ話\n[00:31.26] 産まれた大地は";
  const parsed = parseLrc(lrc, 502);
  assert.equal(parsed.hasWordSync, false);
  assert.equal(parsed.lines.length, 3);
  assert.ok(parsed.lines[0].words.length >= 2);
  assert.equal(parsed.lines[0].words[0].start, 20.3);
  assert.ok(
    parsed.lines[0].words[parsed.lines[0].words.length - 1].end <= 25.73,
  );
});

test("pickBestLrclibCandidate strongly prioritizes word-by-word sync over line sync", () => {
  const lineOnly: LrclibRecord = {
    id: 1,
    trackName: "Test Song",
    artistName: "Artist",
    duration: 210,
    hasWordSync: false,
    syncedLyrics: "[00:01.00] Line one\n[00:04.00] Line two",
  };
  const wordSynced: LrclibRecord = {
    id: 2,
    trackName: "Test Song",
    artistName: "Artist",
    duration: 211,
    hasWordSync: true,
    lyricsfile:
      "version: '1.0'\nlines:\n- text: Line one\n  start_ms: 1000\n  end_ms: 3000\n  words:\n  - text: 'Line '\n    start_ms: 1000\n  - text: one\n    start_ms: 1800\n",
  };
  const chosen = pickBestLrclibCandidate([lineOnly, wordSynced], {
    title: "Test Song",
    artist: "Artist",
    duration: 210,
  });
  assert.equal(chosen?.id, 2);
});

test("buildSearchQueries extracts bilingual English subtitle from Japanese Camellia title", () => {
  const queries = buildSearchQueries(
    "大地の閾を探して -Looking for Edge of Ground-",
    "Camellia",
  );
  assert.ok(queries.some((q) => q.includes("Looking for Edge of Ground")));
  assert.ok(queries.some((q) => q.includes("大地の閾を探して")));
});

test("getActiveLyricState tracks intro interlude, active word progress, and next line", () => {
  const parsed = parseLrclibRecord({
    id: 10,
    trackName: "Demo",
    artistName: "Artist",
    duration: 60,
    hasWordSync: true,
    lyricsfile:
      "version: '1.0'\nlines:\n- text: Hello world\n  start_ms: 10000\n  end_ms: 12000\n  words:\n  - text: 'Hello '\n    start_ms: 10000\n  - text: world\n    start_ms: 11000\n",
  });
  assert.ok(parsed);
  assert.equal(parsed.mode, "word");

  const intro = getActiveLyricState(parsed, 5);
  assert.equal(intro.inInterlude, true);
  assert.equal(intro.nextLineIndex, 0);
  assert.equal(intro.interludeProgress, 0.5);

  const midFirstWord = getActiveLyricState(parsed, 10.5);
  assert.equal(midFirstWord.inInterlude, false);
  assert.equal(midFirstWord.lineIndex, 0);
  assert.equal(midFirstWord.wordIndex, 0);
  assert.ok(Math.abs(midFirstWord.wordProgress - 0.5) < 0.01);

  const secondWord = getActiveLyricState(parsed, 11.75);
  assert.equal(secondWord.wordIndex, 1);
  assert.ok(Math.abs(secondWord.wordProgress - 0.75) < 0.01);
});

test("segmentLineIntoTokens preserves spacing for Latin/Vietnamese words", () => {
  const tokens = segmentLineIntoTokens("Xin chào thế giới");
  assert.deepEqual(tokens, ["Xin ", "chào ", "thế ", "giới"]);
});
