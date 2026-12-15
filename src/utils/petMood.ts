export type PetMood = "normal" | "sleepy" | "tired";

export interface PetMoodInput {
  hour: number;
  cpu: number;
  ram: number;
  idleMs: number;
  playing: boolean;
}

export const IDLE_SLEEP_MS = 180_000;

export function resolvePetMood({
  hour,
  cpu,
  ram,
  idleMs,
  playing,
}: PetMoodInput): PetMood {
  if (cpu >= 85 || ram >= 88) {
    return "tired";
  }
  const lateNight = hour >= 23 || hour < 5;
  if (lateNight || (!playing && idleMs >= IDLE_SLEEP_MS)) {
    return "sleepy";
  }
  return "normal";
}

export function formatClock(date = new Date()): string {
  return date.toLocaleTimeString("vi-VN", {
    hour: "2-digit",
    minute: "2-digit",
  });
}

export function formatDuration(seconds: number): string {
  if (!Number.isFinite(seconds) || seconds <= 0) {
    return "0:00";
  }
  const total = Math.floor(seconds);
  const mins = Math.floor(total / 60);
  const secs = total % 60;
  return `${mins}:${secs.toString().padStart(2, "0")}`;
}
