export interface SpringState {
  x: number;
  v: number;
  k: number;
  d: number;
}

export interface PendulumChain {
  root: SpringState;
  tip: SpringState;
}

export interface SpectrumPhysicsState {
  levels: number[];
  peaks: number[];
  peakVel: number[];
}

export function clamp(v: number, min: number, max: number): number {
  return Math.max(min, Math.min(max, v));
}

export function smoothstep(edge0: number, edge1: number, x: number): number {
  const t = clamp((x - edge0) / (edge1 - edge0), 0, 1);
  return t * t * (3 - 2 * t);
}

export function createSpring(k: number, d: number, initial = 0): SpringState {
  return { x: initial, v: 0, k, d };
}

export function stepSpring(s: SpringState, target: number, dt: number): number {
  const clampedDt = clamp(dt, 0, 0.065);
  const sub = 4;
  const h = clampedDt / sub;
  for (let i = 0; i < sub; i++) {
    const a = s.k * (target - s.x) - s.d * s.v;
    s.v += a * h;
    s.x += s.v * h;
  }
  return s.x;
}

/**
 * 2-segment damped pendulum for organic S-curve hair / hat-strap follow-through.
 * Root follows external impulse; tip lags behind root velocity for soft kemono fluff motion.
 */
export function createPendulumChain(
  rootK: number,
  rootD: number,
  tipK: number,
  tipD: number,
): PendulumChain {
  return {
    root: createSpring(rootK, rootD),
    tip: createSpring(tipK, tipD),
  };
}

export function stepPendulumChain(
  chain: PendulumChain,
  target: number,
  dt: number,
): { root: number; tip: number } {
  const root = stepSpring(chain.root, target, dt);
  const tipTarget = root * 1.18 - chain.root.v * 0.045;
  const tip = stepSpring(chain.tip, tipTarget, dt);
  return { root, tip };
}

/**
 * Compute horizontal displacement along a hair/strap strip index `t` in [0, 1]
 * combining root bend, tip S-curve lag, and gentle ambient breeze wave.
 */
export function sampleStripOffset(
  t: number,
  rootSway: number,
  tipSway: number,
  waveAmp: number,
  wavePhase: number,
): number {
  const rootCurve = rootSway * (t * t);
  const tipLag = (tipSway - rootSway) * (t * t * t);
  const breeze = Math.sin(t * 3.6 + wavePhase) * waveAmp * Math.pow(t, 1.25);
  return rootCurve + tipLag + breeze;
}

/**
 * Create & step smooth peak-hold spectrum physics for the 24-band canvas visualizer.
 */
export function createSpectrumPhysics(bands = 24): SpectrumPhysicsState {
  return {
    levels: Array(bands).fill(0),
    peaks: Array(bands).fill(0),
    peakVel: Array(bands).fill(0),
  };
}

export function stepSpectrumPhysics(
  state: SpectrumPhysicsState,
  targets: number[] | null,
  dt: number,
): boolean {
  const safeDt = clamp(dt, 0.004, 0.08);
  let active = false;

  for (let i = 0; i < state.levels.length; i++) {
    const rawTarget = targets ? clamp(targets[i] || 0, 0, 1) : 0;
    const prev = state.levels[i];

    // Fast attack, silky exponential release
    const next =
      rawTarget > prev
        ? prev + (rawTarget - prev) * Math.min(1, safeDt * 28)
        : Math.max(0, prev - safeDt * 2.75);

    state.levels[i] = next < 0.004 ? 0 : next;

    // Peak-hold cap with gentle gravity drop
    if (state.levels[i] >= state.peaks[i]) {
      state.peaks[i] = state.levels[i];
      state.peakVel[i] = 0;
    } else {
      state.peakVel[i] += safeDt * 2.2;
      state.peaks[i] = Math.max(
        state.levels[i],
        state.peaks[i] - state.peakVel[i] * safeDt,
      );
      if (state.peaks[i] < 0.004) state.peaks[i] = 0;
    }

    if (state.levels[i] > 0 || state.peaks[i] > 0) active = true;
  }

  return active;
}
