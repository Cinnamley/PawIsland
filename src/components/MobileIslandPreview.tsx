import { useEffect, useMemo, useRef, useState } from "react";
import {
  AlignLeft,
  ArrowLeft,
  Camera,
  ChevronDown,
  ChevronUp,
  Clock,
  CloudRain,
  Download,
  MoreHorizontal,
  Music,
  Palette,
  Pause,
  Play,
  Power,
  RotateCcw,
  Signal,
  SlidersHorizontal,
  Smartphone,
  SkipBack,
  SkipForward,
  Waves,
  Wifi,
  BatteryCharging,
  PawPrint,
} from "lucide-react";
import { AnimatePresence, motion } from "motion/react";
import { Pet, type GlobalGaze } from "../Pet";
import { MobileWaveCanvas } from "./MobileWaveCanvas";
import { MobileBottomDockCanvas } from "./MobileBottomDockCanvas";
import { MobileEdgeLightCanvas } from "./MobileEdgeLightCanvas";
import { AndroidNightSky } from "./AndroidNightSky";
import { computeHaloSpeedDeg, springStep } from "../utils/mobileMotion";
import {
  ANDROID_AMBIENT_PRESETS,
  type MobileIslandState,
  type MobilePage,
  type MobilePrefs,
  type SettingsTab,
  SKY_FILTERS,
  VFX_PRESETS,
  WAVE_STYLES,
  applyVfxPreset,
  backingAlpha,
  getAndroidPageSize,
  resolveFilterColors,
} from "../utils/mobilePreview";
import { THEMES, type Prefs } from "../utils/prefs";
import type { MediaSnapshot } from "./MediaView";
import type { ParsedLyrics } from "../utils/lyrics";
import type { LyricsStatus } from "./useSongLyrics";
import { currentCaption } from "../utils/captions";
import { formatFocusCountdown, type FocusState } from "../utils/focusTimer";
import type { PetMood } from "../utils/petMood";
import type {
  SoundscapeLayerId,
  SoundscapePresetId,
  SoundscapeState,
} from "../utils/soundscape";

interface MobileIslandPreviewProps {
  islandState: MobileIslandState;
  onChangeState: (next: MobileIslandState) => void;
  mobilePrefs: MobilePrefs;
  onChangeMobilePrefs: (next: MobilePrefs) => void;
  prefs: Prefs;
  onSavePrefs: (next: Prefs) => void;
  song: MediaSnapshot;
  playbackTime: number;
  lyrics: ParsedLyrics | null;
  lyricShift: number;
  onShiftLyrics: (deltaMs: number) => void;
  lyricsStatus: LyricsStatus;
  focus: FocusState;
  onSelectFocusPreset: (minutes: number) => void;
  onToggleFocus: () => void;
  onResetFocus: () => void;
  soundscape: SoundscapeState;
  onToggleSoundscape: () => void;
  onSelectSoundscapePreset: (id: SoundscapePresetId) => void;
  onChangeSoundscapeLayer: (id: SoundscapeLayerId, value: number) => void;
  onChangeSoundscapeMaster: (value: number) => void;
  remaining: number;
  onSetSleep: (minutes: number) => void;
  time: string;
  mood: PetMood;
  happy: boolean;
  onPetClick: () => void;
  celebrateTick: number;
  gaze: GlobalGaze | null;
  bass: { current: number };
  getAnalyser: () => { context?: AudioContext; analyser?: AnalyserNode };
  onMedia: (action: string) => void;
  onSeekTime: (seconds: number) => void;
  onOpenFilePicker: () => void;
}

const BATTERY_PERCENT = 84;
const BATTERY_CHARGING = true;

function formatMs(sec: number): string {
  if (!Number.isFinite(sec) || sec < 0) return "–:––";
  const s = Math.max(0, Math.floor(sec));
  return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, "0")}`;
}

function dayLabelVi(): string {
  return new Date()
    .toLocaleDateString("vi-VN", {
      weekday: "long",
      day: "numeric",
      month: "long",
    })
    .replace(/,?\s*\d{4}$/, "");
}

function BatteryBadgeSvg({
  accent,
  percent = BATTERY_PERCENT,
  charging = BATTERY_CHARGING,
  scale = 1,
}: {
  accent: string;
  percent?: number;
  charging?: boolean;
  scale?: number;
}) {
  const tint = charging ? "#76f7be" : percent <= 15 ? "#ff868b" : accent;
  const fillW = (17 * percent) / 100;
  return (
    <svg
      width={Math.round(78 * scale)}
      height={Math.round(18 * scale)}
      viewBox="0 0 78 18"
      aria-label={`Pin ${percent}%${charging ? ", đang sạc" : ""}`}
    >
      <rect x="1" y="3" width="22" height="12" rx="3" fill="none" stroke={tint} strokeWidth="1.35" />
      <rect x="24" y="6.5" width="2" height="5" rx="1" fill={tint} />
      <rect x="3.5" y="5.4" width={fillW} height="7.2" rx="1.5" fill={tint} />
      {charging && (
        <path d="M34,3 L28,10 L31,10 L29,15 L36,7 L33,7 Z" fill={tint} />
      )}
      <text
        x={charging ? 39 : 31}
        y="14"
        fill="#f8fbff"
        fontSize="14.5"
        fontWeight="500"
        fontFamily="system-ui, sans-serif"
      >
        {percent}%
      </text>
    </svg>
  );
}

/** Exact Android IslandView.java karaoke highlight line */
function KaraokeLine({
  text,
  progress,
  accent,
  className = "",
}: {
  text: string;
  progress: number;
  accent: string;
  className?: string;
}) {
  const pct = Math.max(0, Math.min(100, progress * 100));
  return (
    <span
      className={"ai-karaoke " + className}
      style={{
        backgroundImage: `linear-gradient(90deg, #ffffff 0%, ${accent} ${Math.max(0, pct - 4).toFixed(1)}%, #ffffff ${pct.toFixed(1)}%, rgba(226, 232, 248, 0.56) ${(pct + 0.5).toFixed(1)}%, rgba(226, 232, 248, 0.56) 100%)`,
      }}
    >
      {text}
    </span>
  );
}

