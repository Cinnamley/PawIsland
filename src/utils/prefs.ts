export interface Prefs {
  dance: boolean;
  pill: boolean;
  peek: boolean;
  fold: boolean;
  foldSeconds: number;
  horizontal: number;
  gap: number;
  player: string;
  discord?: import('./discord').Options;
  onlineLyrics: boolean;
  skin: "shark" | "layered";
  theme: number;
  glass: number;
  bloom: number;
  wave: boolean;
  stereoEdges: boolean;
  edgeWidth: number;
  edgeGain: number;
  edgeTrails: boolean;
  motion: number;
  stars: boolean;
  calm: boolean;
  hideFullscreen: boolean;
  monitor: number;
  focusMinutes: number;
  aiActivityEnabled: boolean;
  aiShowProject: boolean;
  aiPinnedSource: "codex" | "antigravity";
  aiAutoFollow: boolean;
}

export const THEMES = [
  {
    name: "Sakura",
    accent: "#ffb7c6",
    ink: "#241925",
    sky: "#524964",
    horizon: "#e9cad4",
    sun: "#fff1e6",
    hillFar: "#7c6d87",
    hillMid: "#574b66",
    hillNear: "#372e45",
  },
  {
    name: "Mint",
    accent: "#99dfc5",
    ink: "#122326",
    sky: "#446270",
    horizon: "#cde2dc",
    sun: "#f4fff7",
    hillFar: "#5d7e87",
    hillMid: "#3e5c66",
    hillNear: "#243b45",
  },
  {
    name: "Peach",
    accent: "#ffb58d",
    ink: "#271b1c",
    sky: "#625368",
    horizon: "#f0d2c2",
    sun: "#fff5df",
    hillFar: "#8c727c",
    hillMid: "#624d5a",
    hillNear: "#3d2f3a",
  },
  {
    name: "Moon",
    accent: "#b7c8ff",
    ink: "#141724",
    sky: "#47577c",
    horizon: "#cbd4e4",
    sun: "#fff7e6",
    hillFar: "#6c7c9e",
    hillMid: "#4b5978",
    hillNear: "#2d3752",
  },
] as const;

export const DEFAULT_PREFS: Prefs = {
  dance: true,
  pill: true,
  peek: true,
  fold: false,
  foldSeconds: 4,
  horizontal: 50,
  gap: 0,
  player: "",
  onlineLyrics: true,
  skin: "shark",
  theme: 3,
  glass: 72,
  bloom: 100,
  wave: false,
  stereoEdges: true,
  edgeWidth: 56,
  edgeGain: 120,
  edgeTrails: true,
  motion: 100,
  stars: true,
  calm: true,
  hideFullscreen: true,
  monitor: 0,
  focusMinutes: 25,
  aiActivityEnabled: true,
  aiShowProject: false,
  aiPinnedSource: "codex",
  aiAutoFollow: false,
};

function clampNumber(
  value: unknown,
  fallback: number,
  min: number,
  max: number,
): number {
  const n =
    typeof value === "number" && Number.isFinite(value) ? value : fallback;
  return Math.max(min, Math.min(max, Math.round(n)));
}

export function normalizePrefs(raw: unknown): Prefs {
  const obj =
    raw && typeof raw === "object" ? (raw as Record<string, unknown>) : {};
  return {
    dance: obj.dance !== false,
    pill: obj.pill !== false,
    peek: obj.peek !== false,
    fold: obj.fold === true,
    foldSeconds: clampNumber(obj.foldSeconds, DEFAULT_PREFS.foldSeconds, 3, 20),
    horizontal: clampNumber(obj.horizontal, DEFAULT_PREFS.horizontal, 0, 100),
    gap: clampNumber(obj.gap, DEFAULT_PREFS.gap, 0, 160),
    player: typeof obj.player === "string" ? obj.player.slice(0, 512) : "",
    discord: obj.discord as Prefs['discord'],
    onlineLyrics: obj.onlineLyrics !== false,
    skin: obj.skin === "layered" ? "layered" : "shark",
    theme: clampNumber(obj.theme, DEFAULT_PREFS.theme, 0, THEMES.length - 1),
    glass: clampNumber(obj.glass, DEFAULT_PREFS.glass, 0, 100),
    bloom: clampNumber(obj.bloom, DEFAULT_PREFS.bloom, 0, 175),
    wave: obj.wave === true,
    stereoEdges: obj.stereoEdges !== false,
    edgeWidth: clampNumber(obj.edgeWidth, DEFAULT_PREFS.edgeWidth, 12, 112),
    edgeGain: clampNumber(obj.edgeGain, DEFAULT_PREFS.edgeGain, 0, 250),
    edgeTrails: obj.edgeTrails !== false,
    motion: clampNumber(obj.motion, DEFAULT_PREFS.motion, 60, 150),
    stars: typeof obj.stars === "boolean" ? obj.stars : DEFAULT_PREFS.stars,
    calm: typeof obj.calm === "boolean" ? obj.calm : DEFAULT_PREFS.calm,
    hideFullscreen:
      typeof obj.hideFullscreen === "boolean"
        ? obj.hideFullscreen
        : DEFAULT_PREFS.hideFullscreen,
    monitor: clampNumber(obj.monitor, DEFAULT_PREFS.monitor, 0, 16),
    focusMinutes: clampNumber(
      obj.focusMinutes,
      DEFAULT_PREFS.focusMinutes,
      5,
      90,
    ),
    aiActivityEnabled:
      typeof obj.aiActivityEnabled === "boolean"
        ? obj.aiActivityEnabled
        : DEFAULT_PREFS.aiActivityEnabled,
    aiShowProject: obj.aiShowProject === true,
    aiPinnedSource:
      obj.aiPinnedSource === "antigravity" ? "antigravity" : "codex",
    aiAutoFollow: obj.aiAutoFollow === true,
  };
}

export function readPrefs(storage?: Pick<Storage, "getItem">): Prefs {
  try {
    const store =
      storage ??
      (typeof localStorage !== "undefined" ? localStorage : undefined);
    if (!store) return DEFAULT_PREFS;
    const raw = store.getItem("pawIsland");
    if (!raw) return DEFAULT_PREFS;
    return normalizePrefs(JSON.parse(raw));
  } catch {
    return DEFAULT_PREFS;
  }
}

export function writePrefs(
  prefs: Prefs,
  storage?: Pick<Storage, "setItem">,
): void {
  try {
    const store =
      storage ??
      (typeof localStorage !== "undefined" ? localStorage : undefined);
    store?.setItem("pawIsland", JSON.stringify(prefs));
  } catch {
    // Ignore storage quota or private-mode restrictions.
  }
}
