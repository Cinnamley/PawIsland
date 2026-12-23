import { useEffect, useRef } from "react";

interface PcEdgesOverlayProps {
  enabled: boolean;
  playing: boolean;
  width: number;
  gain: number;
  accent: string;
  trails: boolean;
  bass: { current: number };
}

/** Simulates PawIsland Windows Audio 3D dual-edge stereo light strips inside the PC frame. */
export function PcEdgesOverlay({
  enabled,
  playing,
  width,
  gain,
  accent,
  trails,
  bass,
}: PcEdgesOverlayProps) {
  const leftRef = useRef<HTMLDivElement>(null);
  const rightRef = useRef<HTMLDivElement>(null);
  const orbRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!enabled) return;
    let rafId = 0;
    let phase = 0;
    let smooth = 0;
    let last = performance.now();

    const tick = (now: number) => {
      const dt = Math.min(0.05, Math.max(0.004, (now - last) / 1000));
      last = now;
      const target = playing ? Math.max(0.18, Math.min(1, (bass.current || 0.25) * (gain / 100))) : 0;
      smooth += (target - smooth) * Math.min(1, dt * (target > smooth ? 16 : 6));
      if (playing) phase += dt * (2.2 + smooth * 2.5);

      const leftVal = Math.min(1, smooth * (0.78 + 0.22 * Math.sin(phase)));
      const rightVal = Math.min(1, smooth * (0.78 + 0.22 * Math.cos(phase * 0.92)));
      const pan = playing ? Math.sin(phase * 0.65) * 32 : 0;

      if (leftRef.current) {
        leftRef.current.style.opacity = leftVal.toFixed(3);
      }
      if (rightRef.current) {
        rightRef.current.style.opacity = rightVal.toFixed(3);
      }
      if (orbRef.current) {
        orbRef.current.style.opacity = trails ? (smooth * 0.85).toFixed(3) : "0";
        orbRef.current.style.transform = `translate3d(calc(-50% + ${pan.toFixed(1)}px), 0, 0) scale(${(0.8 + smooth * 0.45).toFixed(2)})`;
      }

      if (playing || smooth > 0.01) {
        rafId = requestAnimationFrame(tick);
      }
    };

    rafId = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(rafId);
  }, [enabled, playing, gain, trails, bass]);

  if (!enabled) return null;
  const clampedW = Math.max(12, Math.min(72, Math.round(width * 0.72)));

  return (
    <div className="pc-edges" aria-hidden="true">
      <div
        ref={leftRef}
        className="pc-edge pc-edge-left"
        style={{
          width: clampedW,
          background: `radial-gradient(ellipse at 0% 50%, color-mix(in srgb, ${accent} 58%, transparent) 0%, transparent 72%)`,
        }}
      />
      <div
        ref={rightRef}
        className="pc-edge pc-edge-right"
        style={{
          width: clampedW,
          background: `radial-gradient(ellipse at 100% 50%, color-mix(in srgb, ${accent} 58%, transparent) 0%, transparent 72%)`,
        }}
      />
      <div
        ref={orbRef}
        className="pc-edge-orb"
        style={{
          background: `radial-gradient(circle, ${accent} 0%, transparent 70%)`,
        }}
      />
    </div>
  );
}
