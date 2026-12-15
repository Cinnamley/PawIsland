import test from "node:test";
import assert from "node:assert/strict";
import {
  DEFAULT_SOUNDSCAPE,
  applySoundscapePreset,
  computeSkyAtmosphere,
  getSoundscapeSummary,
  normalizeSoundscapeState,
  setSoundscapeLayerVolume,
  setSoundscapeMaster,
  toggleSoundscapePlaying,
} from "./soundscape";

test("applySoundscapePreset updates layers, starts playback, and computes sky atmosphere", () => {
  const state = applySoundscapePreset(DEFAULT_SOUNDSCAPE, "campfire", true);
  assert.equal(state.playing, true);
  assert.equal(state.preset, "campfire");
  assert.equal(state.layers.fire, 72);
  assert.equal(state.layers.rain, 0);

  const sky = computeSkyAtmosphere(state);
  assert.equal(sky.rain, 0);
  assert.ok(sky.fire > 0.4 && sky.fire < 0.6);
  assert.ok(sky.wind > 0.1);
  assert.equal(getSoundscapeSummary(state), "Bếp lửa");
});

test("paused or muted soundscape always emits zero sky atmosphere and clean summary", () => {
  const playing = applySoundscapePreset(DEFAULT_SOUNDSCAPE, "rainy-night", true);
  assert.ok(computeSkyAtmosphere(playing).rain > 0.4);

  const paused = toggleSoundscapePlaying(playing);
  assert.equal(paused.playing, false);
  assert.deepEqual(computeSkyAtmosphere(paused), { rain: 0, fire: 0, wind: 0 });
  assert.equal(getSoundscapeSummary(paused), "Đang tắt");

  const muted = setSoundscapeMaster(playing, 0);
  assert.deepEqual(computeSkyAtmosphere(muted), { rain: 0, fire: 0, wind: 0 });
  assert.equal(getSoundscapeSummary(muted), "Đang tắt");
});

test("custom layer mix transitions to custom preset and clamps bounds safely", () => {
  let state = applySoundscapePreset(DEFAULT_SOUNDSCAPE, "rainy-night", true);
  state = setSoundscapeLayerVolume(state, "brown", 140);
  assert.equal(state.layers.brown, 100);
  assert.equal(state.preset, "custom");
  assert.equal(getSoundscapeSummary(state), "Mưa đêm +2");

  // Zeroing every layer stops playback cleanly
  state = setSoundscapeLayerVolume(state, "rain", 0);
  state = setSoundscapeLayerVolume(state, "wind", 0);
  state = setSoundscapeLayerVolume(state, "brown", 0);
  assert.equal(state.playing, false);

  // Toggling play back on restores default starter mix so play is never silent
  const resumed = toggleSoundscapePlaying(state);
  assert.equal(resumed.playing, true);
  assert.equal(resumed.preset, "rainy-night");
  assert.equal(resumed.layers.rain, 68);
});

test("normalizeSoundscapeState sanitizes stored data and never auto-plays on cold load", () => {
  const restored = normalizeSoundscapeState({
    playing: true,
    master: 82,
    layers: { rain: 0, fire: 72, wind: 22, brown: 0 },
    syncWithFocus: true,
  });
  assert.equal(restored.playing, false);
  assert.equal(restored.master, 82);
  assert.equal(restored.preset, "campfire");
  assert.equal(restored.syncWithFocus, true);
});
