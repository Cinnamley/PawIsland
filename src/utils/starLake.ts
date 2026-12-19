import type { LyricLine } from "./lyrics";

export function skySeed(track: string) {
  let seed = 17;
  for (const c of track) seed = (Math.imul(seed, 31) + c.charCodeAt(0)) >>> 0;
  return seed;
}

export function randomSky(seed: number) {
  return () =>
    (seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0) / 4294967296;
}

export function songStars(
  lines: Pick<LyricLine, "start" | "text">[],
  duration: number,
  shift: number,
) {
  const points: { time: number; label: string }[] = [];
  for (const line of lines) {
    const time = Math.max(0, line.start - shift / 1000);
    if (
      !line.text.trim() ||
      !Number.isFinite(time) ||
      (duration > 0 && time >= duration)
    )
      continue;
    if (points.length && time <= points[points.length - 1].time) continue;
    points.push({ time, label: line.text.trim() });
  }
  if (points.length || !(duration > 0 && Number.isFinite(duration)))
    return points;
  return Array.from({ length: 7 }, (_, i) => ({
    time: (duration * i) / 7,
    label: "",
  }));
}

export function starIndex(points: { time: number }[], time: number) {
  let low = 0,
    high = points.length;
  while (low < high) {
    const mid = (low + high) >>> 1;
    if (points[mid].time <= time) low = mid + 1;
    else high = mid;
  }
  return low - 1;
}
