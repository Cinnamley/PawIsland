import { useEffect, useRef } from "react";
import {
  bloomResponse,
  chargeSweepState,
  clearBeatHistory,
  createBeatHistory,
  createGlitchMotion,
  glitchLane,
  glitchOffsetPx,
  pulseTrailAlpha,
  pulseTrailTravel,
  resetGlitchMotion,
  sampleBeatHistory,
  updateGlitchMotion,
} from "../utils/mobileMotion";

interface MobileEdgeLightCanvasProps {
  enabled: boolean;
  edgeGlitch: boolean;
  edgeBands: boolean;
  glitchThreshold: number;
  chargeTick: number;
  playing: boolean;
  calm: boolean;
  primary: string;
  secondary: string;
  strength: number;
  bass: { current: number };
  getAnalyser: () => { context?: AudioContext; analyser?: AnalyserNode };
}

/**
 * Port of Android EdgeRenderer.java + PulseTrail.java + Bloom.java + GlitchMotion.java
 * + Vfx.BANDS + Charging Flow (EdgeLights.java:39).
 * Razor-thin, anti-slop bezel filaments, gated shatter slices, and rising charge sweep.
 * Strictly zero opacity when silent or paused (except explicit 960ms charging test).
 */
export function MobileEdgeLightCanvas({
  enabled,
  edgeGlitch,
  edgeBands,
  glitchThreshold,
  chargeTick,
  playing,
  calm,
  primary,
  secondary,
  strength,
  bass,
  getAnalyser,
}: MobileEdgeLightCanvasProps) {
  const ref = useRef<HTMLCanvasElement>(null);
  const chargeStartRef = useRef<number>(-2000);
  const chargePendingRef = useRef(false);
  const propsRef = useRef({
    enabled,
    edgeGlitch,
    edgeBands,
    glitchThreshold,
    playing,
    calm,
    primary,
    secondary,
    strength,
  });
  propsRef.current = {
    enabled,
    edgeGlitch,
    edgeBands,
    glitchThreshold,
    playing,
    calm,
    primary,
    secondary,
    strength,
  };

  useEffect(() => {
    if (chargeTick > 0) {
      chargePendingRef.current = true;
    }
  }, [chargeTick]);

  useEffect(() => {
    const canvas = ref.current;
    if (!canvas) return;
    const hits = createBeatHistory();
    const glitch = createGlitchMotion();
    const bins = new Uint8Array(128);
    let smoothL = 0;
    let smoothR = 0;
    let lastTs = performance.now();
    let rafId = 0;
    let stopped = false;

    const draw = (now: number) => {
      if (stopped) return;
      const dt = Math.min(0.05, Math.max(0.004, (now - lastTs) / 1000));
      lastTs = now;

      const {
        enabled: isOn,
        edgeGlitch: useGlitch,
        edgeBands: useBands,
        glitchThreshold: gateThreshold,
        playing: isPlaying,
        calm: isCalm,
        primary: c1,
        secondary: c2,
        strength: gainPct,
      } = propsRef.current;

      const cssW = canvas.clientWidth || 314;
      const cssH = canvas.clientHeight || 678;
      const dpr = Math.min(2, window.devicePixelRatio || 1);
      const tw = Math.round(cssW * dpr);
      const th = Math.round(cssH * dpr);
      if (canvas.width !== tw || canvas.height !== th) {
        canvas.width = tw;
        canvas.height = th;
      }
      const ctx = canvas.getContext("2d");
      if (!ctx) return;
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
      ctx.clearRect(0, 0, cssW, cssH);

      const gain = gainPct / 100;
      let targetL = 0;
      let targetR = 0;
      if (isOn && isPlaying && !isCalm) {
        const { analyser } = getAnalyser();
        if (analyser) {
          analyser.getByteFrequencyData(bins);
          let low = 0;
          let mid = 0;
          for (let i = 0; i < 12; i++) low += bins[i];
          for (let i = 12; i < 36; i++) mid += bins[i];
          targetL = Math.min(1, (low / (12 * 195)) * gain);
          targetR = Math.min(1, (mid / (24 * 175)) * gain);
        } else {
          const b = Math.min(1, Math.max(0, bass.current || 0) * gain);
          targetL = b;
          targetR = b * 0.92;
        }
        sampleBeatHistory(hits, now, Math.max(targetL, targetR), 1.55, 175);
        if (useGlitch) {
          updateGlitchMotion(glitch, now, targetL, targetR, Math.max(1, gain), gateThreshold);
        } else {
          resetGlitchMotion(glitch);
        }
      } else {
        clearBeatHistory(hits);
        resetGlitchMotion(glitch);
      }

      const kL = 1 - Math.exp(-dt * (targetL > smoothL ? 32 : 9));
      const kR = 1 - Math.exp(-dt * (targetR > smoothR ? 32 : 9));
      smoothL += (targetL - smoothL) * kL;
      smoothR += (targetR - smoothR) * kR;
      if (smoothL < 0.004) smoothL = 0;
      if (smoothR < 0.004) smoothR = 0;

      if (chargePendingRef.current) {
        chargeStartRef.current = now;
        chargePendingRef.current = false;
      }
      const charge = chargeSweepState(now - chargeStartRef.current, 1100);

      if (isOn && (smoothL > 0 || smoothR > 0 || hits.count > 0 || glitch.power[0] > 0 || glitch.power[1] > 0)) {
        const drawSide = (side: 0 | 1, level: number, tintA: string, tintB: string) => {
          const bloom = bloomResponse(level, 0.72, 0.95);
          if (bloom > 0.01) {
            const x = side === 0 ? 0 : cssW;
            const span = Math.min(cssH * 0.34, 80 + level * 190);
            const y0 = cssH * 0.5 - span;
            const y1 = cssH * 0.5 + span;

            // Subtle inward wash (max 15px wide — restrained, never rainbow fog)
            const edgeW = 6 + bloom * 9;
            const wash = ctx.createLinearGradient(
              x,
              0,
              side === 0 ? edgeW : cssW - edgeW,
              0,
            );
            wash.addColorStop(0, tintA);
            wash.addColorStop(1, tintA + "00");
            ctx.globalAlpha = Math.min(0.32, bloom * 0.22);
            ctx.fillStyle = wash;
            ctx.fillRect(side === 0 ? 0 : cssW - edgeW, y0, edgeW, y1 - y0);

            // Razor-thin vertical core filament
            const lineGrad = ctx.createLinearGradient(0, y0, 0, y1);
            lineGrad.addColorStop(0, tintA + "00");
            lineGrad.addColorStop(0.28, tintA);
            lineGrad.addColorStop(0.5, "#f5fbff");
            lineGrad.addColorStop(0.72, tintB);
            lineGrad.addColorStop(1, tintB + "00");
            ctx.globalAlpha = Math.min(0.95, 0.36 + bloom * 0.58);
            ctx.strokeStyle = lineGrad;
            ctx.lineWidth = 1.6 + bloom * 0.8;
            ctx.beginPath();
            ctx.moveTo(side === 0 ? 1.2 : cssW - 1.2, y0);
            ctx.lineTo(side === 0 ? 1.2 : cssW - 1.2, y1);
            ctx.stroke();
          }

          // Reflected PulseTrail streaks launching symmetrically from midpoint
          for (let i = 0; i < hits.count; i++) {
            const t = (now - hits.times[i]) / 480;
            if (t >= 1) continue;
            const alpha = pulseTrailAlpha(t, hits.levels[i]);
            if (alpha < 0.01) continue;
            const travel = pulseTrailTravel(t, cssH * 0.48);
            const tail = Math.min(travel, cssH * 0.095);
            const bulge = (4 + 8 * alpha) * (side === 0 ? 1 : -1);
            const edgeX = side === 0 ? 0 : cssW;

            ctx.fillStyle = tintB;
            ctx.globalAlpha = Math.min(0.78, alpha * 0.72);
            for (const sign of [-1, 1] as const) {
              const y = cssH * 0.5 + sign * travel;
              const back = y - sign * tail;
              ctx.beginPath();
              ctx.moveTo(edgeX, back);
              ctx.quadraticCurveTo(edgeX + bulge, y - sign * tail * 0.24, edgeX, y);
              ctx.closePath();
              ctx.fill();
            }

            // Vfx.BANDS: razor-thin horizontal bass shock bars drifting inward
            if (useBands && t < 0.65) {
              const bt = t / 0.65;
              const bandLen = 8 + bt * 18 * Math.min(1, hits.levels[i]);
              const bandY = cssH * 0.5 + (i % 2 === 0 ? -1 : 1) * (16 + travel * 0.55);
              ctx.globalAlpha = Math.min(0.72, (1 - bt) * 0.65 * hits.levels[i]);
              ctx.fillStyle = bt < 0.28 ? "#f5fbff" : tintA;
              ctx.fillRect(
                side === 0 ? 1 : cssW - 1 - bandLen,
                Math.round(bandY),
                bandLen,
                1.5,
              );
            }
          }

          // GlitchMotion.java: gated pixel-aligned micro-shatter slices on heavy kicks
          if (useGlitch && glitch.power[side] > 0.04) {
            const rows = 5;
            const p = glitch.power[side];
            for (let row = 0; row < rows; row++) {
              const lane = glitchLane(glitch, side, row);
              const sliceY = Math.round(cssH * (0.16 + 0.68 * lane));
              const sliceH = Math.max(2, Math.round(2 + 4 * glitchLane(glitch, side, 20 + row)));
              const len = Math.max(5, Math.abs(glitchOffsetPx(glitch, side, row, 28)));
              const xStart = side === 0 ? 0 : cssW - len;
              ctx.globalAlpha = Math.min(0.88, p * 0.85);
              ctx.fillStyle = row % 2 === 0 ? tintA : tintB;
              ctx.fillRect(xStart, sliceY, len, sliceH);
              // Crisp white displaced edge highlight
              ctx.globalAlpha = Math.min(0.9, p * 0.72);
              ctx.fillStyle = "#f7fbff";
              const tickX = side === 0 ? len - 1.5 : cssW - len;
              ctx.fillRect(tickX, sliceY, 1.5, sliceH);
            }
          }
          ctx.globalAlpha = 1;
        };

        drawSide(0, smoothL, c1, c2);
        drawSide(1, smoothR, c2, c1);
      }

      // EdgeLights.java Charging Flow: 960ms mint-to-white sweep rising up both bezels
      if (charge.active && !isCalm) {
        const frontY = cssH * (1 - charge.progress);
        const tailLen = cssH * 0.28;
        for (const side of [0, 1] as const) {
          const x = side === 0 ? 1.5 : cssW - 1.5;
          const grad = ctx.createLinearGradient(0, frontY + tailLen, 0, Math.max(0, frontY - 12));
          grad.addColorStop(0, "rgba(118, 247, 190, 0)");
          grad.addColorStop(0.62, "rgba(118, 247, 190, 0.85)");
          grad.addColorStop(0.9, "#ffffff");
          grad.addColorStop(1, "rgba(118, 247, 190, 0)");
          ctx.globalAlpha = charge.alpha;
          ctx.strokeStyle = grad;
          ctx.lineWidth = 2.6;
          ctx.beginPath();
          ctx.moveTo(x, Math.min(cssH, frontY + tailLen));
          ctx.lineTo(x, Math.max(0, frontY - 12));
          ctx.stroke();

          // Soft inner wash right beside the charging front
          const washW = 14;
          const wg = ctx.createLinearGradient(
            side === 0 ? 0 : cssW,
            0,
            side === 0 ? washW : cssW - washW,
            0,
          );
          wg.addColorStop(0, "rgba(118, 247, 190, 0.42)");
          wg.addColorStop(1, "rgba(118, 247, 190, 0)");
          ctx.globalAlpha = charge.alpha * 0.65;
          ctx.fillStyle = wg;
          ctx.fillRect(
            side === 0 ? 0 : cssW - washW,
            Math.max(0, frontY - 8),
            washW,
            Math.min(cssH, tailLen * 0.8),
          );
        }
        ctx.globalAlpha = 1;
      }

      const activeCharge = chargePendingRef.current || chargeSweepState(now - chargeStartRef.current, 1100).active;
      if (
        activeCharge ||
        (isOn && ((isPlaying && !isCalm) || smoothL > 0 || smoothR > 0 || hits.count > 0 || glitch.power[0] > 0 || glitch.power[1] > 0))
      ) {
        rafId = requestAnimationFrame(draw);
      }
    };

    rafId = requestAnimationFrame(draw);
    return () => {
      stopped = true;
      cancelAnimationFrame(rafId);
    };
  }, [
    enabled,
    edgeGlitch,
    edgeBands,
    glitchThreshold,
    chargeTick,
    playing,
    calm,
    primary,
    secondary,
    strength,
    bass,
    getAnalyser,
  ]);

  return (
    <canvas
      ref={ref}
      className="mob-edge-canvas"
      aria-hidden="true"
    />
  );
}
