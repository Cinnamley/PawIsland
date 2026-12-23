export type PreviewMode = "split" | "pc" | "mobile";
export type MobileIslandState = "dock" | "mini" | "expanded" | "settings";
export type MobilePage = "music" | "lyrics" | "focus" | "space" | "style" | "hub";
export type MobileTab = MobilePage; // backwards compatibility alias
export type SettingsTab = "position" | "style" | "media" | "effects" | "device";
export type WaveStyleId = "silk" | "mirror" | "thin";
export type SkyFilterId = 0 | 1 | 2 | 3;
export type VfxPresetId = "chill" | "cyber" | "glitch" | "overdrive";

export interface MobilePrefs {
  filter: SkyFilterId;
  waveStyle: WaveStyleId;
  transparency: number;
  edgeGlow: boolean;
  edgeGlitch: boolean;
  edgeBands: boolean;
  showBattery: boolean;
  chargeRing: boolean;
  showClock: boolean;
  strength: 50 | 100 | 150;
  speed: 75 | 100 | 125;
  reduced: boolean;
  bottomWater: boolean;
  waterDroplets: boolean;
  waterRefraction: boolean;
  bottomChevrons: boolean;
  vfxPreset: VfxPresetId;
  glitchThreshold: number;
  waterGain: number;
}

export const DEFAULT_MOBILE_PREFS: MobilePrefs = {
  filter: 1,
  waveStyle: "silk",
  transparency: 40,
  edgeGlow: true,
  edgeGlitch: false,
  edgeBands: true,
  showBattery: true,
  chargeRing: true,
  showClock: true,
  strength: 100,
  speed: 100,
  reduced: false,
  bottomWater: true,
  waterDroplets: true,
  waterRefraction: true,
  bottomChevrons: true,
  vfxPreset: "cyber",
  glitchThreshold: 65,
  waterGain: 160,
};

export const VFX_PRESETS: ReadonlyArray<{
  id: VfxPresetId;
  name: string;
}> = [
  { id: "chill", name: "Chill" },
  { id: "cyber", name: "Cyber" },
  { id: "glitch", name: "Glitch" },
  { id: "overdrive", name: "Overdrive" },
];

export function applyVfxPreset(prefs: MobilePrefs, preset: VfxPresetId): MobilePrefs {
  switch (preset) {
    case "chill":
      return {
        ...prefs,
        vfxPreset: preset,
        edgeGlow: true,
        edgeGlitch: false,
        edgeBands: false,
        bottomWater: true,
        waterDroplets: false,
        waterRefraction: true,
        bottomChevrons: true,
        glitchThreshold: 75,
        waterGain: 120,
      };
    case "glitch":
      return {
        ...prefs,
        vfxPreset: preset,
        edgeGlow: true,
        edgeGlitch: true,
        edgeBands: true,
        bottomWater: true,
        waterDroplets: true,
        waterRefraction: true,
        bottomChevrons: true,
        glitchThreshold: 58,
        waterGain: 175,
      };
    case "overdrive":
      return {
        ...prefs,
        vfxPreset: preset,
        edgeGlow: true,
        edgeGlitch: true,
        edgeBands: true,
        bottomWater: true,
        waterDroplets: true,
        waterRefraction: true,
        bottomChevrons: true,
        glitchThreshold: 48,
        waterGain: 210,
      };
    case "cyber":
    default:
      return {
        ...prefs,
        vfxPreset: "cyber",
        edgeGlow: true,
        edgeGlitch: false,
        edgeBands: true,
        bottomWater: true,
        waterDroplets: true,
        waterRefraction: true,
        bottomChevrons: true,
        glitchThreshold: 65,
        waterGain: 160,
      };
  }
}

// Exact palette constants from mobile/app/src/main/java/com/cinnamley/pawisland/SoundScene.java
export const SKY_FILTERS: ReadonlyArray<{
  id: SkyFilterId;
  name: string;
  primary: string | null;
  secondary: string | null;
}> = [
  { id: 0, name: "Gốc", primary: null, secondary: null },
  { id: 1, name: "Cực quang", primary: "#62f6c8", secondary: "#8192ff" },
  { id: 2, name: "Nắng", primary: "#ffbb67", secondary: "#ff7694" },
  { id: 3, name: "Tinh vân", primary: "#d6a0ff", secondary: "#67ceff" },
];

