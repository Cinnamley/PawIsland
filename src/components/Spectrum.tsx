import { useEffect, useRef, useState } from "react";
import { invoke } from "@tauri-apps/api/core";
import {
  createSpectrumPhysics,
  stepSpectrumPhysics,
} from "../utils/rigPhysics";

interface SpectrumProps {
  bass: { current: number };
  native: boolean;
  player: HTMLAudioElement;
  accent: string;
  getAnalyser: () => { context?: AudioContext; analyser?: AnalyserNode };
}

const BANDS = 24;

export function Spectrum({
  native,
  bass,
  player,
  accent,
  getAnalyser,
}: SpectrumProps) {
  const canvasRef = useRef<HTMLCanvasElement>(null);
  const accentRef = useRef(accent);
  accentRef.current = accent;
  const [lost, fail] = useState(false);

  useEffect(() => {
    const phone = (window as any).PawAndroid;
    let lastSample = -Infinity;
    let phoneValues: number[] | null = null;
    let stopped = false;
    let timerId = 0;
    let rafId = 0;
    let previousLost = false;
    let lastTime = performance.now();

    const physics = createSpectrumPhysics(BANDS);
    const bins = new Uint8Array(1024);

    function draw() {
      const canvas = canvasRef.current;
      if (!canvas || (phone && !canvas.clientWidth)) return;
      const cssW = canvas.clientWidth || 72;
      const cssH = canvas.clientHeight || 28;
      const dpr = Math.min(2.5, Math.max(1.5, window.devicePixelRatio || 1));
      const targetW = Math.round(cssW * dpr);
      const targetH = Math.round(cssH * dpr);

      if (canvas.width !== targetW || canvas.height !== targetH) {
        canvas.width = targetW;
        canvas.height = targetH;
      }

      const ctx = canvas.getContext("2d");
      if (!ctx) return;

      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
      ctx.clearRect(0, 0, cssW, cssH);

      const color = previousLost ? "#e18c72" : accentRef.current;
      const gap = (cssW - BANDS * 2) / Math.max(1, BANDS - 1);
      const barW = Math.max(
        1.6,
        Math.min(2.2, (cssW - (BANDS - 1) * 1.1) / BANDS),
      );
      const step = (cssW - barW) / Math.max(1, BANDS - 1);
      const midY = cssH / 2;
      const maxBarH = cssH - 4;

      const grad = ctx.createLinearGradient(0, 2, 0, cssH - 2);
      grad.addColorStop(0, "#ffffff");
      grad.addColorStop(0.28, color);
      grad.addColorStop(0.72, color);
      grad.addColorStop(1, "#ffffff");

      for (let i = 0; i < BANDS; i++) {
        const x = i * (gap > 0 ? step : cssW / BANDS);
        const lv = physics.levels[i];
        const pk = physics.peaks[i];
        const h = 2 + lv * (maxBarH - 2);
        const y = midY - h / 2;

        ctx.fillStyle = lv > 0.02 ? grad : color;
        ctx.globalAlpha = lv > 0.02 ? 0.88 + lv * 0.12 : 0.42;
        ctx.beginPath();
        ctx.roundRect(x, y, barW, h, barW / 2);
        ctx.fill();

        // Delicate floating peak-hold caps on active bands
        if (pk > lv + 0.08 && pk > 0.14) {
          const capOffset = (2 + pk * (maxBarH - 2)) / 2;
          ctx.fillStyle = "#fbf8f4";
          ctx.globalAlpha = Math.min(0.85, (pk - lv) * 2.2);
          ctx.beginPath();
          ctx.roundRect(x, midY - capOffset - 1.2, barW, 1.5, 1);
          ctx.fill();
        }
      }
      ctx.globalAlpha = 1;
    }

    async function tick() {
      const now = performance.now();
      const dt = Math.min(0.08, (now - lastTime) / 1000);
      lastTime = now;

      let values: number[] | null = null;
      if (phone) {
        if (now - lastSample >= 30) {
          lastSample = now;
          const sample = now - (window as any).pawAt < 350 && (window as any).pawBands;
          phoneValues = sample ? sample.map((level: number) => level / 100) : null;
        }
        values = phoneValues;
      } else if (native) {
        values = await invoke<number[] | null>("spectrum").catch(() => null);
      } else {
        const { context, analyser } = getAnalyser();
        if (
          analyser &&
          context &&
          !player.paused &&
          !player.muted &&
          player.volume > 0
        ) {
          analyser.getByteFrequencyData(bins);
          const edge = (i: number) =>
            Math.min(
              1024,
              Math.round(
                (180 * (Math.pow(1 + 16000 / 180, i / BANDS) - 1) * 2048) /
                  context.sampleRate,
              ),
            );
          values = Array.from({ length: BANDS }, (_, i) => {
            const start = edge(i);
            const end = Math.max(start + 1, edge(i + 1));
            let peak = 0;
            for (let b = start; b < end; b++) {
              if (bins[b] > peak) peak = bins[b];
            }
            return peak / 255;
          });
        }
      }

      if (stopped) return;

      const missing = native && !values;
      if (previousLost !== missing) {
        previousLost = missing;
        fail(missing);
      }

      const active = stepSpectrumPhysics(physics, values, dt);
      bass.current = Math.max(0, ...physics.levels.slice(0, 5));
      draw();

      if (active || (values && values.some((v) => v > 0.01))) {
        rafId = requestAnimationFrame(() => {
          void tick();
        });
      } else {
        timerId = window.setTimeout(() => {
          void tick();
        }, 140);
      }
    }

    void tick();
    return () => {
      stopped = true;
      clearTimeout(timerId);
      cancelAnimationFrame(rafId);
    };
  }, [native, player, getAnalyser]);

  return (
    <canvas
      ref={canvasRef}
      className={"wave-canvas " + (lost ? "lost" : "")}
      aria-hidden="true"
      title={
        lost
          ? "Không kết nối được đầu ra âm thanh, đang thử lại"
          : native
            ? "Âm thanh hệ thống"
            : "Âm thanh từ tệp"
      }
    />
  );
}
