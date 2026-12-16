import test from "node:test";
import assert from "node:assert/strict";
import { resolvePetMood, formatDuration, IDLE_SLEEP_MS } from "./petMood";
import {
  createFocusState,
  selectFocusPreset,
  toggleFocus,
  tickFocus,
  resetFocus,
  formatFocusCountdown,
  focusProgress,
} from "./focusTimer";
import { DEFAULT_PREFS, normalizePrefs } from "./prefs";
import { parseId3v2, stripAudioExtension } from "./audioMeta";

test("resolvePetMood prioritizes tired on high CPU or RAM", () => {
  assert.equal(
    resolvePetMood({ hour: 14, cpu: 90, ram: 40, idleMs: 0, playing: true }),
    "tired",
  );
  assert.equal(
    resolvePetMood({ hour: 2, cpu: 20, ram: 91, idleMs: IDLE_SLEEP_MS, playing: false }),
    "tired",
  );
});

test("resolvePetMood transitions to sleepy late at night or after prolonged idle", () => {
  assert.equal(
    resolvePetMood({ hour: 23, cpu: 15, ram: 45, idleMs: 0, playing: true }),
    "sleepy",
  );
  assert.equal(
    resolvePetMood({ hour: 3, cpu: 10, ram: 40, idleMs: 0, playing: false }),
    "sleepy",
  );
  assert.equal(
    resolvePetMood({ hour: 15, cpu: 12, ram: 45, idleMs: IDLE_SLEEP_MS, playing: false }),
    "sleepy",
  );
  assert.equal(
    resolvePetMood({ hour: 15, cpu: 12, ram: 45, idleMs: IDLE_SLEEP_MS, playing: true }),
    "normal",
  );
});

test("formatDuration handles normal and invalid durations safely", () => {
  assert.equal(formatDuration(0), "0:00");
  assert.equal(formatDuration(-5), "0:00");
  assert.equal(formatDuration(Number.NaN), "0:00");
  assert.equal(formatDuration(65.9), "1:05");
  assert.equal(formatDuration(245), "4:05");
});

test("focusTimer transitions through start, tick, completion, and reset", () => {
  let state = selectFocusPreset(15);
  assert.equal(state.remainingSec, 900);
  assert.equal(formatFocusCountdown(state.remainingSec), "15:00");
  assert.equal(focusProgress(state), 0);

  state = toggleFocus(state);
  assert.equal(state.running, true);

  const mid = tickFocus(state, 300);
  assert.equal(mid.justCompleted, false);
  assert.equal(mid.state.remainingSec, 600);
  assert.equal(formatFocusCountdown(mid.state.remainingSec), "10:00");
  assert.equal(Math.round(focusProgress(mid.state) * 100), 33);

  const done = tickFocus(mid.state, 600);
  assert.equal(done.justCompleted, true);
  assert.equal(done.state.running, false);
  assert.equal(done.state.completed, true);
  assert.equal(done.state.remainingSec, 0);

  // Toggling a completed timer restarts a fresh session cleanly
  const restarted = toggleFocus(done.state);
  assert.equal(restarted.running, true);
  assert.equal(restarted.completed, false);
  assert.equal(restarted.remainingSec, 900);

  const reset = resetFocus(restarted);
  assert.equal(reset.running, false);
  assert.equal(reset.remainingSec, 900);
  assert.deepEqual(reset, createFocusState(15));
});

test("normalizePrefs migrates legacy saved settings and clamps out-of-range values", () => {
  assert.equal(normalizePrefs({skin:"layered"}).skin,"layered");
  assert.equal(normalizePrefs({skin:"unknown"}).skin,"shark");
  const migrated = normalizePrefs({ theme: 99, glass: 10, motion: 999, stars: false });
  assert.equal(migrated.theme, 3);
  assert.equal(migrated.glass, 10);
  assert.equal(migrated.motion, 150);
  assert.equal(migrated.stars, false);
  assert.equal(migrated.calm, DEFAULT_PREFS.calm);
  assert.equal(migrated.hideFullscreen, DEFAULT_PREFS.hideFullscreen);
});

test("parseId3v2 extracts UTF-8 title and artist frames and falls back cleanly", () => {
  assert.equal(stripAudioExtension("lofi-rain.mp3"), "lofi-rain");

  const titleBytes = new TextEncoder().encode("Night Fox");
  const artistBytes = new TextEncoder().encode("Kemono Lo-Fi");

  function makeFrame(id: string, textBytes: Uint8Array): Uint8Array {
    const size = 1 + textBytes.length;
    const buf = new Uint8Array(10 + size);
    for (let i = 0; i < 4; i++) buf[i] = id.charCodeAt(i);
    buf[4] = (size >>> 24) & 0xff;
    buf[5] = (size >>> 16) & 0xff;
    buf[6] = (size >>> 8) & 0xff;
    buf[7] = size & 0xff;
    buf[10] = 3; // UTF-8
    buf.set(textBytes, 11);
    return buf;
  }

  const f1 = makeFrame("TIT2", titleBytes);
  const f2 = makeFrame("TPE1", artistBytes);
  const bodySize = f1.length + f2.length;
  const tag = new Uint8Array(10 + bodySize);
  tag.set([0x49, 0x44, 0x33, 3, 0, 0], 0);
  tag[6] = (bodySize >>> 21) & 0x7f;
  tag[7] = (bodySize >>> 14) & 0x7f;
  tag[8] = (bodySize >>> 7) & 0x7f;
  tag[9] = bodySize & 0x7f;
  tag.set(f1, 10);
  tag.set(f2, 10 + f1.length);

  const parsed = parseId3v2(tag.buffer, "fallback.mp3");
  assert.equal(parsed.title, "Night Fox");
  assert.equal(parsed.artist, "Kemono Lo-Fi");
});

test("Hub preferences migrate without enabling automatic collapse", () => {
  const old=normalizePrefs({theme:1, motion:125});
  assert.equal(old.dance,true);
  assert.equal(old.peek,true);
  assert.equal(old.fold,false);
  const custom=normalizePrefs({...old,dance:false,peek:false,fold:true});
  assert.deepEqual(custom,{...old,dance:false,peek:false,fold:true});
});

test("focus countdown catches up after suspension and completes once", () => {
  const started=toggleFocus(createFocusState(15));
  const resumed=tickFocus(started,825);
  assert.equal(resumed.state.remainingSec,75);
  const end=tickFocus(resumed.state,100);
  assert.equal(end.justCompleted,true);
  assert.equal(tickFocus(end.state,1).justCompleted,false);
});

test("desktop layout and listening preferences enforce the native limits", () => {
  const prefs = normalizePrefs({ glass: -2, horizontal: 101, gap: 2000, foldSeconds: 1, player: 1, onlineLyrics: false });
  assert.equal(prefs.glass, 0);
  assert.equal(prefs.horizontal, 100);
  assert.equal(prefs.gap, 160);
  assert.equal(prefs.foldSeconds, 3);
  assert.equal(prefs.player, "");
  assert.equal(prefs.onlineLyrics, false);
  assert.equal(normalizePrefs({player:"Music", foldSeconds:30}).foldSeconds, 20);
});
