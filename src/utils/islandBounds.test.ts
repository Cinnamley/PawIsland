import { test } from "node:test";
import assert from "node:assert/strict";
import { envelope, sameBounds } from "./islandBounds";

const mini = { width: 294, height: 46, radius: 16, pillWidth: 320, docked: true };
const lyrics = { width: 484, height: 332, radius: 26, pillWidth: 0, docked: true };
test("rapid fold reversal retains room for both the island and caption", () => {
  const both = envelope(lyrics, mini);
  assert.deepEqual(both, { ...mini, width: 484, height: 332 });
  assert.ok(sameBounds(envelope(both, lyrics), both));
  assert.ok(sameBounds(envelope(both, mini), both));
});
test("unchanged sizes deduplicate, caption and docking changes are significant", () => {
  assert.ok(sameBounds(mini, {...mini}));
  assert.ok(!sameBounds(mini, {...mini, pillWidth: 0}));
  assert.ok(!sameBounds(mini, {...mini, docked: false}));
});
