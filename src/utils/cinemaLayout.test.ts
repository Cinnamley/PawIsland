import test from "node:test";
import assert from "node:assert/strict";
import {
  computeVerseSlotLayout,
  computeWordFillPercent,
  formatCinemaSubtitle,
} from "./cinemaLayout";

test("computeVerseSlotLayout scales active font size and expands spacing for wrapped phrases", () => {
  const shortCurrent = computeVerseSlotLayout("current", 24, false);
  const shortPast = computeVerseSlotLayout("past", 24, false);
  const shortNext = computeVerseSlotLayout("upcoming", 24, false);

  assert.equal(shortCurrent.y, 0);
  assert.equal(shortCurrent.fontSize, 24);
  assert.equal(shortPast.y, -58);
  assert.equal(shortNext.y, 58);
  assert.ok(shortNext.opacity > shortPast.opacity);

  const longCurrent = computeVerseSlotLayout("current", 44, false);
  const longNext = computeVerseSlotLayout("upcoming", 44, false);
  assert.equal(longCurrent.fontSize, 21);
  assert.ok(longNext.y > shortNext.y);

  const veryLongCurrent = computeVerseSlotLayout("current", 64, false);
  const veryLongNext = computeVerseSlotLayout("upcoming", 64, false);
  assert.equal(veryLongCurrent.fontSize, 19);
  assert.ok(veryLongNext.y > longNext.y);
});

test("computeVerseSlotLayout tightens spacing calmly during instrumental interludes", () => {
  const interludePast = computeVerseSlotLayout("past", 0, true);
  const interludeNext = computeVerseSlotLayout("upcoming", 0, true);
  assert.equal(interludePast.y, -52);
  assert.equal(interludeNext.y, 52);
});

test("computeWordFillPercent clamps out-of-range inputs and applies smooth pacing", () => {
  assert.equal(computeWordFillPercent(-0.4, false), 0);
  assert.equal(computeWordFillPercent(1.8, false), 100);
  assert.equal(computeWordFillPercent(Number.NaN, false), 0);
  assert.equal(computeWordFillPercent(0.5, true), 50);

  const smoothMid = computeWordFillPercent(0.5, false);
  assert.ok(smoothMid > 50 && smoothMid < 70);
});

test("formatCinemaSubtitle trims whitespace and provides clean fallback", () => {
  assert.deepEqual(formatCinemaSubtitle("  Paper Moon  ", " PawIsland "), {
    primary: "Paper Moon",
    secondary: "PawIsland",
  });
  assert.deepEqual(formatCinemaSubtitle("", ""), {
    primary: "Lời bài hát",
    secondary: "",
  });
});
