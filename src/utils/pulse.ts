// Pulse's soft knee, with the Android sensitivity set to its midpoint.
export function bloomResponse(light: number, gain: number): number {
  const gate = 0.32;
  if (!Number.isFinite(light) || !Number.isFinite(gain) || light <= gate || gain <= 0) return 0;
  const x = (Math.min(1, light) - gate) / (1 - gate);
  return Math.min(1.75, gain * x * x * (2 - x));
}

// Use only the spectrum's own pixels. Keep the sharp original in front.
export function bloomSpectrum(ctx: CanvasRenderingContext2D, power: number) {
  if (power < 0.01) return;
  ctx.save();
  ctx.resetTransform();
  ctx.globalCompositeOperation = "destination-over";
  ctx.globalAlpha = Math.min(1, power * 0.85);
  ctx.filter = "blur(" + (ctx.canvas.height * 0.085) + "px) brightness(1.5)";
  ctx.drawImage(ctx.canvas, 0, 0);
  ctx.restore();
}

// Join neighbouring bands with a smooth curve, mirrored around the baseline.
export function drawWave(ctx: CanvasRenderingContext2D, levels: number[], width: number,
                         height: number, color: string, gradient: CanvasGradient) {
  const mid = height / 2;
  const step = (width - 2) / (levels.length - 1);
  ctx.beginPath();
  for (const side of [-1, 1]) {
    const y = (i: number) => mid + side * levels[i] * (mid - 2);
    ctx.moveTo(1, y(0));
    for (let i = 1; i < levels.length; i++) {
      const x = 1 + step * i;
      ctx.bezierCurveTo(x - step / 2, y(i - 1), x - step / 2, y(i), x, y(i));
    }
  }
  ctx.lineWidth = 1.4;
  ctx.strokeStyle = Math.max(...levels) > 0.02 ? gradient : color;
  ctx.globalAlpha = 0.42 + Math.max(...levels) * 0.58;
  ctx.stroke();
}

export type Speaker = [number, number, number, number];
export type Stereo = [Speaker, Speaker];

export function speakerLight([sub, bass, mid, air]: Speaker): number {
  return Math.min(1, Math.max(sub, bass) + 0.56 * mid + 0.32 * air);
}

export function stereoPan(left: number, right: number): number {
  return (right - left) / Math.max(0.035, left + right);
}