export const WAVE_STYLES: ReadonlyArray<{ id: WaveStyleId; name: string }> = [
  { id: "silk", name: "Dải lụa" },
  { id: "mirror", name: "Đối xứng" },
  { id: "thin", name: "Nét mảnh" },
];

// Exact preset levels from mobile/app/src/main/java/com/cinnamley/pawisland/Ambient.java
export const ANDROID_AMBIENT_PRESETS: ReadonlyArray<{
  id: "rain" | "fire" | "forest";
  name: string;
  rain: number;
  fire: number;
  wind: number;
  brown: number;
}> = [
  { id: "rain", name: "Mưa êm", rain: 76, fire: 0, wind: 28, brown: 12 },
  { id: "fire", name: "Bếp lửa", rain: 0, fire: 86, wind: 17, brown: 30 },
  { id: "forest", name: "Tán cây", rain: 15, fire: 0, wind: 68, brown: 49 },
];

export function resolveFilterColors(
  filterId: SkyFilterId,
  themeAccent: string,
): { primary: string; secondary: string } {
  const entry = SKY_FILTERS[filterId] ?? SKY_FILTERS[0];
  return {
    primary: entry.primary ?? themeAccent,
    secondary: entry.secondary ?? themeAccent,
  };
}

export function clampTransparency(value: number): number {
  if (!Number.isFinite(value)) return DEFAULT_MOBILE_PREFS.transparency;
  return Math.max(0, Math.min(100, Math.round(value)));
}

/** Exact match of Ui.backing(transparency) in Android: Color.argb(255*(100-t)/100, 5, 8, 14). */
export function backingAlpha(transparency: number): number {
  return Math.round(100 - clampTransparency(transparency)) / 100;
}

/** Exact native design dimensions from IslandView.java:184-193 */
export interface IslandDesignSize {
  width: number;
  height: number;
  radius: number;
  petSize: number;
  petLeft: number;
}

export function getAndroidPageSize(
  page: MobilePage,
  hasTrack: boolean,
  waveSpace = 46,
): IslandDesignSize {
  switch (page) {
    case "music":
      return {
        width: 460,
        height: hasTrack ? 344 + waveSpace : 266,
        radius: 26,
        petSize: hasTrack ? 73 : 191,
        petLeft: hasTrack ? 18 : 4,
      };
    case "lyrics":
      return { width: 484, height: 380, radius: 26, petSize: 0, petLeft: 0 };
    case "focus":
      return { width: 460, height: 284, radius: 26, petSize: 135, petLeft: 4 };
    case "space":
      return { width: 484, height: 412, radius: 26, petSize: 135, petLeft: 4 };
    case "style":
      return { width: 484, height: 366, radius: 26, petSize: 0, petLeft: 0 };
    case "hub":
    default:
      return { width: 484, height: 322, radius: 26, petSize: 0, petLeft: 0 };
  }
}

/** Matches CameraDock.java geometry scaled to CSS pixels for the Galaxy A56 5G frame. */
export interface DockGeometry {
  width: number;
  height: number;
  radius: number;
}

export function computeMobileDockGeometry(
  state: MobileIslandState,
  hasCaption: boolean,
  containerWidth = 340,
): DockGeometry {
  const safeMax = Math.max(240, Math.floor(containerWidth - 16));
  if (state === "dock") {
    return {
      width: Math.min(safeMax, hasCaption ? 256 : 92),
      height: hasCaption ? 70 : 32,
      radius: hasCaption ? 20 : 999,
    };
  }
  if (state === "mini") {
    return {
      width: Math.min(safeMax, hasCaption ? 284 : 262),
      height: hasCaption ? 86 : 56,
      radius: 22,
    };
  }
  return {
    width: safeMax,
    height: 432,
    radius: 28,
  };
}

/** Smoothly advance mobile island state on camera tap. */
export function nextMobileState(
  current: MobileIslandState,
  direction: "expand" | "collapse",
): MobileIslandState {
  if (direction === "expand") {
    if (current === "dock") return "mini";
    return "expanded";
  }
  if (current === "expanded" || current === "settings") return "mini";
  return "dock";
}

export function computePreviewModeLayout(mode: PreviewMode): {
  showPc: boolean;
  showMobile: boolean;
} {
  return {
    showPc: mode === "split" || mode === "pc",
    showMobile: mode === "split" || mode === "mobile",
  };
}
