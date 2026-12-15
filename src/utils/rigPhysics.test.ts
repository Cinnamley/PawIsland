import test from "node:test";
import assert from "node:assert/strict";
import {
  createPendulumChain,
  stepPendulumChain,
  sampleStripOffset,
  createSpectrumPhysics,
  stepSpectrumPhysics,
} from "./rigPhysics";

test("stepPendulumChain exhibits smooth secondary tip lag and settles near target", () => {
  const chain = createPendulumChain(52, 6.8, 34, 5.0);
  // Impulse shift
  let last = { root: 0, tip: 0 };
  for (let i = 0; i < 6; i++) {
    last = stepPendulumChain(chain, 12, 0.016);
  }
  assert.ok(last.root > 0);
  // Tip initially lags behind root during rapid onset
  assert.ok(last.tip < last.root);

  // After settling, both converge smoothly
  for (let i = 0; i < 240; i++) {
    last = stepPendulumChain(chain, 12, 0.016);
  }
  assert.ok(Math.abs(last.root - 12) < 0.3);
  assert.ok(Math.abs(last.tip - 12 * 1.18) < 0.6);
});

test("sampleStripOffset anchors root at t=0 and bends smoothly toward t=1", () => {
  assert.equal(sampleStripOffset(0, 10, 14, 3, 1.2), 0);
  const mid = sampleStripOffset(0.5, 10, 14, 0, 0);
  const tip = sampleStripOffset(1.0, 10, 14, 0, 0);
  assert.ok(mid > 0 && tip > mid);
  assert.ok(Math.abs(tip - 14) < 1e-9);
});

test("stepSpectrumPhysics tracks fast attack, peak-hold cap, and clean decay to zero", () => {
  const sp = createSpectrumPhysics(4);
  const active1 = stepSpectrumPhysics(sp, [0.9, 0.4, 0, 0.2], 0.032);
  assert.equal(active1, true);
  assert.ok(sp.levels[0] > 0.6);
  assert.ok(sp.peaks[0] >= sp.levels[0]);

  // Drop signal: peak stays above falling bar briefly
  stepSpectrumPhysics(sp, [0, 0, 0, 0], 0.032);
  assert.ok(sp.peaks[0] > sp.levels[0]);

  // Eventually settles cleanly to silence
  let stillActive = true;
  for (let i = 0; i < 120; i++) {
    stillActive = stepSpectrumPhysics(sp, null, 0.032);
  }
  assert.equal(stillActive, false);
  assert.deepEqual(sp.levels, [0, 0, 0, 0]);
  assert.deepEqual(sp.peaks, [0, 0, 0, 0]);
});
