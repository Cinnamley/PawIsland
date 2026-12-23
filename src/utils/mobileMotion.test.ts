import test from "node:test";
import assert from "node:assert/strict";
import {
  advanceWaterField,
  bloomResponse,
  chargeSweepState,
  chevronTip,
  clearWaterField,
  computeHaloSpeedDeg,
  createBeatHistory,
  createGlitchMotion,
  createWaterField,
  glitchOffsetPx,
  pulseTrailAlpha,
  pulseTrailTravel,
  resetGlitchMotion,
  sampleBeatHistory,
  springStep,
  updateGlitchMotion,
  waterHeightAt,
  waterOpticsOffset,
  waterProfile,
} from "./mobileMotion.ts";
import { DEFAULT_MOBILE_PREFS, applyVfxPreset } from "./mobilePreview.ts";

test("sampleBeatHistory ignores silence and gates rapid retriggers", () => {
  const history = createBeatHistory();
  assert.equal(sampleBeatHistory(history, 100, 0.02), false);
  assert.equal(history.count, 0);

  // Real kick triggers an attack
  assert.equal(sampleBeatHistory(history, 200, 0.72, 1.6, 155), true);
  assert.equal(history.count, 1);

  // Too close in time -> gated by cooldown
  assert.equal(sampleBeatHistory(history, 250, 0.9, 1.6, 155), false);
  assert.equal(history.count, 1);

  // After cooldown -> triggers again
  assert.equal(sampleBeatHistory(history, 420, 0.85, 1.6, 155), true);
  assert.equal(history.count, 2);

  // Silence eventually expires old hits
  sampleBeatHistory(history, 1800, 0.0, 1.6, 155);
  assert.equal(history.count, 0);
});

test("waterProfile and waterHeightAt stay strictly bounded [0, 1]", () => {
  assert.equal(waterProfile(-1), 0);
  assert.equal(waterProfile(1), 0);
  assert.equal(waterProfile(0), 1);
  assert.ok(waterProfile(0.5) > 0 && waterProfile(0.5) < 1);
  assert.equal(waterHeightAt(0), 0);
  assert.equal(waterHeightAt(1), 1);
  assert.ok(waterHeightAt(0.5) > 0.5);
});

test("advanceWaterField propagates outgoing wave packets and decays to calm", () => {
  const field = createWaterField(1.8);
  advanceWaterField(field, 1000, 0.95, 0, 1, 1, 1);
  assert.ok(field.energy > 0.2);

  // Strong kick should emit parabolic spray droplets
  let aliveDrops = 0;
  for (let i = 0; i < field.dropAlive.length; i++) aliveDrops += field.dropAlive[i];
  assert.ok(aliveDrops >= 1);

  // Packet advances outward cleanly
  advanceWaterField(field, 1180, 0.02, 0, 1, 0, 1);
  let maxH = 0;
  for (let i = 0; i < field.height.length; i++) {
    if (field.height[i] > maxH) maxH = field.height[i];
  }
  assert.ok(maxH > 0);

  // Clear resets energy completely
  clearWaterField(field);
  assert.equal(field.energy, 0);
});

test("bloomResponse uses soft knee and clamps below gate to zero", () => {
  assert.equal(bloomResponse(0), 0);
  assert.equal(bloomResponse(0.1, 0.72, 1), 0);
  const mid = bloomResponse(0.65, 0.72, 1);
  const peak = bloomResponse(1, 0.72, 1);
  assert.ok(mid > 0 && mid < peak);
  assert.ok(peak <= 1.75);
});

test("chevronTip progresses monotonically from -unit past span", () => {
  const start = chevronTip(0, 60, 8);
  const mid = chevronTip(0.5, 60, 8);
  const end = chevronTip(1, 60, 8);
  assert.equal(start, -8);
  assert.ok(mid > start && mid < end);
  assert.ok(end > 60);
});

test("pulseTrail curves rise smoothly and vanish at boundaries", () => {
  assert.equal(pulseTrailAlpha(0, 0.8), 0);
  assert.equal(pulseTrailAlpha(1, 0.8), 0);
  assert.ok(pulseTrailAlpha(0.25, 0.8) > pulseTrailAlpha(0.75, 0.8));
  assert.ok(pulseTrailTravel(0.5, 300) > 0);
});

test("springStep settles cleanly onto target without diverging", () => {
  let state = { value: 0, velocity: 0 };
  for (let i = 0; i < 60; i++) {
    state = springStep(state, 1, 1 / 60, 220, 26);
  }
  assert.ok(Math.abs(state.value - 1) < 0.02);
  assert.ok(Math.abs(state.velocity) < 0.2);
});

test("computeHaloSpeedDeg stops completely when paused or reduced motion", () => {
  assert.equal(computeHaloSpeedDeg(0.8, false, false), 0);
  assert.equal(computeHaloSpeedDeg(0.8, true, true), 0);
  assert.ok(computeHaloSpeedDeg(0.9, true, false) > computeHaloSpeedDeg(0.1, true, false));
});

test("waterOpticsOffset returns zero on flat slope and bends symmetrically", () => {
  assert.equal(waterOpticsOffset(0, 12), 0);
  assert.equal(waterOpticsOffset(0.5, 0), 0);
  const pos = waterOpticsOffset(0.6, 14);
  const neg = waterOpticsOffset(-0.6, 14);
  assert.ok(pos > 0);
  assert.ok(Math.abs(pos + neg) < 1e-6);
});

test("chargeSweepState stays inactive outside 960ms window and peaks smoothly", () => {
  assert.equal(chargeSweepState(-10).active, false);
  assert.equal(chargeSweepState(1000).active, false);
  const mid = chargeSweepState(480);
  assert.equal(mid.active, true);
  assert.ok(mid.progress > 0.5 && mid.progress < 1);
  assert.ok(mid.alpha > 0.9);
});

test("GlitchMotion gates quiet signals and decays cleanly after onset", () => {
  const g = createGlitchMotion();
  updateGlitchMotion(g, 100, 0.2, 0.1, 1, 65);
  assert.equal(g.power[0], 0);
  assert.equal(glitchOffsetPx(g, 0, 2, 24), 0);

  // Heavy kick above threshold triggers directional tear
  updateGlitchMotion(g, 200, 0.92, 0.3, 1, 65);
  assert.ok(g.power[0] > 0.4);
  assert.ok(glitchOffsetPx(g, 0, 2, 24) > 0);
  assert.equal(g.power[1], 0);

  // Reset restores stillness
  resetGlitchMotion(g);
  assert.equal(g.power[0], 0);
});

test("applyVfxPreset configures Chill, Cyber, Glitch, and Overdrive cleanly", () => {
  const chill = applyVfxPreset(DEFAULT_MOBILE_PREFS, "chill");
  assert.equal(chill.edgeGlitch, false);
  assert.equal(chill.waterDroplets, false);
  assert.equal(chill.edgeBands, false);

  const glitch = applyVfxPreset(DEFAULT_MOBILE_PREFS, "glitch");
  assert.equal(glitch.edgeGlitch, true);
  assert.equal(glitch.waterDroplets, true);
  assert.ok(glitch.glitchThreshold < chill.glitchThreshold);

  const over = applyVfxPreset(DEFAULT_MOBILE_PREFS, "overdrive");
  assert.equal(over.edgeGlitch, true);
  assert.ok(over.waterGain > glitch.waterGain);
});
