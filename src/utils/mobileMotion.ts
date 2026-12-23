/**
 * Pure, framework-free music-reactive motion engine ported faithfully from the
 * Android PawIsland motion stack:
 *  - WaterField.java (outgoing dual wave packets + parabolic kick droplets)
 *  - BeatHistory onset detector (gated so silence never generates fake motion)
 *  - Bloom.java (soft-knee emitter response)
 *  - ChevronRun.java (triple-chevron sweep easing; used vertically pointing UP)
 *  - PulseTrail.java (reflected vertical streak behind advancing front)
 *  - Critically damped spring stepper (tactile, zero bouncy AI-slop wobble)
 */

export const WATER_END = 80;
export const MAX_BEATS = 16;
export const MAX_DROPS = 16;

export interface BeatHistoryState {
  times: number[];
  levels: number[];
  count: number;
  floor: number;
  lastSampleMs: number;
  lastHitMs: number;
}

export interface WaterFieldState {
  height: Float32Array;
  origin: Float32Array;
  rates: Float32Array;
  beats: BeatHistoryState;
  dropX: Float32Array;
  dropY: Float32Array;
  dropStartX: Float32Array;
  dropVx: Float32Array;
  dropVy: Float32Array;
  dropLaunchMs: Float64Array;
  dropAlive: Uint8Array;
  nextDrop: number;
  lastMs: number;
  energy: number;
  sensitivity: number;
}

export interface SpringState {
  value: number;
  velocity: number;
}

export function createBeatHistory(): BeatHistoryState {
  return {
    times: [],
    levels: [],
    count: 0,
    floor: 0.06,
    lastSampleMs: -1,
    lastHitMs: -1000,
  };
}

export function clearBeatHistory(state: BeatHistoryState): void {
  state.times.length = 0;
  state.levels.length = 0;
  state.count = 0;
  state.floor = 0.06;
  state.lastSampleMs = -1;
  state.lastHitMs = -1000;
}

/**
 * Detects real audio onset attacks without generating artificial idle pulses.
 * Returns true if a new beat packet was pushed to index 0.
 */
export function sampleBeatHistory(
  state: BeatHistoryState,
  nowMs: number,
  rawLevel: number,
  sensitivity = 1.6,
  cooldownMs = 155,
): boolean {
  const input = Math.max(0, Math.min(1.5, rawLevel));
  if (state.lastSampleMs < 0 || nowMs < state.lastSampleMs) {
    state.lastSampleMs = nowMs;
  }
  const dt = Math.min(120, Math.max(0, nowMs - state.lastSampleMs));
  state.lastSampleMs = nowMs;

  // Dynamic noise floor drifts slowly upward on sustained loudness and decays cleanly
  const alpha = input > state.floor ? Math.min(1, dt / 260) : Math.min(1, dt / 520);
  state.floor += (input - state.floor) * alpha;
  const threshold = Math.max(0.08, state.floor + 0.12 / Math.max(0.5, sensitivity));
  const scaled = Math.min(1, input * Math.max(0.5, sensitivity) * 0.68);

  const age = nowMs - state.lastHitMs;
  if (scaled >= 0.16 && input >= threshold && age >= cooldownMs) {
    state.times.unshift(nowMs);
    state.levels.unshift(scaled);
    if (state.times.length > MAX_BEATS) {
      state.times.length = MAX_BEATS;
      state.levels.length = MAX_BEATS;
    }
    state.count = state.times.length;
    state.lastHitMs = nowMs;
    return true;
  }

  // Prune expired events (> 1100ms)
  while (state.count > 0 && nowMs - state.times[state.count - 1] > 1100) {
    state.times.pop();
    state.levels.pop();
    state.count = state.times.length;
  }
  return false;
}

export function createWaterField(sensitivity = 1.55): WaterFieldState {
  return {
    height: new Float32Array(WATER_END + 1),
    origin: new Float32Array(MAX_BEATS),
    rates: new Float32Array(MAX_BEATS),
    beats: createBeatHistory(),
    dropX: new Float32Array(MAX_DROPS),
    dropY: new Float32Array(MAX_DROPS),
    dropStartX: new Float32Array(MAX_DROPS),
    dropVx: new Float32Array(MAX_DROPS),
    dropVy: new Float32Array(MAX_DROPS),
    dropLaunchMs: new Float64Array(MAX_DROPS),
    dropAlive: new Uint8Array(MAX_DROPS),
    nextDrop: 0,
    lastMs: -1,
    energy: 0,
    sensitivity,
  };
}

export function clearWaterField(field: WaterFieldState): void {
  clearBeatHistory(field.beats);
  field.height.fill(0);
  field.origin.fill(0);
  field.rates.fill(0);
  field.dropAlive.fill(0);
  field.lastMs = -1;
  field.energy = 0;
}

