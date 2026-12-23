import { useEffect, useRef } from "react";
import {
  WATER_END,
  advanceWaterField,
  bloomResponse,
  chevronTip,
  clearWaterField,
  createWaterField,
  waterHeightAt,
  waterOpticsOffset,
  waterTravel,
} from "../utils/mobileMotion";

interface MobileBottomDockCanvasProps {
  primary: string;
  secondary: string;
  playing: boolean;
  calm: boolean;
  showWater: boolean;
  showDroplets: boolean;
  showRefraction: boolean;
  showChevrons: boolean;
  waterGain: number;
  strength: number;
  bass: { current: number };
  getAnalyser: () => { context?: AudioContext; analyser?: AnalyserNode };
  /** Optional ref to mirror live beat peak energy for the upward handle chevron */
  onEnergy?: (energy: number) => void;
}

/**
 * Port of Android BottomDock.java + WaterSurface.java + WaterOptics.java + UPWARD ChevronRun.java.
 * Unlike the horizontal right-sweeping chevron, this dock strictly points UP (^)
 * and launches crisp triple chevrons vertically from the bottom edge on beat kicks.
 * Renders cleanly calm/empty when paused — zero artificial idle pulsing.
 */
export function MobileBottomDockCanvas({
  primary,
  secondary,
  playing,
  calm,
  showWater,
  showDroplets,
  showRefraction,
  showChevrons,
  waterGain,
  strength,
  bass,
  getAnalyser,
  onEnergy,
}: MobileBottomDockCanvasProps) {
  const ref = useRef<HTMLCanvasElement>(null);
  const propsRef = useRef({
    primary,
    secondary,
    playing,
    calm,
    showWater,
    showDroplets,
    showRefraction,
    showChevrons,
    waterGain,
    strength,
    onEnergy,
  });
  propsRef.current = {
    primary,
    secondary,
    playing,
    calm,
    showWater,
    showDroplets,
    showRefraction,
    showChevrons,
    waterGain,
    strength,
    onEnergy,
  };

  useEffect(() => {
    const canvas = ref.current;
    if (!canvas) return;
    const field = createWaterField(1.6);
    const bins = new Uint8Array(128);
    let rafId = 0;
    let stopped = false;

    const drawBloomStroke = (
      ctx: CanvasRenderingContext2D,
      drawPath: () => void,
      color: string,
      light: number,
      coreWidth: number,
      radius: number,
    ) => {
      const power = bloomResponse(light, 0.72, 0.92);
      if (power < 0.01) return;
      ctx.strokeStyle = color;
      ctx.lineCap = "round";
      ctx.lineJoin = "round";
      const passes: ReadonlyArray<[number, number]> = [
        [coreWidth + radius * 1.9, 0.06 * power],
        [coreWidth + radius * 1.25, 0.1 * power],
        [coreWidth + radius * 0.72, 0.16 * power],
        [coreWidth + radius * 0.34, 0.24 * power],
      ];
      for (const [w, alpha] of passes) {
        ctx.globalAlpha = Math.min(0.65, alpha);
        ctx.lineWidth = w;
        drawPath();
        ctx.stroke();
      }
      ctx.globalAlpha = 1;
    };

    const draw = (now: number) => {
      if (stopped) return;
      const {
        primary: c1,
        secondary: c2,
        playing: isPlaying,
        calm: isCalm,
        showWater: drawWater,
        showDroplets: drawDroplets,
        showRefraction: drawRefraction,
        showChevrons: drawChevrons,
        waterGain: wGain,
        strength: gainPct,
        onEnergy: reportEnergy,
      } = propsRef.current;

      const cssW = canvas.clientWidth || 314;
      const cssH = canvas.clientHeight || 86;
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
      const waterScale = Math.max(0.5, Math.min(2.4, wGain / 160));
      let peak = 0;
      let pan = 0;
      if (isPlaying && !isCalm && (drawWater || drawChevrons)) {
        const { analyser } = getAnalyser();
        if (analyser) {
          analyser.getByteFrequencyData(bins);
          let lowL = 0;
          let lowR = 0;
          for (let i = 0; i < 12; i++) lowL += bins[i];
          for (let i = 12; i < 28; i++) lowR += bins[i];
          peak = Math.min(1, ((lowL + lowR) / (28 * 195)) * gain * waterScale);
          const denom = Math.max(1, lowL + lowR);
          pan = Math.max(-0.55, Math.min(0.55, (lowR - lowL) / denom));
        } else {
          peak = Math.min(1, Math.max(0, bass.current || 0) * gain * waterScale);
        }
        advanceWaterField(field, now, peak, pan, 1.0, drawDroplets ? 0.92 : 0, 1.0);
      } else {
        clearWaterField(field);
      }

      if (reportEnergy) reportEnergy(field.energy);

      const e = field.energy;
      if (e > 0.004 && (drawWater || drawChevrons)) {
        const opacity = Math.min(1, Math.sqrt(e) * 0.96);

        // 1. Real WaterField surface wave along bottom edge (crisp specular ridge + kick droplets)
        if (drawWater) {
          const depth = 23;
          const baseY = cssH - 2;
          const amp = depth * 0.96;
          const dx = cssW / WATER_END;
          const weight = Math.max(1.0, Math.min(1.65, depth * 0.085));

          const traceWave = () => {
            ctx.beginPath();
            let lastX = 0;
            let lastY = baseY;
            for (let i = 0; i <= WATER_END; i++) {
              const x = i * dx;
              const y = baseY - amp * waterHeightAt(field.height[i]);
              if (i === 0) ctx.moveTo(x, y);
              else ctx.quadraticCurveTo(lastX, lastY, (x + lastX) * 0.5, (y + lastY) * 0.5);
              lastX = x;
              lastY = y;
            }
            ctx.lineTo(cssW, baseY);
          };

          // Translucent body wash
          const wash = ctx.createLinearGradient(0, baseY - depth, 0, baseY);
          wash.addColorStop(0, c1 + "55");
          wash.addColorStop(1, c2 + "08");
          traceWave();
          ctx.lineTo(cssW, baseY);
          ctx.lineTo(0, baseY);
          ctx.closePath();
          ctx.fillStyle = wash;
          ctx.globalAlpha = 0.78 * opacity;
          ctx.fill();

          // Soft-knee bloom halo around crest
          drawBloomStroke(ctx, traceWave, c1, opacity * 0.85, weight, depth * 0.42);

          // Crisp gradient ridge core
          const ridge = ctx.createLinearGradient(0, 0, cssW, 0);
          ridge.addColorStop(0, c2);
          ridge.addColorStop(0.32, c1);
          ridge.addColorStop(0.5, "#f6fcff");
          ridge.addColorStop(0.68, c1);
          ridge.addColorStop(1, c2);
          traceWave();
          ctx.strokeStyle = ridge;
          ctx.lineWidth = weight;
          ctx.globalAlpha = opacity;
          ctx.stroke();

          // WaterOptics.java: subtle Snell-refracted caustic shimmer beneath curved crests
          if (drawRefraction) {
            ctx.strokeStyle = "#d8f8ff";
            ctx.lineWidth = 0.9;
            ctx.lineCap = "round";
            for (let i = 4; i < WATER_END - 4; i += 4) {
              const h = field.height[i];
              if (h < 0.08) continue;
              const slope = (field.height[i + 2] - field.height[i - 2]) * 0.65;
              const shift = waterOpticsOffset(slope, depth * 0.45);
              const x = i * dx + shift;
              const yTop = baseY - amp * waterHeightAt(h) + 2;
              const rayLen = Math.min(12, 3 + Math.abs(slope) * 14 * h);
              ctx.globalAlpha = Math.min(0.42, opacity * h * 0.48);
              ctx.beginPath();
              ctx.moveTo(x, yTop);
              ctx.lineTo(x + shift * 0.45, Math.min(baseY, yTop + rayLen));
              ctx.stroke();
            }
          }

          // Tiny parabolic spray droplets on strong kicks (> 0.62)
          if (drawDroplets) {
            ctx.fillStyle = "#eaffff";
            ctx.globalAlpha = Math.min(0.92, opacity);
            for (let i = 0; i < field.dropAlive.length; i++) {
              if (!field.dropAlive[i]) continue;
              const px = field.dropX[i] * dx;
              const py = baseY - amp * field.dropY[i];
              if (py < 2 || py > baseY) continue;
              ctx.beginPath();
              ctx.arc(px, py, weight * (0.72 + 0.14 * (i % 3)), 0, Math.PI * 2);
              ctx.fill();
            }
          }
          ctx.globalAlpha = 1;
        }

        // 2. UPWARD-pointing ChevronRun triple chevrons (^) launched from bottom center
        if (drawChevrons) {
          const cx = cssW / 2;
          const span = cssH - 14;
          for (let j = field.beats.count - 1; j >= 0; j--) {
            const t = waterTravel(field, j);
            if (t < 0 || t >= 1) continue;
            const power = field.beats.levels[j];
            const size = Math.min(10.5, 6.2 + 3.8 * power);
            // Distance traveled strictly UPWARD from bottom edge (y = cssH - 10)
            const travel = chevronTip(t, span, size);
            const tipY = cssH - 10 - travel;
            const fade = Math.min(1, Math.min(t * 14, (1 - t) * 4.5));
            const stroke = Math.max(1.05, size * 0.21);

            for (let n = 2; n >= 0; n--) {
              const y = tipY + n * size * 0.92;
              if (y > cssH + 4 || y < -size * 2) continue;
              const alpha = opacity * fade * (0.68 + 0.32 * power) * (1 - n * 0.24);
              const tint = n === 2 ? c2 : c1;
              const drawChevronUp = () => {
                ctx.beginPath();
                // Upward-pointing ^ chevron (left leg -> peak -> right leg)
                ctx.moveTo(cx - size * 1.18, y + size * 0.72);
                ctx.lineTo(cx, y);
                ctx.lineTo(cx + size * 1.18, y + size * 0.72);
              };

              drawBloomStroke(ctx, drawChevronUp, tint, alpha * 0.9, stroke, size * 0.55);

              ctx.strokeStyle = tint;
              ctx.lineWidth = stroke * 2.1;
              ctx.lineCap = "round";
              ctx.lineJoin = "round";
              ctx.globalAlpha = 0.22 * alpha;
              drawChevronUp();
              ctx.stroke();

              ctx.lineWidth = stroke;
              ctx.globalAlpha = 0.94 * alpha;
              drawChevronUp();
              ctx.stroke();

              if (n === 0) {
                ctx.strokeStyle = "#f8fbff";
                ctx.lineWidth = stroke * 0.56;
                ctx.globalAlpha = 0.88 * alpha;
                drawChevronUp();
                ctx.stroke();
              }
            }
          }
          ctx.globalAlpha = 1;
        }
      }

      if (isPlaying && !isCalm) {
        rafId = requestAnimationFrame(draw);
      } else if (field.energy > 0.005) {
        rafId = requestAnimationFrame(draw);
      }
    };

    rafId = requestAnimationFrame(draw);
    return () => {
      stopped = true;
      cancelAnimationFrame(rafId);
    };
  }, [
    bass,
    getAnalyser,
    playing,
    calm,
    showWater,
    showDroplets,
    showRefraction,
    showChevrons,
    waterGain,
    strength,
    primary,
    secondary,
  ]);

  return (
    <canvas
      ref={ref}
      className="mob-bottom-dock-canvas"
      aria-hidden="true"
    />
  );
}
