export type SoundscapeLayerId = "rain" | "fire" | "wind" | "brown";

export type SoundscapePresetId =
  | "rainy-night"
  | "campfire"
  | "deep-focus"
  | "midnight-pine";

export interface SoundscapeState {
  playing: boolean;
  master: number;
  layers: Record<SoundscapeLayerId, number>;
  preset: SoundscapePresetId | "custom";
  syncWithFocus: boolean;
}

export interface SoundscapeLayerMeta {
  id: SoundscapeLayerId;
  label: string;
  caption: string;
}

export interface SoundscapePresetMeta {
  id: SoundscapePresetId;
  label: string;
  layers: Record<SoundscapeLayerId, number>;
}

export interface SkyAtmosphere {
  rain: number;
  fire: number;
  wind: number;
}

export const SOUNDSCAPE_STORAGE_KEY = "pawisland-soundscape-v1";

export const SOUNDSCAPE_LAYERS: readonly SoundscapeLayerMeta[] = [
  { id: "rain", label: "Mưa đêm", caption: "Hạt mưa nhẹ trên mái hiên" },
  { id: "fire", label: "Lửa trại", caption: "Tiếng củi ấm tách nhẹ" },
  { id: "wind", label: "Gió rừng", caption: "Gió qua đồi thông khuya" },
  { id: "brown", label: "Tiếng ồn nâu", caption: "Nền trầm giúp tập trung sâu" },
] as const;

export const SOUNDSCAPE_PRESETS: readonly SoundscapePresetMeta[] = [
  {
    id: "rainy-night",
    label: "Đêm mưa",
    layers: { rain: 68, fire: 0, wind: 26, brown: 0 },
  },
  {
    id: "campfire",
    label: "Bếp lửa",
    layers: { rain: 0, fire: 72, wind: 22, brown: 0 },
  },
  {
    id: "deep-focus",
    label: "Tập trung",
    layers: { rain: 26, fire: 0, wind: 0, brown: 58 },
  },
  {
    id: "midnight-pine",
    label: "Rừng khuya",
    layers: { rain: 18, fire: 32, wind: 62, brown: 0 },
  },
] as const;

export const DEFAULT_SOUNDSCAPE: SoundscapeState = {
  playing: false,
  master: 68,
  layers: { rain: 68, fire: 0, wind: 26, brown: 0 },
  preset: "rainy-night",
  syncWithFocus: false,
};

function clampVolume(value: unknown, fallback: number): number {
  const n = typeof value === "number" ? value : Number(value);
  if (!Number.isFinite(n)) return fallback;
  return Math.max(0, Math.min(100, Math.round(n)));
}

export function matchSoundscapePreset(
  layers: Record<SoundscapeLayerId, number>,
): SoundscapePresetId | "custom" {
  for (const preset of SOUNDSCAPE_PRESETS) {
    if (
      preset.layers.rain === layers.rain &&
      preset.layers.fire === layers.fire &&
      preset.layers.wind === layers.wind &&
      preset.layers.brown === layers.brown
    ) {
      return preset.id;
    }
  }
  return "custom";
}

export function normalizeSoundscapeState(raw: unknown): SoundscapeState {
  if (!raw || typeof raw !== "object") return { ...DEFAULT_SOUNDSCAPE, layers: { ...DEFAULT_SOUNDSCAPE.layers } };
  const obj = raw as Record<string, unknown>;
  const rawLayers =
    obj.layers && typeof obj.layers === "object"
      ? (obj.layers as Record<string, unknown>)
      : {};
  const layers: Record<SoundscapeLayerId, number> = {
    rain: clampVolume(rawLayers.rain, DEFAULT_SOUNDSCAPE.layers.rain),
    fire: clampVolume(rawLayers.fire, DEFAULT_SOUNDSCAPE.layers.fire),
    wind: clampVolume(rawLayers.wind, DEFAULT_SOUNDSCAPE.layers.wind),
    brown: clampVolume(rawLayers.brown, DEFAULT_SOUNDSCAPE.layers.brown),
  };
  return {
    // Never auto-blast audio on cold page load; user explicitly starts playback.
    playing: false,
    master: clampVolume(obj.master, DEFAULT_SOUNDSCAPE.master),
    layers,
    preset: matchSoundscapePreset(layers),
    syncWithFocus: obj.syncWithFocus === true,
  };
}

