import { useEffect, useRef, useState } from "react";
import { invoke } from "@tauri-apps/api/core";
import {
  createSpectrumPhysics,
  stepSpectrumPhysics,
} from "../utils/rigPhysics";

import { bloomResponse, bloomSpectrum, drawWave, speakerLight, stereoPan, type Stereo } from "../utils/pulse";

interface SpectrumProps {
  bloom: number;
  wave: boolean;
  edge: { current: HTMLDivElement | null };
  bass: { current: number };
  native: boolean;
  player: HTMLAudioElement;
  accent: string;
  getAnalyser: () => { context?: AudioContext; analyser?: AnalyserNode };
}

const BANDS = 24;

export function Spectrum({
  native,
  bloom,
  wave,
  edge,
  bass,
  player,
  accent,
  getAnalyser,
}: SpectrumProps) {
  const canvasRef = useRef<HTMLCanvasElement>(null);
  const waveRef = useRef(wave);
  waveRef.current = wave;
  const bloomRef = useRef(bloom);
  bloomRef.current = bloom;
  const accentRef = useRef(accent);
  accentRef.current = accent;
  const [lost, fail] = useState(false);

  useEffect(() => {
    const rim = edge.current;
    let stopped = false;
    let timerId = 0;
    let rafId = 0;
    let previousLost = false;
    let lastTime = performance.now();

    const physics = createSpectrumPhysics(BANDS);
    const bins = new Uint8Array(1024);
    const bands = new Array<number>(BANDS).fill(0);
    const edges = new Uint16Array(BANDS + 1);
    let sampleRate = 0;
    let nextSample = 0;
    let pending = false;
    let received = false;
    let latest: { bands: number[]; stereo: Stereo } | null = null;
    let receivedAt = 0;
    let left = 0, right = 0;


    // A slow round trip must not stall the animation or queue another read.
    function sample(now: number) {
      if (pending || now < nextSample) return;
      nextSample = now + 1000 / 30 - 1;
      pending = true;
      void invoke<{ bands: number[]; stereo: Stereo } | null>("spectrum").catch(() => null).then(values => {
        if (stopped) return;
        pending = false;
        received = true;
        latest = values;
        receivedAt = performance.now();
        // Wake the renderer immediately when playback restarts after silence.
        if (timerId && (values?.bands.some(n => n > 0.01) || previousLost !== !values)) {
          clearTimeout(timerId);
          timerId = 0;
          rafId = requestAnimationFrame(tick);
        }
      });
    }

    function draw() {
      const canvas = canvasRef.current;
      if (!canvas) return;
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
      const barW = Math.min(2.2, Math.max(0.8, cssW / BANDS * 0.65));
      const step = (cssW - barW) / Math.max(1, BANDS - 1);
      const midY = cssH / 2;
      const maxBarH = cssH - 4;

      const grad = ctx.createLinearGradient(0, 2, 0, cssH - 2);
      grad.addColorStop(0, "#ffffff");
      grad.addColorStop(0.28, color);
      grad.addColorStop(0.72, color);
      grad.addColorStop(1, "#ffffff");

      if (waveRef.current) {
        drawWave(ctx, physics.levels, cssW, cssH, color, grad);
      } else {
        for (let i = 0; i < BANDS; i++) {
          const x = i * step;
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
      }
      ctx.globalAlpha = 1;

      const light = Math.max(bass.current, 0.8 * Math.max(...physics.levels));
      const power = previousLost ? 0 : bloomResponse(light, bloomRef.current / 100);
      bloomSpectrum(ctx, power);
      if (rim) {
        const pan = stereoPan(left, right);
        rim.style.setProperty("--pan", (50 + pan * 39).toFixed(1) + "%");
        rim.style.setProperty("--left", left.toFixed(3));
        rim.style.setProperty("--right", right.toFixed(3));
        rim.style.opacity = (power * 0.56).toFixed(3);
      }
    }

    function tick(now: number) {
      if (stopped) return;
      timerId = 0;
      const dt = Math.min(0.08, (now - lastTime) / 1000);
      lastTime = now;

      let values: number[] | null = null;
      if (native) {
        sample(now);
        values = latest && now - receivedAt < 250 ? latest.bands : null;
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
          if (context.sampleRate !== sampleRate) {
            sampleRate = context.sampleRate;
            for (let i = 0; i <= BANDS; i++) {
              const hz = 180 * (Math.pow(1 + 16000 / 180, i / BANDS) - 1);
              edges[i] = Math.min(bins.length, Math.round(hz * 2048 / sampleRate));
            }
          }
          for (let i = 0; i < BANDS; i++) {
            const start = edges[i];
            const end = Math.min(bins.length, Math.max(start + 1, edges[i+1]));
            let peak = 0;
            for (let b = start; b < end; b++) peak = Math.max(peak, bins[b]);
            bands[i] = peak / 255;
          }
          values = bands;
        }
      }

      const missing = native && received && !values;
      if (previousLost !== missing) {
        previousLost = missing;
        fail(missing);
      }

      const active = stepSpectrumPhysics(physics, values, dt);
      const lv = physics.levels;
      bass.current = Math.max(lv[0], lv[1], lv[2], lv[3], lv[4]);
      const pair = native && values ? latest?.stereo : null;
      const follow = (v: number, target: number) =>
        target + (v - target) * Math.exp(-dt / (target > v ? 0.028 : 0.13));
      left = follow(left, pair ? speakerLight(pair[0]) : bass.current);
      right = follow(right, pair ? speakerLight(pair[1]) : bass.current);
      draw();

      if (active || (values && values.some((v) => v > 0.01))) {
        rafId = requestAnimationFrame(tick);
      } else {
        timerId = window.setTimeout(() => {
          timerId = 0;
          rafId = requestAnimationFrame(tick);
        }, 140);
      }
    }

    rafId = requestAnimationFrame(tick);
    return () => {
      stopped = true;
      if (rim) rim.style.opacity = "0";
      clearTimeout(timerId);
      cancelAnimationFrame(rafId);
    };
  }, [native, player, getAnalyser, edge]);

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