/** Exact WaterField.profile(z) quartic packet shape */
export function waterProfile(z: number): number {
  if (z <= -1 || z >= 1) return 0;
  const a = 1 - z * z;
  return a * a * (1 - 0.28 * z * z);
}

/** Exact WaterSurface.heightAt(v) crest compression */
export function waterHeightAt(v: number): number {
  const c = Math.max(0, Math.min(1, v));
  return c * (1.32 - 0.32 * c);
}

/** Normalized packet age [0..1+] */
export function waterTravel(field: WaterFieldState, index: number): number {
  if (index < 0 || index >= field.beats.count) return 1;
  return ((field.lastMs - field.beats.times[index]) * field.rates[index]) / 560;
}

export function advanceWaterField(
  field: WaterFieldState,
  nowMs: number,
  bass: number,
  pan = 0,
  speed = 1,
  spray = 0.85,
  spread = 1,
): void {
  if (nowMs === field.lastMs) return;
  if (field.lastMs < 0 || nowMs < field.lastMs || nowMs - field.lastMs > 550) {
    clearWaterField(field);
  }
  field.lastMs = nowMs;

  if (sampleBeatHistory(field.beats, nowMs, bass, field.sensitivity)) {
    const n = Math.min(MAX_BEATS - 1, field.beats.count - 1);
    for (let i = n; i >= 1; i--) {
      field.origin[i] = field.origin[i - 1];
      field.rates[i] = field.rates[i - 1];
    }
    const clampedPan = Math.max(-1, Math.min(1, pan));
    const center = 40 + 18 * clampedPan;
    field.origin[0] = center;
    field.rates[0] = Math.max(0.25, Math.min(1.75, speed));

    const kick = field.beats.levels[0];
    if (spray > 0 && kick > 0.62) {
      const drops = Math.min(4, 1 + Math.floor(3 * spray * kick));
      for (let i = 0; i < drops; i++) {
        const j = field.nextDrop;
        field.nextDrop = (field.nextDrop + 1) % MAX_DROPS;
        field.dropAlive[j] = 1;
        field.dropLaunchMs[j] = nowMs;
        field.dropStartX[j] = center;
        field.dropVx[j] = (i % 2 === 0 ? -1 : 1) * (0.052 + 0.009 * i) * spread;
        field.dropVy[j] = (0.003 + 0.00036 * i) * kick;
      }
    }
  }

  field.energy = 0;
  field.height.fill(0);

  for (let j = 0; j < field.beats.count; j++) {
    const t = waterTravel(field, j);
    if (t < 0 || t >= 1) continue;
    const level = field.beats.levels[j] * (1 - t * t) * (1 - 0.28 * t);
    const distance = 49 * t * (1.1 - 0.1 * t);
    const radius = 10 + 5 * t + 2 * level;
    if (level > field.energy) field.energy = level;
    for (let i = 1; i < WATER_END; i++) {
      const z = (Math.abs(i - field.origin[j]) - distance) / radius;
      const edgeFade = Math.min(1, Math.min(i, WATER_END - i) / 6);
      const contribution = waterProfile(z) * level * edgeFade;
      field.height[i] += (1 - field.height[i]) * contribution;
    }
  }

  for (let j = 0; j < MAX_DROPS; j++) {
    if (!field.dropAlive[j]) continue;
    const age = nowMs - field.dropLaunchMs[j];
    const x = field.dropStartX[j] + age * field.dropVx[j];
    const y = 0.58 + age * (field.dropVy[j] - 0.000017 * age);
    field.dropX[j] = x;
    field.dropY[j] = y;
    if (y <= 0 || x <= 0 || x >= WATER_END) field.dropAlive[j] = 0;
  }
}

/** Exact soft-knee Bloom.response(fx, light) from Bloom.java */
export function bloomResponse(light: number, sense = 0.72, gain = 1): number {
  if (light <= 0 || gain <= 0) return 0;
  const gate = Math.max(0.04, 0.46 - 0.28 * sense);
  const x = (Math.min(1, light) - gate) / (1 - gate);
  if (x <= 0) return 0;
  return Math.min(1.75, gain * x * x * (2 - x));
}

/** Exact ChevronRun.tip(t, span, unit) easing curve */
export function chevronTip(t: number, span: number, unit: number): number {
  const u = Math.max(0, Math.min(1, t));
  return -unit + (span + 4.5 * unit) * u * (1.14 - 0.14 * u);
}

/** Exact PulseTrail travel distance & alpha curve */
export function pulseTrailTravel(t: number, halfSpan: number): number {
  const u = Math.max(0, Math.min(1, t));
  return halfSpan * 0.96 * u * (1.35 - 0.35 * u);
}

export function pulseTrailAlpha(t: number, level: number): number {
  if (t <= 0 || t >= 1 || level <= 0) return 0;
  return (1 - t) * Math.min(1, level);
}