export function readSoundscapeState(): SoundscapeState {
  try {
    const stored = localStorage.getItem(SOUNDSCAPE_STORAGE_KEY);
    if (!stored) return normalizeSoundscapeState(null);
    return normalizeSoundscapeState(JSON.parse(stored));
  } catch {
    return normalizeSoundscapeState(null);
  }
}

export function writeSoundscapeState(state: SoundscapeState): void {
  try {
    const persisted = {
      master: state.master,
      layers: state.layers,
      preset: state.preset,
      syncWithFocus: state.syncWithFocus,
    };
    localStorage.setItem(SOUNDSCAPE_STORAGE_KEY, JSON.stringify(persisted));
  } catch {
    // Ignore storage quota / private mode failures
  }
}

export function hasAudibleLayer(state: SoundscapeState): boolean {
  return (
    state.master > 0 &&
    (state.layers.rain > 0 ||
      state.layers.fire > 0 ||
      state.layers.wind > 0 ||
      state.layers.brown > 0)
  );
}

export function applySoundscapePreset(
  state: SoundscapeState,
  presetId: SoundscapePresetId,
  autoPlay = true,
): SoundscapeState {
  const found = SOUNDSCAPE_PRESETS.find((p) => p.id === presetId);
  if (!found) return state;
  return {
    ...state,
    playing: autoPlay ? true : state.playing,
    master: state.master === 0 ? DEFAULT_SOUNDSCAPE.master : state.master,
    layers: { ...found.layers },
    preset: found.id,
  };
}

export function setSoundscapeLayerVolume(
  state: SoundscapeState,
  layerId: SoundscapeLayerId,
  volume: number,
): SoundscapeState {
  const nextVal = clampVolume(volume, state.layers[layerId]);
  const nextLayers = {
    ...state.layers,
    [layerId]: nextVal,
  };
  const nextPreset = matchSoundscapePreset(nextLayers);
  const anyOn =
    nextLayers.rain > 0 ||
    nextLayers.fire > 0 ||
    nextLayers.wind > 0 ||
    nextLayers.brown > 0;
  return {
    ...state,
    playing: anyOn ? state.playing : false,
    layers: nextLayers,
    preset: nextPreset,
  };
}

export function setSoundscapeMaster(
  state: SoundscapeState,
  master: number,
): SoundscapeState {
  return {
    ...state,
    master: clampVolume(master, state.master),
  };
}

export function toggleSoundscapePlaying(
  state: SoundscapeState,
): SoundscapeState {
  if (state.playing) {
    return { ...state, playing: false };
  }
  // If all layers were dragged to 0, gently restore the rainy-night starter bed
  const anyLayer =
    state.layers.rain > 0 ||
    state.layers.fire > 0 ||
    state.layers.wind > 0 ||
    state.layers.brown > 0;
  const nextLayers = anyLayer
    ? state.layers
    : { ...DEFAULT_SOUNDSCAPE.layers };
  return {
    ...state,
    playing: true,
    master: state.master === 0 ? DEFAULT_SOUNDSCAPE.master : state.master,
    layers: nextLayers,
    preset: matchSoundscapePreset(nextLayers),
  };
}

export function computeSkyAtmosphere(state: SoundscapeState): SkyAtmosphere {
  if (!state.playing || state.master <= 0) {
    return { rain: 0, fire: 0, wind: 0 };
  }
  const scale = state.master / 100;
  return {
    rain: Number(((state.layers.rain / 100) * scale).toFixed(3)),
    fire: Number(((state.layers.fire / 100) * scale).toFixed(3)),
    wind: Number(((state.layers.wind / 100) * scale).toFixed(3)),
  };
}

export function getSoundscapeSummary(state: SoundscapeState): string {
  if (!state.playing || !hasAudibleLayer(state)) {
    return "Đang tắt";
  }
  if (state.preset !== "custom") {
    const found = SOUNDSCAPE_PRESETS.find((p) => p.id === state.preset);
    if (found) return found.label;
  }
  const active = SOUNDSCAPE_LAYERS.filter((l) => state.layers[l.id] > 0);
  if (active.length === 1) return active[0].label;
  return `${active[0].label} +${active.length - 1}`;
}
