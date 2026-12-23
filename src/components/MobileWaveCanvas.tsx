import { useEffect, useRef } from "react";
import type { WaveStyleId } from "../utils/mobilePreview";
import { bloomResponse } from "../utils/mobileMotion";

interface MobileWaveCanvasProps {
  styleId: WaveStyleId;
  primary: string;
  secondary: string;
  playing: boolean;
  calm: boolean;
  bass: { current: number };
  getAnalyser: () => { context?: AudioContext; analyser?: AnalyserNode };
  height?: number;
  className?: string;
}

const SAMPLES = 48;

/**
 * Upgraded Wave 2D renderer ported from Android WaveMotion.java + Bloom.java:
 *  - Fast attack (61/s) / smooth release (19/s) display-rate envelope
 *  - Real trailing echo ribbon lagging smoothly behind the front wave
 *  - Quadratic Bezier smoothing (no jagged polyline segments)
 *  - Serene flat hairline when paused (zero artificial idle wobble)
 */
export function MobileWaveCanvas({
  styleId,
  primary,
  secondary,
  playing,
  calm,
  bass,
  getAnalyser,
  height = 38,
  className = "",
}: MobileWaveCanvasProps) {
  const ref = useRef<HTMLCanvasElement>(null);
  const propsRef = useRef({ styleId, primary, secondary, playing, calm });
  propsRef.current = { styleId, primary, secondary, playing, calm };

  useEffect(() => {
    const canvas = ref.current;
    if (!canvas) return;
    let rafId = 0;
    let stopped = false;
    let phase = 0;
    let level = 0;
    const front = new Float32Array(SAMPLES);
    const echo = new Float32Array(SAMPLES);
    const win = new Float32Array(SAMPLES);
    for (let i = 1; i < SAMPLES - 1; i++) {
      win[i] = Math.pow(Math.sin((Math.PI * i) / (SAMPLES - 1)), 0.64);
    }
    const bins = new Uint8Array(128);
    let lastTs = performance.now();

    const drawSmoothPath = (
      ctx: CanvasRenderingContext2D,
      arr: Float32Array,
      cssW: number,
      midY: number,
      maxH: number,
      sign = 1,
    ) => {
      ctx.beginPath();
      let prevX = 0;
      let prevY = midY;
      ctx.moveTo(0, midY);
      for (let i = 1; i < SAMPLES; i++) {
        const x = (i / (SAMPLES - 1)) * cssW;
        const y = midY + arr[i] * maxH * sign;
        ctx.quadraticCurveTo(prevX, prevY, (x + prevX) * 0.5, (y + prevY) * 0.5);
        prevX = x;
        prevY = y;
      }
      ctx.lineTo(cssW, midY);
    };

    const draw = (now: number) => {
      if (stopped) return;
      const dt = Math.min(0.05, Math.max(0.004, (now - lastTs) / 1000));
      lastTs = now;

      const {
        styleId: mode,
        primary: c1,
        secondary: c2,
        playing: isPlaying,
        calm: isCalm,
      } = propsRef.current;

      const cssW = canvas.clientWidth || 240;
      const cssH = canvas.clientHeight || height;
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

      let target = 0;
      const { analyser } = getAnalyser();
      const hasFft = isPlaying && !isCalm && !!analyser;
      if (hasFft && analyser) {
        analyser.getByteFrequencyData(bins);
        let low = 0;
        let mid = 0;
        let hi = 0;
        for (let i = 0; i < 8; i++) low += bins[i];
        for (let i = 8; i < 24; i++) mid += bins[i];
        for (let i = 24; i < 48; i++) hi += bins[i];
        const b = low / (8 * 255);
        const m = mid / (16 * 255);
        const h = hi / (24 * 255);
        target = Math.min(1, b + 0.8 * m + 0.52 * h);
      } else if (isPlaying && !isCalm) {
        target = Math.min(1, Math.max(0.18, bass.current || 0.34));
      }

      const attack = level === 0 ? 1 : 1 - Math.exp(-dt * 42);
      const release = 1 - Math.exp(-dt * 12);
      level += (target - level) * (target > level ? attack : release);
      if (level < 0.004 && target === 0) {
        front.fill(0);
        echo.fill(0);
        level = 0;
      } else {
        phase += dt * (2.6 + level * 4.2);
        for (let i = 1; i < SAMPLES - 1; i++) {
          const t = i / (SAMPLES - 1);
          let val = 0;
          if (hasFft) {
            const idx = Math.min(54, Math.floor(Math.abs(t - 0.5) * 2 * 48));
            const raw = bins[idx] / 255;
            const neighbor =
              (bins[Math.max(0, idx - 1)] + bins[Math.min(60, idx + 1)]) / (2 * 255);
            const signed = raw * 0.62 + neighbor * 0.38;
            val =
              Math.sin(t * Math.PI * 3.8 + phase) * (0.28 + signed * 0.92) +
              Math.sin(t * Math.PI * 6.4 - phase * 1.35) * signed * 0.36;
          } else if (target > 0) {
            val =
              (Math.sin(t * Math.PI * 3.2 + phase) * 0.68 +
                Math.sin(t * Math.PI * 5.8 - phase * 1.4) * 0.32) *
              target;
          }
          // Soft knee preserves quiet detail while bounding loud crests
          val = ((val * 1.72) / (1 + 0.78 * Math.abs(val))) * win[i];
          front[i] += (val - front[i]) * attack;
          echo[i] += (front[i] - echo[i]) * (1 - Math.exp(-dt * 9.5));
        }
      }

      const midY = cssH / 2;
      const maxH = cssH * 0.45;
      const grad = ctx.createLinearGradient(0, 0, cssW, 0);
      grad.addColorStop(0, c1 + "00");
      grad.addColorStop(0.2, c1);
      grad.addColorStop(0.5, "#f8fcff");
      grad.addColorStop(0.8, c2);
      grad.addColorStop(1, c2 + "00");

      if (level === 0) {
        // Serene flat hairline when silent/paused (anti-slop: zero fake wobble)
        ctx.strokeStyle = grad;
        ctx.globalAlpha = 0.34;
        ctx.lineWidth = 1;
        ctx.beginPath();
        ctx.moveTo(0, midY);
        ctx.lineTo(cssW, midY);
        ctx.stroke();
        ctx.globalAlpha = 1;
      } else if (mode === "silk") {
        // Echo tail behind main wave
        drawSmoothPath(ctx, echo, cssW, midY, maxH, 1);
        ctx.strokeStyle = c2;
        ctx.globalAlpha = 0.38;
        ctx.lineWidth = 1.25;
        ctx.lineCap = "round";
        ctx.stroke();

        // Inverted soft companion ribbon
        drawSmoothPath(ctx, echo, cssW, midY, maxH * 0.72, -1);
        ctx.strokeStyle = c1;
        ctx.globalAlpha = 0.28;
        ctx.lineWidth = 1.05;
        ctx.stroke();

        // Soft-knee bloom around main silk crest
        const power = bloomResponse(level, 0.72, 0.78);
        if (power > 0.02) {
          drawSmoothPath(ctx, front, cssW, midY, maxH, 1);
          ctx.strokeStyle = c1;
          ctx.globalAlpha = Math.min(0.28, 0.16 * power);
          ctx.lineWidth = 4.2 + power * 2.2;
          ctx.stroke();
        }

        // Sharp front silk wave
        drawSmoothPath(ctx, front, cssW, midY, maxH, 1);
        ctx.strokeStyle = grad;
        ctx.globalAlpha = 0.96;
        ctx.lineWidth = 1.8;
        ctx.stroke();

        // Specular white highlight along center energy
        ctx.strokeStyle = "#f8fcff";
        ctx.globalAlpha = Math.min(0.62, level * 0.65);
        ctx.lineWidth = 0.7;
        ctx.stroke();
        ctx.globalAlpha = 1;
      } else if (mode === "mirror") {
        // Filled symmetric mirror envelope driven by front wave
        ctx.beginPath();
        ctx.moveTo(0, midY);
        for (let i = 1; i < SAMPLES; i++) {
          const x = (i / (SAMPLES - 1)) * cssW;
          const mag = Math.abs(front[i]) * maxH + 0.6;
          ctx.lineTo(x, midY - mag);
        }
        for (let i = SAMPLES - 1; i >= 1; i--) {
          const x = (i / (SAMPLES - 1)) * cssW;
          const mag = Math.abs(front[i]) * maxH + 0.6;
          ctx.lineTo(x, midY + mag);
        }
        ctx.closePath();
        ctx.fillStyle = grad;
        ctx.globalAlpha = 0.24;
        ctx.fill();

        ctx.strokeStyle = grad;
        ctx.globalAlpha = 0.92;
        ctx.lineWidth = 1.3;
        ctx.stroke();
        ctx.globalAlpha = 1;
      } else {
        // Hairline precision trace (thin mode)
        drawSmoothPath(ctx, echo, cssW, midY, maxH * 0.85, 1);
        ctx.strokeStyle = c2;
        ctx.globalAlpha = 0.28;
        ctx.lineWidth = 0.9;
        ctx.stroke();

        drawSmoothPath(ctx, front, cssW, midY, maxH, 1);
        ctx.strokeStyle = grad;
        ctx.globalAlpha = 0.96;
        ctx.lineWidth = 1.45;
        ctx.lineCap = "round";
        ctx.stroke();
        ctx.globalAlpha = 1;
      }

      if ((isPlaying && !isCalm) || level > 0.004) {
        rafId = requestAnimationFrame(draw);
      }
    };

    rafId = requestAnimationFrame(draw);
    return () => {
      stopped = true;
      cancelAnimationFrame(rafId);
    };
  }, [bass, getAnalyser, height, playing, calm, styleId, primary, secondary]);

  return (
    <canvas
      ref={ref}
      className={"mob-wave-canvas " + className}
      style={{ height }}
      aria-hidden="true"
    />
  );
}
