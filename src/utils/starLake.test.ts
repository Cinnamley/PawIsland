import { test } from "node:test";
import assert from "node:assert/strict";
import { songStars, starIndex, randomSky, skySeed } from "./starLake";

test("star timing accounts for shift, duplicate timestamps, blanks and bounds", () => {
  const lines = [0, 0.3, 2, 3, 4, 12].map((start, i) => ({
    start,
    text: i === 2 ? " " : "line" + i,
  }));
  const points = songStars(lines, 10, 500);
  assert.deepEqual(
    points.map((p) => p.time),
    [0, 2.5, 3.5],
  );
  assert.equal(starIndex(points, 2.49), 0);
  assert.equal(starIndex(points, 2.5), 1);
  assert.equal(starIndex(songStars(lines, 10, -500), 0), -1);
});
test("no duration, untimed audio and seek backwards", () => {
  assert.deepEqual(songStars([], 0, 0), []);
  const points = songStars([], 70, 0);
  assert.equal(starIndex(points, 65), 6);
  assert.equal(starIndex(points, 10), 1);
});
test("a song keeps its sky across reopens", () => {
  assert.equal(randomSky(skySeed("Moon"))(), randomSky(skySeed("Moon"))());
  assert.notEqual(skySeed("Moon"), skySeed("Night"));
});
