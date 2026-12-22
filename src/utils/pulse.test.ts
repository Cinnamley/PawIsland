import test from "node:test";
import assert from "node:assert/strict";
import { bloomResponse, speakerLight, stereoPan } from "./pulse";
import { normalizePrefs } from "./prefs";
import { createSpectrumPhysics, stepSpectrumPhysics } from "./rigPhysics";

test("Pulse gates silence, scales with gain and caps the brightest peaks", () => {
  assert.equal(bloomResponse(0.32, 1), 0);
  assert.equal(bloomResponse(1, 0), 0);
  assert.equal(bloomResponse(1, 1), 1);
  assert.equal(bloomResponse(2, 2), 1.75);
  assert.ok(bloomResponse(0.8, 1) > bloomResponse(0.6, 1));
});

test("Pulse fades away after playback stops", () => {
  const state = createSpectrumPhysics();
  stepSpectrumPhysics(state, [1], 0.05);
  assert.ok(bloomResponse(state.levels[0], 1) > 0);
  for (let i = 0; i < 30; i++) stepSpectrumPhysics(state, null, 1 / 60);
  assert.equal(bloomResponse(state.levels[0], 1), 0);
});

test("Bloom migrates old preferences and preserves an explicit zero", () => {
  assert.equal(normalizePrefs({}).bloom, 100);
  assert.equal(normalizePrefs({ bloom: 0 }).bloom, 0);
  assert.equal(normalizePrefs({ bloom: 999 }).bloom, 175);
});

test("Keep bars as default and restore Wave only when explicitly selected", () => {
  assert.equal(normalizePrefs({}).wave, false);
  assert.equal(normalizePrefs({ wave: "false" }).wave, false);
  assert.equal(normalizePrefs({ wave: true }).wave, true);
});

test("Stereo follows the active speaker and centers balanced or silent signals", () => {
  const bass = speakerLight([0.8, 0.2, 0, 0]);
  assert.equal(stereoPan(bass, 0), -1);
  assert.equal(stereoPan(0, bass), 1);
  assert.equal(stereoPan(bass, bass), 0);
  assert.equal(stereoPan(0, 0), 0);
  assert.ok(speakerLight([0, 0, 0.6, 0]) > 0);
  assert.equal(speakerLight([1, 1, 1, 1]), 1);
});

test("Desktop strips respect disabling and clamp persisted settings", () => {
  const p = normalizePrefs({stereoEdges:false, edgeWidth:9999, edgeGain:-3, edgeTrails:false});
  assert.equal(p.stereoEdges, false);
  assert.equal(p.edgeWidth, 112);
  assert.equal(p.edgeGain, 0);
  assert.equal(p.edgeTrails, false);
});