export function MobileIslandPreview({
  islandState,
  onChangeState,
  mobilePrefs,
  onChangeMobilePrefs,
  prefs,
  onSavePrefs,
  song,
  playbackTime,
  lyrics,
  lyricShift,
  onShiftLyrics,
  lyricsStatus,
  focus,
  onSelectFocusPreset,
  onToggleFocus,
  onResetFocus,
  soundscape,
  onToggleSoundscape,
  onSelectSoundscapePreset,
  onChangeSoundscapeLayer,
  onChangeSoundscapeMaster,
  remaining,
  onSetSleep,
  time,
  mood,
  happy,
  onPetClick,
  celebrateTick,
  gaze,
  bass,
  getAnalyser,
  onMedia,
  onSeekTime,
  onOpenFilePicker,
}: MobileIslandPreviewProps) {
  const [page, setPage] = useState<MobilePage>("music");
  const [browseIdx, setBrowseIdx] = useState<number | null>(null);
  const [settingsTab, setSettingsTab] = useState<SettingsTab>("style");
  const [chargeTick, setChargeTick] = useState(0);
  const ringRef = useRef<HTMLDivElement>(null);
  const vinylRef = useRef<HTMLDivElement>(null);
  const arcsRef = useRef<HTMLDivElement>(null);
  const haloRimRef = useRef<HTMLDivElement>(null);
  const playRingRef = useRef<HTMLSpanElement>(null);
  const upChevronRef = useRef<HTMLButtonElement>(null);
  const bottomEnergyRef = useRef(0);

  const theme = THEMES[prefs.theme] || THEMES[3];
  const { primary, secondary } = resolveFilterColors(
    mobilePrefs.filter,
    theme.accent,
  );
  const hasTrack = !!song.title;
  const duration = song.duration || 42;
  const lyricTime = playbackTime + lyricShift / 1000;
  const caption =
    lyricsStatus === "ready" && lyrics?.lines.length && song.playing
      ? currentCaption(lyrics, lyricTime)
      : null;

  const sungIdx = useMemo(() => {
    if (!lyrics?.lines.length) return -1;
    const found = lyrics.lines.findIndex(
      (line, i) =>
        lyricTime >= line.start - 0.15 &&
        (i === lyrics.lines.length - 1 ||
          lyricTime < lyrics.lines[i + 1].start - 0.15),
    );
    return found;
  }, [lyrics, lyricTime]);

  const activeIdx = Math.max(
    0,
    Math.min(
      Math.max(0, (lyrics?.lines.length ?? 1) - 1),
      browseIdx ?? Math.max(0, sungIdx),
    ),
  );

  const activeLineProgress = useMemo(() => {
    if (sungIdx < 0 || !lyrics?.lines[sungIdx]) return 0;
    const line = lyrics.lines[sungIdx];
    const span = Math.max(0.25, (line.end ?? line.start + 3) - line.start);
    return Math.max(0, Math.min(1, (lyricTime - line.start) / span));
  }, [lyrics, sungIdx, lyricTime]);

  const [screenW, setScreenW] = useState(314);
  const phoneScreenRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    const el = phoneScreenRef.current;
    if (!el) return;
    const sync = () => {
      const w = Math.round(el.getBoundingClientRect().width);
      if (w > 120) setScreenW(w);
    };
    sync();
    const ro = new ResizeObserver(sync);
    ro.observe(el);
    return () => ro.disconnect();
  }, []);

  const alpha = backingAlpha(mobilePrefs.transparency);
  const backingCss = `rgba(5, 8, 14, ${alpha.toFixed(3)})`;
  const design = getAndroidPageSize(page, hasTrack, mobilePrefs.reduced ? 0 : 46);
  const screenInnerW = Math.max(240, screenW - 12);
  const scale = Math.min(1, screenInnerW / design.width);
  const scaledHeight = Math.round(design.height * scale);
  const dateFull = useMemo(dayLabelVi, []);
  const speedScale = (mobilePrefs.speed / 100) * (prefs.motion / 100);

  // Critically damped music-reactive choreography (zero idle oscillator when paused)
  useEffect(() => {
    let rafId = 0;
    let smooth = 0;
    let vinylAngle = 0;
    let haloAngle = 0;
    let kickScale = { value: 1, velocity: 0 };
    let chevronLift = { value: 0, velocity: 0 };
    let rippleScale = { value: 1, velocity: 0 };
    let last = performance.now();

    const tick = (now: number) => {
      const dt = Math.min(0.05, Math.max(0.004, (now - last) / 1000));
      last = now;
      const live = song.playing && !mobilePrefs.reduced;
      const rawBass = live
        ? Math.max(0, Math.min(1, (bass.current || 0) * (mobilePrefs.strength / 100)))
        : 0;
      const target = live ? Math.max(0.08, rawBass) : 0;
      smooth += (target - smooth) * Math.min(1, dt * (target > smooth ? 28 : 8));

      // Velocity-modulated halo sweep angle — stops cleanly when paused
      const haloVel = computeHaloSpeedDeg(smooth, live, mobilePrefs.reduced);
      if (haloVel > 0) {
        haloAngle = (haloAngle + dt * haloVel) % 360;
      }
      if (haloRimRef.current) {
        haloRimRef.current.style.setProperty("--halo-angle", `${haloAngle.toFixed(1)}deg`);
        haloRimRef.current.style.opacity = live
          ? (0.48 + smooth * 0.48).toFixed(3)
          : "0.28";
      }

      // Vinyl rotation + subtle critically damped kick punch (max +3.2%)
      kickScale = springStep(kickScale, live ? 1 + smooth * 0.032 : 1, dt, 240, 26);
      if (live) {
        vinylAngle = (vinylAngle + dt * (24 + smooth * 14)) % 360;
      }
      if (vinylRef.current) {
        vinylRef.current.style.transform = `rotate(${vinylAngle.toFixed(1)}deg) scale(${kickScale.value.toFixed(4)})`;
      }

      // Twin SoundScene arcs breathing symmetrically with bass
      if (arcsRef.current) {
        arcsRef.current.style.opacity = live ? (0.34 + smooth * 0.62).toFixed(3) : "0.22";
        arcsRef.current.style.transform = `scale(${(1 + smooth * 0.055).toFixed(4)})`;
      }

      // Subtle hairline beat ripple ring around centered Play/Pause circle
      rippleScale = springStep(rippleScale, live ? 1 + smooth * 0.28 : 1, dt, 210, 24);
      if (playRingRef.current) {
        playRingRef.current.style.opacity = live ? Math.min(0.42, smooth * 0.5).toFixed(3) : "0";
        playRingRef.current.style.transform = `scale(${rippleScale.value.toFixed(4)})`;
      }

      // Camera punch-hole halo
      if (ringRef.current) {
        ringRef.current.style.opacity = live
          ? (0.36 + smooth * 0.62).toFixed(3)
          : "0.26";
        ringRef.current.style.transform = `scale(${(1 + smooth * 0.18).toFixed(3)})`;
      }

      // Upward handle chevron subtle vertical beat lift (strictly UP, max -4px)
      const upEnergy = live ? Math.max(smooth * 0.6, bottomEnergyRef.current) : 0;
      chevronLift = springStep(chevronLift, -upEnergy * 4.2, dt, 260, 26);
      if (upChevronRef.current) {
        upChevronRef.current.style.transform = `translate(-50%, ${chevronLift.value.toFixed(2)}px)`;
        upChevronRef.current.style.color = live && upEnergy > 0.25 ? primary : "";
      }

      const settled =
        Math.abs(kickScale.value - 1) < 0.001 &&
        Math.abs(chevronLift.value) < 0.05 &&
        smooth < 0.008;
      if (live || !settled) rafId = requestAnimationFrame(tick);
    };

    rafId = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(rafId);
  }, [song.playing, mobilePrefs.reduced, mobilePrefs.strength, primary, bass]);

  const openPage = (target: MobilePage) => {
    setPage(target);
    if (target !== "lyrics") setBrowseIdx(null);
    onChangeState("expanded");
  };

  const shiftLabel = `${lyricShift >= 0 ? "+" : ""}${(lyricShift / 1000).toFixed(1)}s`;
  const focusLabel = focus.running
    ? formatFocusCountdown(focus.remainingSec)
    : "Chưa bắt đầu";
  const focusProgress =
    focus.minutes > 0
      ? Math.max(0, Math.min(1, 1 - focus.remainingSec / (focus.minutes * 60)))
      : 0;

  // Render exact 460/484 coordinate-space Android IslandView panel
  const renderIslandCanvas = (customScale = scale, isMiniCard = false) => {
    const showLandscape =
      design.petSize > 0 && !(page === "music" && hasTrack) && mobilePrefs.transparency < 100;
    const isPlayerPage = page === "music" && hasTrack;

    return (
      <div
        className="ai-scale-box"
        style={{
          width: Math.round(design.width * customScale),
          height: Math.round(design.height * customScale),
        }}
      >
        <div
          className="ai-panel"
          data-testid={isMiniCard ? "mobile-settings-preview" : "mobile-island"}
          data-page={page}
          style={{
            width: design.width,
            height: design.height,
            borderRadius: design.radius,
            background: backingCss,
            transform: `scale(${customScale})`,
            transformOrigin: "top left",
            ["--ai-accent" as string]: theme.accent,
            ["--ai-primary" as string]: primary,
            ["--ai-secondary" as string]: secondary,
          }}
        >
          {/* Halo.border sweep-gradient rim rotated dynamically by audio energy */}
          {mobilePrefs.transparency < 100 && (
            <div
              ref={isMiniCard ? undefined : haloRimRef}
              className="ai-halo-rim"
              style={{
                borderRadius: design.radius,
                opacity: song.playing && !mobilePrefs.reduced ? 0.88 : 0.28,
              }}
              aria-hidden="true"
            />
          )}

          {/* Lyrics radial accent wash */}
          {page === "lyrics" && mobilePrefs.transparency < 100 && (
            <div
              className="ai-lyrics-wash"
              style={{
                background: `radial-gradient(295px circle at 245px 210px, ${theme.accent}33 0%, transparent 100%)`,
              }}
              aria-hidden="true"
            />
          )}

          {/* Exact NightSky.java feathered landscape on left */}
          {showLandscape && (
            <AndroidNightSky
              accent={theme.accent}
              ink={theme.ink}
              sky={theme.sky}
              horizon={theme.horizon}
              hillFar={theme.hillFar}
              hillMid={theme.hillMid}
              hillNear={theme.hillNear}
              stars={prefs.stars}
              height={design.height}
              transparency={mobilePrefs.transparency}
            />
          )}

          {/* Header (IslandView.header) */}
          <div className="ai-header">
            {page === "music" ? (
              <>
                {hasTrack && (
                  <span className="ai-head-clock tabular-nums">{time}</span>
                )}
                {mobilePrefs.showBattery && (
                  <div
                    className="ai-head-bat"
                    style={{ left: hasTrack ? 102 : 26 }}
                  >
                    <BatteryBadgeSvg accent={theme.accent} scale={0.96} />
                  </div>
                )}
                {hasTrack && (
                  <button
                    type="button"
                    className="ai-head-words"
                    onClick={() => openPage("lyrics")}
                    aria-label="Lời bài hát"
                  >
                    <AlignLeft size={21} color={theme.accent} />
                    <span>Lời</span>
                  </button>
                )}
              </>
            ) : (
              <>
                <button
                  type="button"
                  className="ai-head-icon ai-head-back"
                  aria-label={page === "focus" || page === "space" || page === "style" ? "Quay lại Tiện ích" : "Về đảo"}
                  onClick={() =>
                    openPage(
                      page === "focus" || page === "space" || page === "style"
                        ? "hub"
                        : "music",
                    )
                  }
                >
                  <ArrowLeft size={24} />
                </button>
                <span
                  className="ai-head-title"
                  style={{
                    width:
                      page === "style"
                        ? 130
                        : page === "space"
                          ? 196
                          : design.width - 210,
                  }}
                >
                  {page === "lyrics"
                    ? song.title
                    : page === "focus"
                      ? "Tập trung"
                      : page === "space"
                        ? "Không gian"
                        : page === "style"
                          ? "Giao diện"
                          : "Tiện ích"}
                </span>
              </>
            )}

            {(page === "music" || page === "lyrics") && (
              <button
                type="button"
                className="ai-head-icon ai-head-more"
                style={{ left: design.width - 130 }}
                aria-label="Tiện ích"
                onClick={() => openPage("hub")}
              >
                <MoreHorizontal size={24} />
              </button>
            )}

            <button
              type="button"
              className="ai-head-icon ai-head-up"
              style={{ left: design.width - 68 }}
              aria-label="Thu gọn về camera"
              onClick={() => onChangeState("dock")}
            >
              <ChevronUp size={24} />
            </button>
          </div>

          {/* ---------- PAGE: MUSIC (Player) ---------- */}
          {isPlayerPage && (
            <>
              {/* Vinyl disc cx=90, cy=141, r=73 + SoundScene.vinyl arcs */}
              <button
                type="button"
                className="ai-vinyl-hit"
                aria-label="Mở lời bài hát từ đĩa nhạc"
                onClick={() => openPage("lyrics")}
              >
                <div
                  ref={arcsRef}
                  className="ai-vinyl-arcs"
                  style={{ opacity: song.playing ? 0.75 : 0.22 }}
                  aria-hidden="true"
                >
                  <svg viewBox="0 0 160 160" width="160" height="160">
                    <path
                      d="M 12,48 A 76,76 0 0,0 12,112"
                      fill="none"
                      stroke={primary}
                      strokeWidth="2.2"
                      strokeLinecap="round"
                    />
                    <path
                      d="M 148,48 A 76,76 0 0,1 148,112"
                      fill="none"
                      stroke={secondary}
                      strokeWidth="2.2"
                      strokeLinecap="round"
                    />
                  </svg>
                </div>
                <div className="ai-vinyl-disc" ref={vinylRef}>
                  <svg viewBox="0 0 146 146" width="146" height="146" className="ai-vinyl-grooves">
                    <circle cx="73" cy="73" r="73" fill="#08090e" />
                    {[56, 59, 62, 65, 68, 71].map((r) => (
                      <circle
                        key={r}
                        cx="73"
                        cy="73"
                        r={r}
                        fill="none"
                        stroke="rgba(255,255,255,0.22)"
                        strokeWidth="0.7"
                      />
                    ))}
                    <path
                      d="M 73,9 A 64,64 0 0,1 100,15"
                      fill="none"
                      stroke="rgba(255,255,255,0.09)"
                      strokeWidth="15"
                    />
                    <path
                      d="M 73,137 A 64,64 0 0,1 46,131"
                      fill="none"
                      stroke="rgba(255,255,255,0.09)"
                      strokeWidth="15"
                    />
                  </svg>
                  <div className="ai-vinyl-art">
                    {song.artwork ? (
                      <img src={song.artwork} alt="" referrerPolicy="no-referrer" />
                    ) : (
                      <div className="ai-vinyl-sky-art">
                        <AndroidNightSky
                          accent={theme.accent}
                          ink={theme.ink}
                          sky={theme.sky}
                          horizon={theme.horizon}
                          hillFar={theme.hillFar}
                          hillMid={theme.hillMid}
                          hillNear={theme.hillNear}
                          stars={prefs.stars}
                          height={150}
                          transparency={0}
                        />
                      </div>
                    )}
                  </div>
                </div>
              </button>

              {/* Title, Artist, Active Karaoke Lyric */}
              <div className="ai-track-meta">
                <div className="ai-track-title">{song.title}</div>
                <div className="ai-track-artist">{song.artist}</div>
                <button
                  type="button"
                  className="ai-track-caption"
                  onClick={() => openPage("lyrics")}
                >
                  {caption ? (
                    <KaraokeLine
                      text={caption.line.text}
                      progress={activeLineProgress}
                      accent={theme.accent}
                    />
                  ) : (
                    <span style={{ color: theme.accent }}>
                      {lyrics?.lines[0]?.text || "Chạm để mở lời bài hát"}
                    </span>
                  )}
                </button>
              </div>

              {/* Wave 2D / WaterSurface directly across timeline */}
              {!mobilePrefs.reduced && (
                <div className="ai-wave-band" aria-hidden="true">
                  <MobileWaveCanvas
                    styleId={mobilePrefs.waveStyle}
                    primary={primary}
                    secondary={secondary}
                    playing={song.playing}
                    calm={mobilePrefs.reduced}
                    bass={bass}
                    getAnalyser={getAnalyser}
                    height={38}
                  />
                </div>
              )}

              {/* Timeline SeekBar */}
              <div
                className="ai-timeline-wrap"
                style={{ top: 210 + (mobilePrefs.reduced ? 0 : 46) }}
              >
                <input
                  type="range"
                  className="ai-timeline"
                  min={0}
                  max={Math.max(1, duration)}
                  step={0.1}
                  value={Math.min(duration, playbackTime)}
                  aria-label="Tua nhạc trên điện thoại"
                  onChange={(e) => onSeekTime(Number(e.target.value))}
                  style={{
                    backgroundSize: `${Math.min(100, (playbackTime / Math.max(1, duration)) * 100).toFixed(1)}% 4px, 100% 4px`,
                  }}
                />
                <div className="ai-time-labels tabular-nums">
                  <span>{formatMs(playbackTime)}</span>
                  <span>{formatMs(duration)}</span>
                </div>
              </div>

              {/* Centered Transport (Prev | Accent Circle Play/Pause | Next) */}
              <div
                className="ai-transport"
                style={{ top: 266 + (mobilePrefs.reduced ? 0 : 46) }}
              >
                <button
                  type="button"
                  className="ai-trans-skip"
                  aria-label="Bài trước"
                  onClick={() => onMedia("prev")}
                >
                  <SkipBack size={26} fill="currentColor" />
                </button>
                <div className="ai-trans-play-wrap">
                  <span
                    ref={playRingRef}
                    className="ai-trans-play-ring"
                    style={{ borderColor: theme.accent }}
                    aria-hidden="true"
                  />
                  <button
                    type="button"
                    className="ai-trans-play"
                    aria-label={song.playing ? "Tạm dừng" : "Phát nhạc"}
                    onClick={() => onMedia("play")}
                    style={{ background: theme.accent, color: "#10131b" }}
                  >
                    {song.playing ? (
                      <Pause size={26} fill="currentColor" />
                    ) : (
                      <Play size={26} fill="currentColor" />
                    )}
                  </button>
                </div>
                <button
                  type="button"
                  className="ai-trans-skip"
                  aria-label="Bài sau"
                  onClick={() => onMedia("next")}
                >
                  <SkipForward size={26} fill="currentColor" />
                </button>
              </div>
            </>
          )}

          {/* ---------- PAGE: MUSIC (Idle Clock) ---------- */}
          {page === "music" && !hasTrack && (
            <div className="ai-idle-panel">
              <button
                type="button"
                className="ai-idle-clock tabular-nums"
                onClick={() => onChangeState("dock")}
              >
                {time}
              </button>
              <div className="ai-idle-date">{dateFull}</div>
              <button
                type="button"
                className="ai-row-item ai-idle-row1"
                onClick={() => openPage("focus")}
              >
                <Clock size={24} color={theme.accent} />
                <span>{focus.running ? focusLabel : "Tập trung"}</span>
              </button>
              <button
                type="button"
                className="ai-row-item ai-idle-row2"
                onClick={() => openPage("space")}
              >
                <CloudRain size={24} color={theme.accent} />
                <span>Không gian</span>
              </button>
            </div>
          )}

          {/* ---------- PAGE: LYRICS (484 x 380) ---------- */}
          {page === "lyrics" && (
            <>
              <div className="ai-lyrics-status" style={{ color: theme.accent }}>
                {lyricsStatus === "ready"
                  ? "Đã đồng bộ · LRC"
                  : lyricsStatus === "loading"
                    ? "Đang tìm lời..."
                    : "Chưa có lời đồng bộ"}
              </div>
              <button
                type="button"
                className="ai-option-btn ai-lyrics-open-lrc"
                onClick={onOpenFilePicker}
              >
                Mở LRC
              </button>
              <div className="ai-rule" style={{ top: 105 }} />
              <div className="ai-lyrics-rows">
                {[0, 1, 2, 3, 4].map((row) => {
                  const idx = activeIdx + row - 2;
                  const line =
                    lyrics?.lines && idx >= 0 && idx < lyrics.lines.length
                      ? lyrics.lines[idx]
                      : null;
                  const isCenter = row === 2;
                  return (
                    <button
                      key={row}
                      type="button"
                      className={"ai-lyric-row" + (isCenter ? " center" : "")}
                      style={{
                        opacity: row === 0 || row === 4 ? 0.52 : isCenter ? 1 : 0.86,
                      }}
                      onClick={() => {
                        if (line) {
                          setBrowseIdx(null);
                          onSeekTime(line.start - lyricShift / 1000);
                        }
                      }}
                    >
                      {line ? (
                        isCenter && browseIdx === null && sungIdx === idx ? (
                          <KaraokeLine
                            text={line.text}
                            progress={activeLineProgress}
                            accent={theme.accent}
                          />
                        ) : (
                          line.text
                        )
                      ) : (
                        ""
                      )}
                    </button>
                  );
                })}
              </div>
              <div className="ai-rule" style={{ top: 315 }} />
              <div className="ai-lyrics-bar">
                <button
                  type="button"
                  className="ai-bar-icon"
                  aria-label="Câu trước"
                  onClick={() =>
                    setBrowseIdx(Math.max(0, activeIdx - 1))
                  }
                >
                  <ChevronUp size={24} />
                </button>
                <button
                  type="button"
                  className="ai-bar-icon"
                  aria-label="Câu sau"
                  onClick={() =>
                    setBrowseIdx(
                      Math.min(
                        Math.max(0, (lyrics?.lines.length ?? 1) - 1),
                        activeIdx + 1,
                      ),
                    )
                  }
                >
                  <ChevronDown size={24} />
                </button>
                <button
                  type="button"
                  className="ai-bar-follow"
                  style={{
                    color: browseIdx === null ? "#bfc5d9" : theme.accent,
                  }}
                  onClick={() => setBrowseIdx(null)}
                >
                  {browseIdx === null ? "Đang theo nhạc" : "Theo nhạc"}
                </button>
                <button
                  type="button"
                  className="ai-bar-nudge"
                  aria-label="Lời muộn hơn 100 ms"
                  onClick={() => onShiftLyrics(-100)}
                >
                  −
                </button>
                <button
                  type="button"
                  className="ai-bar-shift tabular-nums"
                  aria-label="Đặt lại độ lệch"
                  onClick={() => onShiftLyrics(-lyricShift)}
                >
                  {shiftLabel}
                </button>
                <button
                  type="button"
                  className="ai-bar-nudge"
                  aria-label="Lời sớm hơn 100 ms"
                  onClick={() => onShiftLyrics(100)}
                >
                  +
                </button>
                <button
                  type="button"
                  className="ai-bar-icon"
                  aria-label="Nạp LRC"
                  onClick={onOpenFilePicker}
                >
                  <Download size={22} />
                </button>
              </div>
            </>
          )}

          {/* ---------- PAGE: HUB (Tiện ích · 484 x 322) ---------- */}
          {page === "hub" && (
            <>
              <div className="ai-rule" style={{ top: 60 }} />
              <div className="ai-hub-grid">
                <button
                  type="button"
                  className="ai-row-item"
                  onClick={() => openPage("focus")}
                >
                  <Clock size={24} color={theme.accent} />
                  <span>Tập trung</span>
                </button>
                <button
                  type="button"
                  className="ai-row-item"
                  onClick={() => openPage("space")}
                >
                  <CloudRain size={24} color={theme.accent} />
                  <span>Không gian</span>
                </button>
                <button
                  type="button"
                  className="ai-row-item"
                  onClick={() => openPage("style")}
                >
                  <SlidersHorizontal size={24} color={theme.accent} />
                  <span>Giao diện</span>
                </button>
                <button
                  type="button"
                  className="ai-row-item"
                  onClick={() => onChangeState("mini")}
                >
                  <Camera size={24} color={theme.accent} />
                  <span>Thử mini</span>
                </button>
              </div>
              <div className="ai-rule" style={{ top: 218 }} />
              <div className="ai-hub-sleep">
                {remaining > 0 ? (
                  <>
                    <span className="ai-sleep-live tabular-nums">
                      Dừng sau &nbsp;{formatFocusCountdown(remaining)}
                    </span>
                    <button
                      type="button"
                      className="ai-option-btn selected"
                      style={{ color: theme.accent, width: 147 }}
                      onClick={() => onSetSleep(0)}
                    >
                      Hủy hẹn
                    </button>
                  </>
                ) : (
                  <>
                    <span className="ai-sleep-label">Hẹn dừng</span>
                    {[15, 30, 60].map((m) => (
                      <button
                        key={m}
                        type="button"
                        className="ai-option-btn"
                        style={{ width: 102 }}
                        onClick={() => onSetSleep(m)}
                      >
                        {m} phút
                      </button>
                    ))}
                  </>
                )}
              </div>
            </>
          )}

          {/* ---------- PAGE: FOCUS (460 x 284) ---------- */}
          {page === "focus" && (
            <div className="ai-focus-pane">
              <div
                className="ai-focus-clock tabular-nums"
                style={{ fontSize: focus.running ? 55 : 34 }}
              >
                {focusLabel}
              </div>
              <div className="ai-focus-bar">
                <div
                  className="ai-focus-fill"
                  style={{
                    width: `${(focusProgress * 100).toFixed(1)}%`,
                    background: theme.accent,
                  }}
                />
              </div>
              <div className="ai-focus-presets">
                {[15, 25, 45].map((m) => (
                  <button
                    key={m}
                    type="button"
                    className={
                      "ai-option-btn" +
                      (focus.minutes === m && focus.running ? " selected" : "")
                    }
                    style={{
                      color:
                        focus.minutes === m && focus.running
                          ? theme.accent
                          : "#f7f7ff",
                    }}
                    onClick={() => onSelectFocusPreset(m)}
                  >
                    {m} phút
                  </button>
                ))}
              </div>
              <div className="ai-focus-actions">
                <button
                  type="button"
                  className="ai-option-btn selected"
                  style={{ color: theme.accent }}
                  onClick={onToggleFocus}
                >
                  {focus.running ? "Tạm dừng" : "Bắt đầu"}
                </button>
                <button
                  type="button"
                  className="ai-head-icon"
                  aria-label="Đặt lại"
                  onClick={onResetFocus}
                >
                  <RotateCcw size={22} />
                </button>
                <button
                  type="button"
                  className="ai-option-btn"
                  onClick={() => openPage("space")}
                >
                  Không gian
                </button>
              </div>
            </div>
          )}

          {/* ---------- PAGE: SPACE (Không gian · 484 x 412) ---------- */}
          {page === "space" && (
            <>
              <button
                type="button"
                className={
                  "ai-option-btn ai-space-playbtn" +
                  (soundscape.playing ? " selected" : "")
                }
                style={{ color: soundscape.playing ? theme.accent : "#f7f7ff" }}
                onClick={onToggleSoundscape}
              >
                {soundscape.playing ? "Tạm dừng" : "Phát nền"}
              </button>
              <div className="ai-space-presets">
                {ANDROID_AMBIENT_PRESETS.map((p) => {
                  const presetId: SoundscapePresetId =
                    p.id === "rain"
                      ? "rainy-night"
                      : p.id === "fire"
                        ? "campfire"
                        : "midnight-pine";
                  const active =
                    soundscape.preset === presetId && soundscape.playing;
                  return (
                    <button
                      key={p.id}
                      type="button"
                      className={"ai-option-btn" + (active ? " selected" : "")}
                      style={{ color: active ? theme.accent : "#f7f7ff" }}
                      onClick={() => onSelectSoundscapePreset(presetId)}
                    >
                      {p.name}
                    </button>
                  );
                })}
              </div>
              <div className="ai-space-sliders">
                {(
                  [
                    { id: "rain", label: "Mưa đêm", val: soundscape.layers.rain },
                    { id: "fire", label: "Lửa trại", val: soundscape.layers.fire },
                    { id: "wind", label: "Gió rừng", val: soundscape.layers.wind },
                    { id: "brown", label: "Ồn nâu", val: soundscape.layers.brown },
                  ] as Array<{ id: SoundscapeLayerId; label: string; val: number }>
                ).map((item) => (
                  <div key={item.id} className="ai-slider-row">
                    <span className="ai-slider-name">{item.label}</span>
                    <input
                      type="range"
                      min={0}
                      max={100}
                      value={item.val}
                      onChange={(e) =>
                        onChangeSoundscapeLayer(item.id, Number(e.target.value))
                      }
                      style={{ accentColor: theme.accent }}
                    />
                    <span className="ai-slider-val tabular-nums">{item.val}%</span>
                  </div>
                ))}
                <div className="ai-slider-row master">
                  <span className="ai-slider-name" style={{ color: theme.accent, fontWeight: 600 }}>
                    Âm tổng
                  </span>
                  <input
                    type="range"
                    min={0}
                    max={100}
                    value={soundscape.master}
                    onChange={(e) =>
                      onChangeSoundscapeMaster(Number(e.target.value))
                    }
                    style={{ accentColor: theme.accent }}
                  />
                  <span className="ai-slider-val tabular-nums">{soundscape.master}%</span>
                </div>
              </div>
              <div className="ai-space-foot">
                <button
                  type="button"
                  className="ai-row-item"
                  onClick={() => openPage("hub")}
                >
                  <Clock size={22} color={theme.accent} />
                  <span>Hẹn dừng</span>
                </button>
                <button
                  type="button"
                  className="ai-option-btn"
                  onClick={() => openPage("focus")}
                >
                  Tập trung
                </button>
              </div>
            </>
          )}

          {/* ---------- PAGE: STYLE (Giao diện · 484 x 366) ---------- */}
          {page === "style" && (
            <>
              <button
                type="button"
                className={
                  "ai-option-btn ai-style-reduced" +
                  (mobilePrefs.reduced ? " selected" : "")
                }
                style={{ color: mobilePrefs.reduced ? theme.accent : "#f7f7ff" }}
                onClick={() =>
                  onChangeMobilePrefs({
                    ...mobilePrefs,
                    reduced: !mobilePrefs.reduced,
                  })
                }
              >
                Giảm chuyển động
              </button>
              <div className="ai-rule" style={{ top: 60 }} />
              <div className="ai-style-themes">
                {THEMES.map((t, idx) => (
                  <button
                    key={t.name}
                    type="button"
                    className={
                      "ai-option-btn" + (prefs.theme === idx ? " selected" : "")
                    }
                    style={{
                      color: t.accent,
                      ["--mark-color" as string]: t.accent,
                    }}
                    onClick={() => onSavePrefs({ ...prefs, theme: idx })}
                  >
                    {t.name}
                  </button>
                ))}
              </div>
              <div className="ai-style-filters">
                {SKY_FILTERS.map((f) => (
                  <button
                    key={f.id}
                    type="button"
                    className={
                      "ai-option-btn" +
                      (mobilePrefs.filter === f.id ? " selected" : "")
                    }
                    style={{
                      color: mobilePrefs.filter === f.id ? theme.accent : "#f7f7ff",
                    }}
                    onClick={() =>
                      onChangeMobilePrefs({ ...mobilePrefs, filter: f.id })
                    }
                  >
                    {f.name}
                  </button>
                ))}
              </div>
              <div className="ai-rule" style={{ top: 189 }} />
              <div className="ai-style-metric" style={{ top: 196 }}>
                <span className="ai-metric-label">Cường độ nhạc</span>
                <div className="ai-metric-opts">
                  {([50, 100, 150] as const).map((g) => (
                    <button
                      key={g}
                      type="button"
                      className={
                        "ai-option-btn" +
                        (mobilePrefs.strength === g ? " selected" : "")
                      }
                      style={{
                        color:
                          mobilePrefs.strength === g ? theme.accent : "#f7f7ff",
                      }}
                      onClick={() =>
                        onChangeMobilePrefs({ ...mobilePrefs, strength: g })
                      }
                    >
                      {g}%
                    </button>
                  ))}
                </div>
              </div>
              <div className="ai-style-metric" style={{ top: 249 }}>
                <span className="ai-metric-label">Tốc độ pet</span>
                <div className="ai-metric-opts">
                  {([75, 100, 125] as const).map((sp) => (
                    <button
                      key={sp}
                      type="button"
                      className={
                        "ai-option-btn" +
                        (mobilePrefs.speed === sp ? " selected" : "")
                      }
                      style={{
                        color:
                          mobilePrefs.speed === sp ? theme.accent : "#f7f7ff",
                      }}
                      onClick={() =>
                        onChangeMobilePrefs({ ...mobilePrefs, speed: sp })
                      }
                    >
                      {sp}%
                    </button>
                  ))}
                </div>
              </div>
              <div className="ai-style-toggles">
                <button
                  type="button"
                  className={"ai-option-btn" + (prefs.stars ? " selected" : "")}
                  style={{ color: prefs.stars ? theme.accent : "#f7f7ff" }}
                  onClick={() => onSavePrefs({ ...prefs, stars: !prefs.stars })}
                >
                  Sao
                </button>
                <button
                  type="button"
                  className={"ai-option-btn" + (prefs.pill ? " selected" : "")}
                  style={{ color: prefs.pill ? theme.accent : "#f7f7ff" }}
                  onClick={() => onSavePrefs({ ...prefs, pill: !prefs.pill })}
                >
                  Lời nổi
                </button>
                <button
                  type="button"
                  className={"ai-option-btn" + (prefs.dance ? " selected" : "")}
                  style={{ color: prefs.dance ? theme.accent : "#f7f7ff" }}
                  onClick={() => onSavePrefs({ ...prefs, dance: !prefs.dance })}
                >
                  Theo nhạc
                </button>
              </div>
            </>
          )}

          {/* Live Pet mascot positioned at exact IslandView coordinates */}
          {design.petSize > 0 && (
            <button
              type="button"
              className="ai-pet-slot"
              aria-label="Vuốt ve thú cưng"
              onClick={onPetClick}
              style={{
                left: design.petLeft,
                bottom: 0,
                width: design.petSize,
                height: design.petSize,
              }}
            >
              <Pet
                skin={prefs.skin}
                bass={bass}
                dance={prefs.dance && song.playing}
                speed={speedScale}
                open={true}
                happy={happy}
                calm={mobilePrefs.reduced || prefs.calm}
                mood={mood}
                gaze={gaze}
                celebrateTick={celebrateTick}
                accent={theme.accent}
              />
            </button>
          )}
        </div>
      </div>
    );
  };

  return (
    <div className="device-column mobile-column" data-testid="mobile-preview">
      <div
        className="phone-frame"
        role="region"
        aria-label="Xem trước Android Galaxy A56 5G"
      >
        <span className="phone-btn phone-btn-vol" aria-hidden="true" />
        <span className="phone-btn phone-btn-pwr" aria-hidden="true" />

        <div
          ref={phoneScreenRef}
          className="phone-screen"
          style={
            {
              "--mob-primary": primary,
              "--mob-secondary": secondary,
              "--mob-accent": theme.accent,
              "--mob-ink": theme.ink,
              "--mob-sky": theme.sky,
              "--mob-horizon": theme.horizon,
            } as React.CSSProperties
          }
        >
          {/* Real MainActivity.java Settings Screen (#0d111b) */}
          {islandState === "settings" ? (
            <div className="ma-root">
              <div className="phone-statusbar ma-status">
                <span className="phone-status-time tabular-nums">{time}</span>
                <span className="phone-status-icons" aria-hidden="true">
                  <Signal size={11} />
                  <Wifi size={11} />
                  <span className="phone-bat-pct">{BATTERY_PERCENT}%</span>
                  <BatteryCharging size={13} />
                </span>
              </div>

              <div className="ma-header">
                <div className="ma-brand">
                  <PawPrint size={20} color="#a5efdf" style={{ transform: "rotate(-12deg)" }} />
                  <span>PawIsland</span>
                </div>
                <button
                  type="button"
                  className="ma-toggle-btn"
                  onClick={() => onChangeState("expanded")}
                >
                  <Power size={13} />
                  <span>Mở đảo</span>
                </button>
              </div>

              <div className="ma-scroll">
                <div className="ma-preview-wrap">
                  {renderIslandCanvas(Math.min(0.64, (screenInnerW - 24) / design.width), true)}
                </div>

                <div className="ma-section-title">
                  {settingsTab === "position"
                    ? "Bám camera trước"
                    : settingsTab === "style"
                      ? "Giao diện"
                      : settingsTab === "media"
                        ? "Nhạc & lời"
                        : settingsTab === "effects"
                          ? "Wave 2D & viền sáng"
                          : "Pin điện thoại"}
                </div>

                <div className="ma-group">
                  {settingsTab === "style" && (
                    <>
                      <div className="ma-row">
                        <span>Skin nhân vật</span>
                        <div className="ma-seg">
                          <button
                            type="button"
                            className={prefs.skin === "shark" ? "active" : ""}
                            onClick={() => onSavePrefs({ ...prefs, skin: "shark" })}
                          >
                            Cá mập
                          </button>
                          <button
                            type="button"
                            className={prefs.skin === "layered" ? "active" : ""}
                            onClick={() => onSavePrefs({ ...prefs, skin: "layered" })}
                          >
                            Bông
                          </button>
                        </div>
                      </div>
                      <div className="ma-row-col">
                        <div className="ma-row-top">
                          <span>Độ trong suốt nền</span>
                          <span className="tabular-nums">{mobilePrefs.transparency}%</span>
                        </div>
                        <input
                          type="range"
                          min={0}
                          max={100}
                          value={mobilePrefs.transparency}
                          onChange={(e) =>
                            onChangeMobilePrefs({
                              ...mobilePrefs,
                              transparency: Number(e.target.value),
                            })
                          }
                        />
                      </div>
                      <div className="ma-row-col">
                        <div className="ma-row-top">
                          <span>Bộ lọc trời</span>
                        </div>
                        <div className="ma-seg ma-seg-full">
                          {SKY_FILTERS.map((f) => (
                            <button
                              key={f.id}
                              type="button"
                              className={mobilePrefs.filter === f.id ? "active" : ""}
                              onClick={() =>
                                onChangeMobilePrefs({ ...mobilePrefs, filter: f.id })
                              }
                            >
                              {f.name}
                            </button>
                          ))}
                        </div>
                      </div>
                    </>
                  )}

                  {settingsTab === "effects" && (
                    <>
                      <div className="ma-row-col">
                        <div className="ma-row-top">
                          <span>Bộ hiệu ứng (VFX)</span>
                        </div>
                        <div className="ma-seg ma-seg-full">
                          {VFX_PRESETS.map((p) => (
                            <button
                              key={p.id}
                              type="button"
                              className={mobilePrefs.vfxPreset === p.id ? "active" : ""}
                              onClick={() =>
                                onChangeMobilePrefs(applyVfxPreset(mobilePrefs, p.id))
                              }
                            >
                              {p.name}
                            </button>
                          ))}
                        </div>
                      </div>
                      <div className="ma-row-col">
                        <div className="ma-row-top">
                          <span>Kiểu Wave 2D</span>
                        </div>
                        <div className="ma-seg ma-seg-3">
                          {WAVE_STYLES.map((w) => (
                            <button
                              key={w.id}
                              type="button"
                              className={mobilePrefs.waveStyle === w.id ? "active" : ""}
                              onClick={() =>
                                onChangeMobilePrefs({ ...mobilePrefs, waveStyle: w.id })
                              }
                            >
                              {w.name}
                            </button>
                          ))}
                        </div>
                      </div>
                      <div className="ma-row">
                        <span>Viền sáng phản ứng nhạc</span>
                        <button
                          type="button"
                          className={"ma-switch" + (mobilePrefs.edgeGlow ? " on" : "")}
                          aria-pressed={mobilePrefs.edgeGlow}
                          onClick={() =>
                            onChangeMobilePrefs({
                              ...mobilePrefs,
                              edgeGlow: !mobilePrefs.edgeGlow,
                            })
                          }
                        >
                          {mobilePrefs.edgeGlow ? "Bật" : "Tắt"}
                        </button>
                      </div>
                      <div className="ma-row">
                        <span>Gợn bass ngang hai mép</span>
                        <button
                          type="button"
                          className={"ma-switch" + (mobilePrefs.edgeBands ? " on" : "")}
                          aria-pressed={mobilePrefs.edgeBands}
                          onClick={() =>
                            onChangeMobilePrefs({
                              ...mobilePrefs,
                              edgeBands: !mobilePrefs.edgeBands,
                            })
                          }
                        >
                          {mobilePrefs.edgeBands ? "Bật" : "Tắt"}
                        </button>
                      </div>
                      <div className="ma-row">
                        <span>Mảnh cắt Glitch / Shatter</span>
                        <button
                          type="button"
                          className={"ma-switch" + (mobilePrefs.edgeGlitch ? " on" : "")}
                          aria-pressed={mobilePrefs.edgeGlitch}
                          onClick={() =>
                            onChangeMobilePrefs({
                              ...mobilePrefs,
                              edgeGlitch: !mobilePrefs.edgeGlitch,
                            })
                          }
                        >
                          {mobilePrefs.edgeGlitch ? "Bật" : "Tắt"}
                        </button>
                      </div>
                      <div className="ma-row-col">
                        <div className="ma-row-top">
                          <span>Ngưỡng Glitch</span>
                          <span className="tabular-nums">{mobilePrefs.glitchThreshold}%</span>
                        </div>
                        <input
                          type="range"
                          min={45}
                          max={90}
                          value={mobilePrefs.glitchThreshold}
                          onChange={(e) =>
                            onChangeMobilePrefs({
                              ...mobilePrefs,
                              glitchThreshold: Number(e.target.value),
                            })
                          }
                        />
                      </div>
                      <div className="ma-row">
                        <span>Sóng nước đáy màn hình</span>
                        <button
                          type="button"
                          className={"ma-switch" + (mobilePrefs.bottomWater ? " on" : "")}
                          aria-pressed={mobilePrefs.bottomWater}
                          onClick={() =>
                            onChangeMobilePrefs({
                              ...mobilePrefs,
                              bottomWater: !mobilePrefs.bottomWater,
                            })
                          }
                        >
                          {mobilePrefs.bottomWater ? "Bật" : "Tắt"}
                        </button>
                      </div>
                      <div className="ma-row">
                        <span>Khúc xạ mặt nước</span>
                        <button
                          type="button"
                          className={"ma-switch" + (mobilePrefs.waterRefraction ? " on" : "")}
                          aria-pressed={mobilePrefs.waterRefraction}
                          onClick={() =>
                            onChangeMobilePrefs({
                              ...mobilePrefs,
                              waterRefraction: !mobilePrefs.waterRefraction,
                            })
                          }
                        >
                          {mobilePrefs.waterRefraction ? "Bật" : "Tắt"}
                        </button>
                      </div>
                      <div className="ma-row">
                        <span>Giọt nước bắn theo bass</span>
                        <button
                          type="button"
                          className={"ma-switch" + (mobilePrefs.waterDroplets ? " on" : "")}
                          aria-pressed={mobilePrefs.waterDroplets}
                          onClick={() =>
                            onChangeMobilePrefs({
                              ...mobilePrefs,
                              waterDroplets: !mobilePrefs.waterDroplets,
                            })
                          }
                        >
                          {mobilePrefs.waterDroplets ? "Bật" : "Tắt"}
                        </button>
                      </div>
                      <div className="ma-row-col">
                        <div className="ma-row-top">
                          <span>Cường độ sóng nước</span>
                          <span className="tabular-nums">{mobilePrefs.waterGain}%</span>
                        </div>
                        <input
                          type="range"
                          min={80}
                          max={220}
                          step={5}
                          value={mobilePrefs.waterGain}
                          onChange={(e) =>
                            onChangeMobilePrefs({
                              ...mobilePrefs,
                              waterGain: Number(e.target.value),
                            })
                          }
                        />
                      </div>
                      <div className="ma-row">
                        <span>Mũi tên lên theo nhịp (↑)</span>
                        <button
                          type="button"
                          className={"ma-switch" + (mobilePrefs.bottomChevrons ? " on" : "")}
                          aria-pressed={mobilePrefs.bottomChevrons}
                          onClick={() =>
                            onChangeMobilePrefs({
                              ...mobilePrefs,
                              bottomChevrons: !mobilePrefs.bottomChevrons,
                            })
                          }
                        >
                          {mobilePrefs.bottomChevrons ? "Bật" : "Tắt"}
                        </button>
                      </div>
                      <div className="ma-row">
                        <span>Hiệu ứng sạc pin</span>
                        <button
                          type="button"
                          className="ma-switch on"
                          onClick={() => setChargeTick((t) => t + 1)}
                        >
                          Thử nhịp sạc
                        </button>
                      </div>
                    </>
                  )}

                  {settingsTab === "position" && (
                    <>
                      <div className="ma-row">
                        <span>Galaxy A56 5G</span>
                        <button
                          type="button"
                          className="ma-switch on"
                          onClick={() => onChangeState("dock")}
                        >
                          Thử camera
                        </button>
                      </div>
                      <div className="ma-row">
                        <span>Xem dạng Mini</span>
                        <button
                          type="button"
                          className="ma-switch"
                          onClick={() => onChangeState("mini")}
                        >
                          Thử mini
                        </button>
                      </div>
                    </>
                  )}

                  {settingsTab === "media" && (
                    <>
                      <div className="ma-row">
                        <span>Lời nổi khi thu gọn</span>
                        <button
                          type="button"
                          className={"ma-switch" + (prefs.pill ? " on" : "")}
                          onClick={() => onSavePrefs({ ...prefs, pill: !prefs.pill })}
                        >
                          {prefs.pill ? "Bật" : "Tắt"}
                        </button>
                      </div>
                      <div className="ma-row">
                        <span>Nạp tệp LRC / nhạc</span>
                        <button type="button" className="ma-switch" onClick={onOpenFilePicker}>
                          Chọn tệp
                        </button>
                      </div>
                    </>
                  )}

                  {settingsTab === "device" && (
                    <>
                      <div className="ma-row">
                        <span>Pin hiện tại</span>
                        <span style={{ color: "#a5efdf", fontWeight: 600 }}>
                          {BATTERY_PERCENT}% · Đang sạc
                        </span>
                      </div>
                      <div className="ma-row">
                        <span>Phần trăm pin</span>
                        <button
                          type="button"
                          className={"ma-switch" + (mobilePrefs.showBattery ? " on" : "")}
                          onClick={() =>
                            onChangeMobilePrefs({
                              ...mobilePrefs,
                              showBattery: !mobilePrefs.showBattery,
                            })
                          }
                        >
                          {mobilePrefs.showBattery ? "Bật" : "Tắt"}
                        </button>
                      </div>
                      <div className="ma-row">
                        <span>Vòng pin quanh camera</span>
                        <button
                          type="button"
                          className={"ma-switch" + (mobilePrefs.chargeRing ? " on" : "")}
                          onClick={() =>
                            onChangeMobilePrefs({
                              ...mobilePrefs,
                              chargeRing: !mobilePrefs.chargeRing,
                            })
                          }
                        >
                          {mobilePrefs.chargeRing ? "Bật" : "Tắt"}
                        </button>
                      </div>
                    </>
                  )}
                </div>
              </div>

              {/* Exact MainActivity.java bottom 5-tab bar */}
              <nav className="ma-tabs" aria-label="Cài đặt PawIsland Android">
                {(
                  [
                    { id: "position", label: "Vị trí", Icon: Camera },
                    { id: "style", label: "Giao diện", Icon: Palette },
                    { id: "media", label: "Nhạc & lời", Icon: Music },
                    { id: "effects", label: "Hiệu ứng", Icon: Waves },
                    { id: "device", label: "Thiết bị", Icon: Smartphone },
                  ] as const
                ).map(({ id, label, Icon }) => (
                  <button
                    key={id}
                    type="button"
                    className={settingsTab === id ? "active" : ""}
                    onClick={() => setSettingsTab(id)}
                  >
                    <Icon size={18} />
                    <span>{label}</span>
                  </button>
                ))}
              </nav>
            </div>
          ) : (
            /* ---------- OVERLAY MODE (Camera / Mini / Expanded) ---------- */
            <>
              <div className="phone-wallpaper" aria-hidden="true">
                <div className="phone-wall-sky" />
                <div className="phone-wall-moon" />
                <svg viewBox="0 0 360 220" preserveAspectRatio="none" className="phone-wall-hills">
                  <path
                    d="M0,130 C75,85 155,155 240,105 C295,72 330,110 360,96 L360,220 L0,220 Z"
                    fill={theme.hillFar}
                    opacity="0.72"
                  />
                  <path
                    d="M0,152 C95,112 190,175 280,128 C318,108 345,134 360,124 L360,220 L0,220 Z"
                    fill={theme.hillMid}
                    opacity="0.88"
                  />
                  <path
                    d="M0,172 C85,150 185,192 275,158 C318,142 342,160 360,154 L360,220 L0,220 Z"
                    fill={theme.hillNear}
                  />
                </svg>
                <div
                  className="phone-wall-scrim"
                  style={{ opacity: islandState === "expanded" ? 0.25 : 0.05 }}
                />
              </div>

              <MobileEdgeLightCanvas
                enabled={mobilePrefs.edgeGlow}
                edgeGlitch={mobilePrefs.edgeGlitch}
                edgeBands={mobilePrefs.edgeBands}
                glitchThreshold={mobilePrefs.glitchThreshold}
                chargeTick={chargeTick}
                playing={song.playing}
                calm={mobilePrefs.reduced}
                primary={primary}
                secondary={secondary}
                strength={mobilePrefs.strength}
                bass={bass}
                getAnalyser={getAnalyser}
              />

              <div className="phone-statusbar">
                <span className="phone-status-time tabular-nums">{time}</span>
                <span className="phone-status-icons" aria-hidden="true">
                  <Signal size={11} />
                  <Wifi size={11} />
                  <span className="phone-bat-pct">{BATTERY_PERCENT}%</span>
                  <BatteryCharging size={13} />
                </span>
              </div>

              {/* Camera Punch-Hole Cutout + Halo.lens + BatteryBadge.ring */}
              <button
                type="button"
                className="phone-camera-hit"
                aria-label={
                  islandState === "dock"
                    ? "Mở đảo Mini"
                    : islandState === "mini"
                      ? "Mở rộng đảo"
                      : "Thu gọn về camera"
                }
                onClick={() =>
                  onChangeState(
                    islandState === "dock"
                      ? "mini"
                      : islandState === "mini"
                        ? "expanded"
                        : "dock",
                  )
                }
              >
                <span ref={ringRef} className="phone-camera-ring" />
                {mobilePrefs.chargeRing && (
                  <svg className="phone-charge-ring" viewBox="0 0 34 34" width="34" height="34" aria-hidden="true">
                    <circle cx="17" cy="17" r="15" fill="none" stroke="rgba(255,255,255,0.22)" strokeWidth="1.2" />
                    <circle
                      cx="17"
                      cy="17"
                      r="15"
                      fill="none"
                      stroke="#76f7be"
                      strokeWidth="1.4"
                      strokeDasharray={`${((BATTERY_PERCENT / 100) * 94.2).toFixed(1)} 94.2`}
                      transform="rotate(-90 17 17)"
                      strokeLinecap="round"
                    />
                  </svg>
                )}
                <span className="phone-camera-lens" />
              </button>

              {/* DOCK STATE (Exact Halo.lens wings + chevron handle + battery badge + caption pill) */}
              {islandState === "dock" && (
                <div className="ai-dock-stack" data-testid="mobile-island" data-state="dock">
                  <div className="ai-dock-wings" style={{ background: backingCss }}>
                    <div className="ai-dock-wing left">
                      <MobileWaveCanvas
                        styleId={mobilePrefs.waveStyle}
                        primary={primary}
                        secondary={secondary}
                        playing={song.playing}
                        calm={mobilePrefs.reduced}
                        bass={bass}
                        getAnalyser={getAnalyser}
                        height={14}
                      />
                    </div>
                    <span className="ai-dock-lens-gap" aria-hidden="true" />
                    <div className="ai-dock-wing right">
                      <MobileWaveCanvas
                        styleId={mobilePrefs.waveStyle}
                        primary={primary}
                        secondary={secondary}
                        playing={song.playing}
                        calm={mobilePrefs.reduced}
                        bass={bass}
                        getAnalyser={getAnalyser}
                        height={14}
                      />
                    </div>
                  </div>
                  <button
                    type="button"
                    className="ai-dock-handle"
                    style={{ background: backingCss }}
                    aria-label="Mở Mini"
                    onClick={() => onChangeState("mini")}
                  >
                    <ChevronDown size={13} color="#e5efff" />
                  </button>
                  {mobilePrefs.showBattery && (
                    <div className="ai-dock-bat-pill">
                      <span style={{ color: "#76f7be" }}>{BATTERY_PERCENT}%</span>
                      <span className="ai-dock-bat-bar">
                        <i style={{ width: `${BATTERY_PERCENT}%`, background: theme.accent }} />
                      </span>
                    </div>
                  )}
                </div>
              )}

              {/* MINI STATE (Exact IslandView.drawCamera capsule below lens) */}
              {islandState === "mini" && (
                <div className="ai-mini-stack" data-testid="mobile-island" data-state="mini">
                  <div className="ai-mini-pill" style={{ background: backingCss }}>
                    <div className="ai-halo-rim" style={{ borderRadius: 20, opacity: song.playing ? 0.9 : 0.42 }} aria-hidden="true" />
                    <button
                      type="button"
                      className="ai-mini-pet"
                      aria-label="Chạm mèo cáo"
                      onClick={onPetClick}
                    >
                      <Pet
                        skin={prefs.skin}
                        bass={bass}
                        dance={prefs.dance && song.playing}
                        speed={speedScale}
                        open={false}
                        happy={happy}
                        calm={mobilePrefs.reduced || prefs.calm}
                        mood={mood}
                        gaze={gaze}
                        celebrateTick={celebrateTick}
                        accent={theme.accent}
                      />
                    </button>

                    <div className="ai-mini-center">
                      {hasTrack ? (
                        <>
                          <button type="button" aria-label="Bài trước" onClick={() => onMedia("prev")}>
                            <SkipBack size={13} fill="currentColor" />
                          </button>
                          <button
                            type="button"
                            className="ai-mini-play"
                            style={{ background: `${theme.accent}33`, color: theme.accent }}
                            aria-label={song.playing ? "Tạm dừng" : "Phát"}
                            onClick={() => onMedia("play")}
                          >
                            {song.playing ? <Pause size={13} fill="currentColor" /> : <Play size={13} fill="currentColor" />}
                          </button>
                          <button type="button" aria-label="Bài sau" onClick={() => onMedia("next")}>
                            <SkipForward size={13} fill="currentColor" />
                          </button>
                        </>
                      ) : (
                        <span className="ai-mini-clock tabular-nums">{time}</span>
                      )}
                    </div>

                    {mobilePrefs.showBattery && (
                      <div className="ai-mini-bat">
                        <span style={{ color: "#76f7be" }}>{BATTERY_PERCENT}%</span>
                        <span className="ai-dock-bat-bar">
                          <i style={{ width: `${BATTERY_PERCENT}%`, background: theme.accent }} />
                        </span>
                      </div>
                    )}

                    <button
                      type="button"
                      className="ai-mini-expand"
                      aria-label="Mở rộng bảng điều khiển"
                      onClick={() => onChangeState("expanded")}
                    >
                      <ChevronDown size={14} color="#e5efff" />
                    </button>
                  </div>
                </div>
              )}

              {/* EXPANDED OVERLAY (Exact 460/484 IslandView.java coordinate canvas) */}
              <AnimatePresence initial={false} mode="wait">
                {islandState === "expanded" && (
                  <motion.div
                    key={`exp-${page}`}
                    className="ai-expanded-host"
                    style={{ height: scaledHeight }}
                    initial={{ opacity: 0, y: -10, scale: 0.965 }}
                    animate={{ opacity: 1, y: 0, scale: 1 }}
                    exit={{ opacity: 0, y: -8, scale: 0.97 }}
                    transition={{ duration: 0.22, ease: [0.16, 1, 0.3, 1] }}
                  >
                    {renderIslandCanvas(scale, false)}
                  </motion.div>
                )}
              </AnimatePresence>

              {/* Quiet lock clock when docked or mini */}
              {islandState !== "expanded" && (
                <div className="phone-lock-clock">
                  <div className="phone-big-time tabular-nums">{time}</div>
                  <div className="phone-big-date">{dateFull}</div>
                </div>
              )}

              {/* Bottom lyric line + WaterField + UPWARD triple ChevronRun (^) */}
              {islandState !== "expanded" && prefs.pill && caption && (
                <motion.button
                  key={caption.line.text}
                  type="button"
                  className="phone-bottom-lyric"
                  initial={{ opacity: 0, y: 6 }}
                  animate={{ opacity: 1, y: 0 }}
                  transition={{ duration: 0.22, ease: [0.16, 1, 0.3, 1] }}
                  onClick={() => openPage("lyrics")}
                >
                  <KaraokeLine
                    text={caption.line.text}
                    progress={activeLineProgress}
                    accent={theme.accent}
                  />
                </motion.button>
              )}

              <MobileBottomDockCanvas
                primary={primary}
                secondary={secondary}
                playing={song.playing}
                calm={mobilePrefs.reduced}
                showWater={mobilePrefs.bottomWater}
                showDroplets={mobilePrefs.waterDroplets}
                showRefraction={mobilePrefs.waterRefraction}
                showChevrons={mobilePrefs.bottomChevrons}
                waterGain={mobilePrefs.waterGain}
                strength={mobilePrefs.strength}
                bass={bass}
                getAnalyser={getAnalyser}
                onEnergy={(e) => {
                  bottomEnergyRef.current = e;
                }}
              />

              {/* Upward-pointing bottom chevron control (replaces right-pointing affordance) */}
              <button
                ref={upChevronRef}
                type="button"
                className="phone-up-chevron"
                aria-label={
                  islandState === "dock"
                    ? "Vuốt lên mở Mini"
                    : islandState === "mini"
                      ? "Vuốt lên mở rộng đảo"
                      : "Thu gọn đảo về camera"
                }
                onClick={() =>
                  onChangeState(
                    islandState === "dock"
                      ? "mini"
                      : islandState === "mini"
                        ? "expanded"
                        : "dock",
                  )
                }
              >
                <ChevronUp size={18} strokeWidth={2} />
              </button>
            </>
          )}

          {islandState === "settings" && (
            <MobileEdgeLightCanvas
              enabled={false}
              edgeGlitch={false}
              edgeBands={false}
              glitchThreshold={mobilePrefs.glitchThreshold}
              chargeTick={chargeTick}
              playing={false}
              calm={mobilePrefs.reduced}
              primary={primary}
              secondary={secondary}
              strength={mobilePrefs.strength}
              bass={bass}
              getAnalyser={getAnalyser}
            />
          )}

          <div className="phone-home-indicator" aria-hidden="true" />
        </div>
      </div>

      {/* Quick mode switcher below the phone bezel so the Android screen stays 100% pure 1:1 */}
      <div className="phone-state-switcher" role="group" aria-label="Chế độ Android">
        {(
          [
            { id: "dock", label: "Camera" },
            { id: "mini", label: "Mini" },
            { id: "expanded", label: "Mở rộng" },
            { id: "settings", label: "Cài đặt" },
          ] as const
        ).map((opt) => (
          <button
            key={opt.id}
            type="button"
            className={islandState === opt.id ? "active" : ""}
            onClick={() => onChangeState(opt.id)}
          >
            {opt.label}
          </button>
        ))}
      </div>

      <div className="device-caption">
        <span>Mobile</span>
        <span aria-hidden="true">·</span>
        <span>Android Galaxy A56 5G</span>
      </div>
    </div>
  );
}