/**
 * Critically damped spring step for crisp physical motion without rubbery overshoot.
 * Default omega=180, damping=24 gives snappy settling within ~180ms.
 */
export function springStep(
  state: SpringState,
  target: number,
  dt: number,
  stiffness = 220,
  damping = 26,
): SpringState {
  const safeDt = Math.min(0.05, Math.max(0.001, dt));
  const force = (target - state.value) * stiffness;
  const accel = force - state.velocity * damping;
  const velocity = state.velocity + accel * safeDt;
  const value = state.value + velocity * safeDt;
  if (Math.abs(target - value) < 0.0005 && Math.abs(velocity) < 0.0005) {
    return { value: target, velocity: 0 };
  }
  return { value, velocity };
}

/** Angular velocity (deg/s) for Halo sweep rim — smoothly rests when paused */
export function computeHaloSpeedDeg(energy: number, playing: boolean, reduced: boolean): number {
  if (!playing || reduced) return 0;
  return 28 + Math.max(0, Math.min(1, energy)) * 74;
}

/**
 * Port of Android WaterOptics.java — Snell refraction (air 1.0 -> water 1.333)
 * returning horizontal displacement in screen pixels for subtle caustic ticks.
 */
export function waterOpticsOffset(slope: number, depth: number): number {
  if (depth <= 0 || slope === 0) return 0;
  const normal = Math.atan(slope);
  const ray = normal - Math.asin(Math.sin(normal) / 1.333);
  return depth * Math.tan(ray);
}

/**
 * Port of Android EdgeLights.java charging flow sweep (960ms bottom-to-top rise).
 * Returns normalized front progress [0..1] and envelope alpha (0 outside active window).
 */
export function chargeSweepState(elapsedMs: number, durationMs = 960): {
  active: boolean;
  progress: number;
  alpha: number;
} {
  if (elapsedMs < 0 || elapsedMs >= durationMs) {
    return { active: false, progress: 1, alpha: 0 };
  }
  const p = elapsedMs / durationMs;
  const eased = 1 - Math.pow(1 - p, 2.4);
  const alpha = Math.sin(Math.min(1, p) * Math.PI);
  return { active: true, progress: eased, alpha };
}

/**
 * Port of Android GlitchMotion.java — gated chromatic micro-tear / shatter slices
 * triggered strictly above threshold. Zero idle noise in quiet passages.
 */
export interface GlitchMotionState {
  onset: [number, number];
  initial: [number, number];
  light: [number, number];
  power: [number, number];
  lastMs: number;
}

export function createGlitchMotion(): GlitchMotionState {
  return {
    onset: [-1000, -1000],
    initial: [0, 0],
    light: [0, 0],
    power: [0, 0],
    lastMs: -1,
  };
}

export function resetGlitchMotion(state: GlitchMotionState): void {
  state.onset[0] = -1000;
  state.onset[1] = -1000;
  state.initial[0] = 0;
  state.initial[1] = 0;
  state.light[0] = 0;
  state.light[1] = 0;
  state.power[0] = 0;
  state.power[1] = 0;
  state.lastMs = -1;
}

export function glitchLane(state: GlitchMotionState, side: 0 | 1, row: number): number {
  let bits = Math.imul(Math.trunc(state.onset[side]), 173) + Math.imul(row, 593) + side * 4517;
  bits = Math.imul(bits ^ (bits >>> 16), 0x45d9f3b);
  return ((bits ^ (bits >>> 16)) & 0xffff) / 65536;
}

export function updateGlitchMotion(
  state: GlitchMotionState,
  nowMs: number,
  left: number,
  right: number,
  gain = 1,
  threshold = 65,
): void {
  const gate = Math.max(0, Math.min(95, threshold)) / 100;
  const period = 160;
  for (const side of [0, 1] as const) {
    const sample = side === 0 ? left : right;
    const v = Math.max(0, Math.min(1, sample * gain));
    if (v <= gate) {
      state.power[side] = 0;
    } else {
      if (
        state.lastMs < 0 ||
        nowMs < state.lastMs ||
        (state.light[side] <= gate && nowMs - state.onset[side] >= period)
      ) {
        state.onset[side] = nowMs;
        state.initial[side] = 0.25 + 0.75 * Math.sqrt((v - gate) / (1 - gate));
      }
      const hit = 1 - Math.min(1, (nowMs - state.onset[side]) / period);
      state.power[side] = state.initial[side] * hit * hit;
    }
    state.light[side] = v;
  }
  state.lastMs = nowMs;
}

export function glitchOffsetPx(
  state: GlitchMotionState,
  side: 0 | 1,
  row: number,
  width: number,
): number {
  if (state.power[side] <= 0 || width <= 0) return 0;
  const dist = Math.max(1, Math.round(width * (0.12 + 0.42 * glitchLane(state, side, 40 + row)) * state.power[side]));
  return side === 0 ? dist : -dist;
}
