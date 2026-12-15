import { useState, useRef } from "react";
import { formatDuration } from "../utils/petMood";

export function Timeline({
  ratio,
  duration,
  enabled,
  seek,
}: {
  ratio: number;
  duration: number;
  enabled: boolean;
  seek: (ratio: number) => void;
}) {
  const [drag, setDrag] = useState<number | null>(null);
  const dragging = useRef(false);
  const value = drag ?? ratio;
  const label =
    duration > 0
      ? formatDuration(value * duration) + " / " + formatDuration(duration)
      : "Chưa có thời lượng";
  return (
    <input
      className="progress-bar scrub"
      type="range"
      min={0}
      max={1}
      step={0.0001}
      aria-label="Tiến trình bài hát"
      aria-valuetext={label}
      title={
        enabled
          ? label
          : duration > 0
            ? "Ứng dụng phát không hỗ trợ tua"
            : label
      }
      style={{ backgroundSize: 100 * value + "% 4px,100% 4px" }}
      disabled={!enabled}
      value={value}
      onPointerDown={(e) => {
        dragging.current = true;
        e.currentTarget.setPointerCapture(e.pointerId);
        setDrag(ratio);
      }}
      onChange={(e) => {
        const r = e.currentTarget.valueAsNumber;
        if (dragging.current) setDrag(r);
      }}
      onPointerUp={(e) => {
        if (dragging.current) seek(e.currentTarget.valueAsNumber);
        dragging.current = false;
        setDrag(null);
      }}
      onPointerCancel={() => setDrag(null)}
      onLostPointerCapture={() => {
        dragging.current = false;
        setDrag(null);
      }}
      onKeyDown={(e) => {
        if (e.key === "Home" || e.key === "End") {
          e.preventDefault();
          seek(e.key === "Home" ? 0 : 1);
          return;
        }
        if (e.key === "ArrowRight" || e.key === "ArrowLeft") {
          e.preventDefault();
          seek(
            Math.min(
              1,
              Math.max(0, ratio + (e.key === "ArrowRight" ? 5 : -5) / duration),
            ),
          );
        }
      }}
    />
  );
}
