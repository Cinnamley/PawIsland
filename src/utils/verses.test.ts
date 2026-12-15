import test from "node:test";
import assert from "node:assert/strict";
import { simplify, loopRange, timing, marksFor } from "./verses";
const line = {
  start: 5,
  end: 7,
  text: "Nghe đèn vàng",
  words: [],
  hasNativeWordTiming: false,
};

test("Search handles Vietnamese accents and crossed d", () => {
  assert.equal(simplify("  ĐÈN vàng  "), "den vang");
  assert.equal(simplify("Tôi ở Huế".normalize("NFD")), "toi o hue");
});
test("Verse repeat honors shift, duration and silent sections", () => {
  assert.deepEqual(loopRange(line, 100, 20), { start: 4.9, end: 6.9 });
  assert.deepEqual(loopRange(line, -500, 7), { start: 5.5, end: 7 });
  assert.equal(loopRange({ ...line, text: " " }, 0, 20), null);
  assert.equal(loopRange({ ...line, end: 5.4 }, 0, 20), null);
  assert.equal(loopRange(line, 0, 3), null);
});
test("Marks and offsets are scoped per track and reset independently", () => {
  const db = new Map<string, string>();
  const store = {
    getItem: (k: string) => db.get(k) ?? null,
    setItem: (k: string, v: string) => {
      db.set(k, v);
    },
  };
  marksFor("a", [1.25, 9], store);
  timing("a", 400, store);
  assert.equal(timing("a", undefined, store), 400);
  assert.equal(timing("b", undefined, store), 0);
  assert.deepEqual(marksFor("b", undefined, store), []);
  timing("a", 0, store);
  assert.deepEqual(marksFor("a", undefined, store), [1.25, 9]);
  marksFor("a", [], store);
  assert.deepEqual(marksFor("a", undefined, store), []);
  for (let i = 0; i < 65; i++) timing(String(i), 100, store);
  assert.equal(timing("0", undefined, store), 0);
  db.set("paw.marks", "oops");
  assert.deepEqual(marksFor("a", undefined, store), []);
});
