import test from "node:test";
import assert from "node:assert/strict";
import {
  cleanSong, fetchRecordings, parseLrc, pickBestLrclibCandidate as pick,
  rankRecordings, type LrclibRecord,
} from "./lyrics";
import { currentCaption, timedLyrics } from "./captions";
import { alignVerse } from "./verses";
import { normalizePrefs } from "./prefs";

const query = { title: "ALL THE TIME", artist: "Release - Topic", duration: 162 };
const row: LrclibRecord = {
  id: 101, trackName: "All the Time", artistName: "One", duration: 162,
  syncedLyrics: "[00:00.00]First\n[00:04.40]Second",
};
test("YouTube Topic labels and upload suffixes do not replace the real artist", () => {
  assert.deepEqual(cleanSong(query.title,query.artist), { title: query.title, artist: "" });
  assert.deepEqual(cleanSong("Một - Đèn vàng (Official Music Video)", "Một - Topic"), { title:"Đèn vàng", artist:"Một" });
  assert.deepEqual(cleanSong("Đèn vàng - Một", "Một"), { title:"Đèn vàng", artist:"Một" });
  assert.deepEqual(cleanSong("Part I - The Return", "One"), { title:"Part I - The Return", artist:"One" });
});
test("Ambiguous title-only matches require a choice even when one has word timing", () => {
  const other = {...row, id:102, artistName:"Two", hasWordSync:true};
  assert.equal(pick([row,other],query),null);
  assert.equal(pick([row,other],{...query,artist:"One"})?.id,row.id);
  assert.equal(pick([row,other],{...query,artist:"Two"})?.id,other.id);
});
test("Do not substitute a studio version, a different song, or a substring of the artist", () => {
  assert.equal(pick([row],{...query,title:"All the Time (Live)"}),null);
  assert.equal(pick([{...row, artistName:"Someone"}],{...query,artist:"One"}),null);
  assert.equal(pick([{...row, artistName:"One feat. Two"}],{...query,artist:"One"})?.id,101);
  assert.equal(pick([{...row,trackName:"Other track",hasWordSync:true}],query),null);
  assert.equal(pick([{...row,trackName:"Đèn Vàng"}],{...query,title:"Den Vang"})?.id,101);
});
test("Duration tolerance gates automatic sync but leaves manual options available", () => {
  const other = {...row,duration:168};
  assert.equal(pick([other],query),null);
  assert.equal(pick([row],{...query,duration:undefined}),null);
  assert.equal(pick([{...row,duration:167}],query)?.id,101);
  assert.equal(rankRecordings([other],query)[0].row.id,101);
});
test("Negative shifts preserve the silent intro and alignment keeps millisecond precision", () => {
  assert.equal(alignVerse(1.475,3.5),-2025);
  assert.equal(alignVerse(120,0),120000);
  assert.equal(alignVerse(0,121),null);
  assert.equal(alignVerse(NaN,0),null);
  const lyrics = timedLyrics(row.syncedLyrics!);
  assert.equal(currentCaption(lyrics,-0.02),null);
  assert.equal(currentCaption(lyrics,0)?.line.text,"First");
});
test("Repeated timestamps, comma milliseconds and oversized expansions", () => {
  const parsed = parseLrc("[00:01,123][00:02,4]Hai\n[00:04.0]Ba");
  assert.deepEqual(parsed.lines.map(l=>l.start),[1.123,2.4,4]);
  assert.equal(parseLrc("[00:01.00]".repeat(2100)+"x".repeat(2000)).lines.length,0);
});
test("Requests normalize metadata, skip malformed rows, cache and abort cleanly", async t => {
  const urls: URL[] = [];
  t.mock.method(globalThis,"fetch",async (input:string) => {
    urls.push(new URL(input));
    return Response.json([row,{...row,id:111,duration:"162"},{...row,id:112,trackName:32},row]);
  });
  const controller = new AbortController();
  const data = await fetchRecordings(query,controller.signal,true);
  assert.equal(data.length,1);
  assert.equal(urls[0].searchParams.get("track_name"),query.title);
  assert.equal(urls[0].searchParams.has("artist_name"),false);
  await fetchRecordings(query,controller.signal);
  assert.equal(urls.length,1);
  controller.abort();
  await assert.rejects(fetchRecordings(query,controller.signal),{name:"AbortError"});
  assert.equal(urls.length,1);
});
test("LRCLIB server errors do not become permanent missing lyrics", async t => {
  const controller = new AbortController();
  const mock = t.mock.method(globalThis,"fetch", async () => new Response(null,{status:503}));
  await assert.rejects(fetchRecordings(query,controller.signal,true),/unavailable/);
  assert.equal(mock.mock.callCount(),1);
  mock.mock.mockImplementation(async () => Response.json([]));
  assert.deepEqual(await fetchRecordings(query,controller.signal),[]);
});
test("Changing tracks cancels the request without running any fallback", async t => {
  const controller = new AbortController();
  const mock = t.mock.method(globalThis,"fetch", async (_input:string, init:RequestInit) => {
    controller.abort();
    init.signal!.throwIfAborted();
  });
  await assert.rejects(fetchRecordings(query,controller.signal,true),{name:"AbortError"});
  assert.equal(mock.mock.callCount(),1);
});
test("Position, folding and opacity retain old settings and clamp invalid values", () => {
  const prefs = normalizePrefs({glass:0, gap:180, horizontal:-10,foldSeconds:99,player:5, onlineLyrics:false});
  assert.deepEqual([prefs.glass,prefs.gap,prefs.horizontal,prefs.foldSeconds,prefs.player,prefs.onlineLyrics],[0,160,0,20,"",false]);
  assert.equal(normalizePrefs({glass:85}).glass,85);
  assert.equal(normalizePrefs({}).horizontal,50);
});
