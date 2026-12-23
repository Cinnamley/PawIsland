import test from "node:test";
import assert from "node:assert/strict";
import {
  backingAlpha,
  clampTransparency,
  computeMobileDockGeometry,
  computePreviewModeLayout,
  getAndroidPageSize,
  nextMobileState,
  resolveFilterColors,
} from "./mobilePreview";

test("resolveFilterColors preserves theme accent for Original and applies SoundScene palettes", () => {
  const original = resolveFilterColors(0, "#ffb7c6");
  assert.deepEqual(original, { primary: "#ffb7c6", secondary: "#ffb7c6" });

  const aurora = resolveFilterColors(1, "#ffb7c6");
  assert.deepEqual(aurora, { primary: "#62f6c8", secondary: "#8192ff" });

  const nebula = resolveFilterColors(3, "#b7c8ff");
  assert.deepEqual(nebula, { primary: "#d6a0ff", secondary: "#67ceff" });
});

test("clampTransparency and backingAlpha match Ui.backing() bounds", () => {
  assert.equal(clampTransparency(-12), 0);
  assert.equal(clampTransparency(150), 100);
  assert.equal(clampTransparency(Number.NaN), 40);
  assert.equal(backingAlpha(0), 1);
  assert.equal(backingAlpha(40), 0.6);
  assert.equal(backingAlpha(100), 0);
});

test("getAndroidPageSize matches exact IslandView.java dimensions", () => {
  const musicIdle = getAndroidPageSize("music", false, 46);
  assert.deepEqual(musicIdle, {
    width: 460,
    height: 266,
    radius: 26,
    petSize: 191,
    petLeft: 4,
  });

  const musicPlaying = getAndroidPageSize("music", true, 46);
  assert.equal(musicPlaying.width, 460);
  assert.equal(musicPlaying.height, 390);
  assert.equal(musicPlaying.petSize, 73);
  assert.equal(musicPlaying.petLeft, 18);

  const lyrics = getAndroidPageSize("lyrics", true);
  assert.equal(lyrics.width, 484);
  assert.equal(lyrics.height, 380);

  const space = getAndroidPageSize("space", true);
  assert.equal(space.width, 484);
  assert.equal(space.height, 412);
});

test("computeMobileDockGeometry scales cleanly within container width", () => {
  const dock = computeMobileDockGeometry("dock", false, 340);
  assert.ok(dock.width < 120 && dock.height <= 36);

  const mini = computeMobileDockGeometry("mini", false, 340);
  assert.ok(mini.width > 200 && mini.width < 320);

  const expanded = computeMobileDockGeometry("expanded", false, 340);
  assert.equal(expanded.width, 324);
});

test("nextMobileState steps smoothly between dock, mini, expanded, and settings", () => {
  assert.equal(nextMobileState("dock", "expand"), "mini");
  assert.equal(nextMobileState("mini", "expand"), "expanded");
  assert.equal(nextMobileState("expanded", "collapse"), "mini");
  assert.equal(nextMobileState("settings", "collapse"), "mini");
  assert.equal(nextMobileState("mini", "collapse"), "dock");
});

test("computePreviewModeLayout toggles PC and Mobile visibility properly", () => {
  assert.deepEqual(computePreviewModeLayout("split"), {
    showPc: true,
    showMobile: true,
  });
  assert.deepEqual(computePreviewModeLayout("pc"), {
    showPc: true,
    showMobile: false,
  });
  assert.deepEqual(computePreviewModeLayout("mobile"), {
    showPc: false,
    showMobile: true,
  });
});
