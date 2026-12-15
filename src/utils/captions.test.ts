import test from "node:test";
import assert from "node:assert/strict";
import { currentCaption, timedLyrics, phrases, paperMoon } from "./captions";
test("Pill appears at the exact cue and clears on an explicit break, outro or backward seek", () => {
  const track = timedLyrics("[00:02.00]A\n[00:04.00]\n[00:09.00]B", 12);
  assert.equal(currentCaption(track, 1.99), null);
  assert.equal(currentCaption(track, 2)?.line.text, "A");
  assert.equal(currentCaption(track, 4), null);
  assert.equal(currentCaption(track, 10)?.line.text, "B");
  assert.equal(currentCaption(track, 12), null);
  assert.equal(currentCaption(track, 3)?.line.text, "A");
});
test("Enhanced LRC applies its offset, preserves prefix and ends on a terminal tag", () => {
  const track = timedLyrics(
    "[offset:+250]\n[00:02.00]Mây <00:03.00>trôi<00:04.00>\n[00:10.00]Lại về",
    14,
  );
  assert.equal(currentCaption(track, 1.75)?.line.text, "Mây trôi");
  assert.equal(currentCaption(track, 2.75)?.state.wordIndex, 1);
  assert.equal(currentCaption(track, 3.75), null);
});
test("Repeated timestamp tags shift the word clock for each repeat", () => {
  const track = timedLyrics(
    "[00:01.00][00:06.00]<00:01.00>one <00:02.00>two",
    10,
  );
  assert.equal(currentCaption(track, 6.2)?.state.wordIndex, 0);
  assert.equal(currentCaption(track, 7.2)?.state.wordIndex, 1);
});
test("Long cues retain their order across phrase breaks", () => {
  const track = timedLyrics(paperMoon, 42)!;
  const chunks = phrases(track.lines[0], (s) => s.length, 10);
  assert.equal(chunks.map((p) => p.label).join(" "), track.lines[0].text);
  assert.equal(chunks[1].first, chunks[0].last);
  assert.equal(currentCaption(track, 23), null);
});
test("No floating text for unsynced tracks or empty cues", () => {
  assert.equal(timedLyrics("plain"), null);
  assert.equal(timedLyrics("[00:01.00]"), null);
  assert.equal(currentCaption(null, 0), null);
});
