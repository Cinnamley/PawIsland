import React, { useState, useRef, useEffect, useCallback } from "react";
import { createRoot } from "react-dom/client";
import { AnimatePresence, motion, MotionConfig } from "motion/react";
import {
  Power,
  Settings2,
  LayoutGrid,
  MoonStar,
  Headphones,
  PawPrint,
  Pause,
  Play,
  ChevronDown,
  ChevronUp,
  ArrowLeft,
  FolderOpen,
  Timer,
  AlignLeft,
  Music,
  Activity,
  RotateCcw,
  CloudRain,
} from "lucide-react";
import { invoke, isTauri } from "@tauri-apps/api/core";
import { listen } from "@tauri-apps/api/event";
import { Pet, type GlobalGaze } from "./Pet";
import { Spectrum } from "./components/Spectrum";
import { MediaView, type MediaSnapshot } from "./components/MediaView";
import { LyricsView, type LyricsStatus } from "./components/LyricsView";
import { FocusView } from "./components/FocusView";
import { SettingsView, type MonitorOption } from "./components/SettingsView";
import { AiActivityView } from "./components/AiActivityView";
import { AiSourceIcon } from "./components/AiSourceIcon";
import { SanctuaryView } from "./components/SanctuaryView";
import { PreviewScene } from "./components/PreviewScene";
import { THEMES, readPrefs, writePrefs, type Prefs } from "./utils/prefs";
import { formatClock, resolvePetMood } from "./utils/petMood";
import {
  createFocusState,
  selectFocusPreset,
  toggleFocus,
  resetFocus,
  tickFocus,
  formatFocusCountdown,
} from "./utils/focusTimer";
import {
  AI_STATUS_LABELS,
  AI_STATUS_ORDER,
  type AiActivitySnapshot,
  type AiActivityStatus,
  type AiSourceId,
  type McaiBridgeState,
  areBothSourcesDisconnected,
  resolveCompactPresence,
} from "./utils/aiActivity";
import {
  type AiActivityProvider,
  createAiActivityProvider,
} from "./utils/aiActivityProvider";
import {
  type SoundscapeLayerId,
  type SoundscapePresetId,
  type SoundscapeState,
  applySoundscapePreset,
  computeSkyAtmosphere,
  getSoundscapeSummary,
  hasAudibleLayer,
  readSoundscapeState,
  setSoundscapeLayerVolume,
  setSoundscapeMaster,
  toggleSoundscapePlaying,
  writeSoundscapeState,
} from "./utils/soundscape";
import { AmbientSoundscapeEngine } from "./utils/ambientAudio";
import {
  type FocusTask,
  addFocusTask,
  clearCompletedFocusTasks,
  deleteFocusTask,
  getPinnedFocusTask,
  pinFocusTask,
  readFocusTasks,
  toggleFocusTask,
  writeFocusTasks,
} from "./utils/focusTasks";
import { isAudioFile, readAudioFileMeta } from "./utils/audioMeta";
import { fetchLrclibLyrics, type ParsedLyrics } from "./utils/lyrics";
import { WEB_PREVIEW_SAMPLE, loadSampleTrackMeta } from "./utils/sampleTrack";
import "./style.css";
import { Sky, Hub, useStats } from "./components/Hub";
import "./night.css";
import { useShelf, ShelfButton, ShelfView, DropHint } from "./components/Shelf";
import { LyricPill } from "./components/Captions";
import { currentCaption, timedLyrics, paperMoon } from "./utils/captions";

import { Record, Tide, useSleeveColor } from "./components/Record";
import { timing } from "./utils/verses";
import "./listening.css";
import "./cinema.css";
import "./ai-activity.css";
import "./sanctuary.css";

const native = isTauri();

const emptySong: MediaSnapshot = {
  title: "",
  artist: "",
  cpu: 0,
  ram: 0,
  playing: false,
  position: 0,
  duration: 0,
  artwork: undefined,
};

const player = new Audio();
player.preload = "metadata";
let audioContext: AudioContext | undefined;
let audioAnalyser: AnalyserNode | undefined;

function ensureWebAudioGraph() {
  if (!audioContext) {
    audioContext = new AudioContext();
    audioAnalyser = audioContext.createAnalyser();
    audioAnalyser.fftSize = 2048;
    audioAnalyser.smoothingTimeConstant = 0.53;
    audioAnalyser.minDecibels = -78;
    audioAnalyser.maxDecibels = -12;
    audioContext
      .createMediaElementSource(player)
      .connect(audioAnalyser)
      .connect(audioContext.destination);
  }
  void audioContext.resume();
}

type PanelView =
  | "files"
  | "hub"
  | "media"
  | "lyrics"
  | "focus"
  | "sanctuary"
  | "ai"
  | "studio";

function App() {
  const [open, expand] = useState(!native);
  const [view, setView] = useState<PanelView>(native ? "media" : "lyrics");
  const [prefs, setPrefs] = useState<Prefs>(readPrefs);
  const aiProviderRef = useRef<AiActivityProvider | null>(null);
  if (!aiProviderRef.current) {
    aiProviderRef.current = createAiActivityProvider(prefs.aiPinnedSource);
  }
  const [aiSnapshot, setAiSnapshot] = useState<AiActivitySnapshot>(() =>
    aiProviderRef.current!.getSnapshot(),
  );
  const [mcai, setMcai] = useState<McaiBridgeState>(() =>
    aiProviderRef.current!.getMcaiState(),
  );
  const [showSimDock, setShowSimDock] = useState(false);
  const [soundscape, setSoundscape] = useState<SoundscapeState>(
    readSoundscapeState,
  );
  const ambientEngineRef = useRef<AmbientSoundscapeEngine | null>(null);
  if (!ambientEngineRef.current) {
    ambientEngineRef.current = new AmbientSoundscapeEngine();
  }
  const [focusTasks, setFocusTasks] = useState<FocusTask[]>(readFocusTasks);
  const prevFocusRunningRef = useRef(false);
  const [time, setTime] = useState(formatClock);
  const [happy, setHappy] = useState(false);
  const [celebrateTick, setCelebrateTick] = useState(0);
  const [song, setSong] = useState<MediaSnapshot>(() =>
    native
      ? emptySong
      : {
          ...emptySong,
          title: WEB_PREVIEW_SAMPLE.title,
          artist: WEB_PREVIEW_SAMPLE.artist,
          duration: WEB_PREVIEW_SAMPLE.duration,
        },
  );
  const [files, setFiles] = useState<File[]>([]);
  const [index, setIndex] = useState(0);
  const [usingSample, setUsingSample] = useState(!native);
  const [muted, setMuted] = useState(false);
  const [dragging, setDragging] = useState(false);
  const [idleMs, setIdleMs] = useState(0);
  const [gaze, setGaze] = useState<GlobalGaze | null>(null);
  const [monitors, setMonitors] = useState<MonitorOption[]>([]);
  const [autostart, setAutostart] = useState(false);
  const [focus, setFocus] = useState(() =>
    createFocusState(readPrefs().focusMinutes),
  );

  // LRCLIB synced lyrics state
  const [lyrics, setLyrics] = useState<ParsedLyrics | null>(null);
  const [lyricsStatus, setLyricsStatus] = useState<LyricsStatus>("idle");
  const [lyricsRetry, setLyricsRetry] = useState(0);
  const [playbackTime, setPlaybackTime] = useState(0);

  const wheelTime = useRef(0);
  const bass = useRef(0);
  const series = useStats(song.cpu, song.ram, native);
  const [sleepEnd, setEnd] = useState(0);
  const [remaining, setRemaining] = useState(0);
  const [sleepStatus, setStatus] = useState("");
  const [notice, notify] = useState("");
  const [peek, showPeek] = useState(false);
  const [hovered, hover] = useState(false);
  const prevSong = useRef("");
  const noticeTimer = useRef(0);
  const flash = useCallback((msg: string) => {
    clearTimeout(noticeTimer.current);
    notify(msg);
    noticeTimer.current = window.setTimeout(() => notify(""), 2400);
  }, []);
  const revealShelf = useCallback(() => {
    expand(true);
    setView("files");
  }, []);
  const shelf = useShelf(native, revealShelf, flash);
  const toggleShelf = () => {
    if (open && view === "files") setView("media");
    else revealShelf();
  };
  function setSleep(m: number) {
    setEnd(m ? Date.now() + m * 60000 : 0);
    setRemaining(m * 60);
    setStatus("");
    flash(m ? "Dừng sau " + m + " phút" : "Đã hủy hẹn giờ");
  }
  useEffect(() => {
    if (!sleepEnd) return;
    const id = window.setInterval(() => {
      const seconds = Math.max(0, Math.ceil((sleepEnd - Date.now()) / 1000));
      setRemaining(seconds);
      if (seconds > 0) return;
      clearInterval(id);
      setEnd(0);
      function done(ok: boolean) {
        const msg = ok ? "Đã hết giờ" : "Không thể dừng";
        setStatus(msg);
        flash(msg);
      }
      if (native)
        void invoke<boolean>("pause_current")
          .then(done)
          .catch(() => done(false));
      else {
        player.pause();
        done(true);
      }
    }, 400);
    return () => clearInterval(id);
  }, [sleepEnd, flash]);
  useEffect(() => {
    const key = song.title + "\0" + song.artist;
    if (!song.title || !song.playing || key === prevSong.current) return;
    prevSong.current = key;
    if (!open && prefs.peek) showPeek(true);
  }, [song.title, song.artist, song.playing, open, prefs.peek]);
  useEffect(() => {
    if (open || !prefs.peek) {
      showPeek(false);
      return;
    }
    if (!peek) return;
    const id = setTimeout(() => showPeek(false), 3500);
    return () => clearTimeout(id);
  }, [open, peek, prefs.peek, song.title]);
  useEffect(() => {
    if (!open || hovered || shelf.busy || shelf.incoming || !prefs.fold) return;
    const id = setTimeout(() => expand(false), 4000);
    return () => clearTimeout(id);
  }, [open, hovered, prefs.fold, view, shelf.busy, shelf.incoming]);
  const mainRef = useRef<HTMLElement>(null);
  const happyTimer = useRef(0);
  const inputRef = useRef<HTMLInputElement>(null);
  const lastActivityRef = useRef(Date.now());
  const dragDepthRef = useRef(0);
  const playIdRef = useRef(0);
  const objectUrlRef = useRef<string | null>(null);
  const pendingSeek = useRef({ until: 0, key: "" });
  const nativeAnchorRef = useRef<{ pos: number; at: number }>({
    pos: 0,
    at: performance.now(),
  });

  const theme = THEMES[prefs.theme] || THEMES[3];
  const speed = prefs.motion / 100;

  const getAnalyser = useCallback(
    () => ({ context: audioContext, analyser: audioAnalyser }),
    [],
  );

  const triggerHappy = useCallback((durationMs = 1300) => {
    setHappy(true);
    clearTimeout(happyTimer.current);
    happyTimer.current = window.setTimeout(() => setHappy(false), durationMs);
  }, []);

  const savePrefs = useCallback((next: Prefs) => {
    setPrefs(next);
    writePrefs(next);
  }, []);

  useEffect(() => {
    const provider = aiProviderRef.current;
    if (!provider) return;
    const unsubSnap = provider.subscribe(setAiSnapshot);
    const unsubMcai = provider.subscribeMcai(setMcai);
    return () => {
      unsubSnap();
      unsubMcai();
    };
  }, []);

  useEffect(() => {
    return () => {
      aiProviderRef.current?.dispose();
    };
  }, []);

  const handlePinAiSource = useCallback(
    (sourceId: AiSourceId) => {
      aiProviderRef.current?.setPinnedSource(sourceId);
      setPrefs((prev) => {
        if (prev.aiPinnedSource === sourceId) return prev;
        const next = { ...prev, aiPinnedSource: sourceId };
        writePrefs(next);
        return next;
      });
    },
    [],
  );

  const handleToggleAiEnabled = useCallback(
    (enabled: boolean) => {
      setPrefs((prev) => {
        const next = { ...prev, aiActivityEnabled: enabled };
        writePrefs(next);
        return next;
      });
      if (!enabled) {
        aiProviderRef.current?.disconnectMcai();
        setShowSimDock(false);
        setView((v) => (v === "ai" ? "media" : v));
      }
    },
    [],
  );

  const handleToggleAiShowProject = useCallback((show: boolean) => {
    setPrefs((prev) => {
      const next = { ...prev, aiShowProject: show };
      writePrefs(next);
      return next;
    });
  }, []);

  const handleToggleAiAutoFollow = useCallback((autoFollow: boolean) => {
    setPrefs((prev) => {
      const next = { ...prev, aiAutoFollow: autoFollow };
      writePrefs(next);
      return next;
    });
  }, []);

  const handleClearAiEvents = useCallback(() => {
    aiProviderRef.current?.clearEvents();
  }, []);

  const handleToggleMcai = useCallback(
    (enabled: boolean) => {
      if (!prefs.aiActivityEnabled && enabled) return;
      aiProviderRef.current?.setMcaiEnabled(enabled);
    },
    [prefs.aiActivityEnabled],
  );

  const handleDisconnectMcai = useCallback(() => {
    aiProviderRef.current?.disconnectMcai();
    flash("Đã ngắt kết nối MCAI");
  }, [flash]);

  useEffect(() => {
    ambientEngineRef.current?.sync(soundscape);
    writeSoundscapeState(soundscape);
  }, [soundscape]);

  useEffect(() => {
    return () => {
      ambientEngineRef.current?.dispose();
    };
  }, []);

  const handleToggleSoundscape = useCallback(() => {
    setSoundscape((prev) => toggleSoundscapePlaying(prev));
  }, []);

  const handleSelectSoundscapePreset = useCallback(
    (presetId: SoundscapePresetId) => {
      setSoundscape((prev) => applySoundscapePreset(prev, presetId, true));
    },
    [],
  );

  const handleChangeSoundscapeLayer = useCallback(
    (layerId: SoundscapeLayerId, value: number) => {
      setSoundscape((prev) => setSoundscapeLayerVolume(prev, layerId, value));
    },
    [],
  );

  const handleChangeSoundscapeMaster = useCallback((value: number) => {
    setSoundscape((prev) => setSoundscapeMaster(prev, value));
  }, []);

  const handleToggleSoundscapeSync = useCallback((enabled: boolean) => {
    setSoundscape((prev) => ({ ...prev, syncWithFocus: enabled }));
  }, []);

  const updateFocusTasks = useCallback(
    (updater: (prev: FocusTask[]) => FocusTask[]) => {
      setFocusTasks((prev) => {
        const next = updater(prev);
        writeFocusTasks(next);
        return next;
      });
    },
    [],
  );

  const handleAddFocusTask = useCallback(
    (text: string) => {
      updateFocusTasks((prev) => addFocusTask(prev, text).tasks);
    },
    [updateFocusTasks],
  );

  const handleToggleFocusTask = useCallback(
    (id: string) => {
      let completedNow = false;
      updateFocusTasks((prev) => {
        const res = toggleFocusTask(prev, id);
        completedNow = res.completedNow;
        return res.tasks;
      });
      if (completedNow) {
        triggerHappy(1200);
      }
    },
    [updateFocusTasks, triggerHappy],
  );

  const handlePinFocusTask = useCallback(
    (id: string) => {
      updateFocusTasks((prev) => pinFocusTask(prev, id));
    },
    [updateFocusTasks],
  );

  const handleDeleteFocusTask = useCallback(
    (id: string) => {
      updateFocusTasks((prev) => deleteFocusTask(prev, id));
    },
    [updateFocusTasks],
  );

  const handleClearDoneTasks = useCallback(() => {
    updateFocusTasks(clearCompletedFocusTasks);
  }, [updateFocusTasks]);

  // Load embedded metadata & cover art for the web-preview sample track (strictly !native)
  useEffect(() => {
    if (native) return;
    let active = true;
    void loadSampleTrackMeta().then((meta) => {
      if (!active) return;
      setSong((prev) => {
        if (prev.title !== WEB_PREVIEW_SAMPLE.title) return prev;
        return {
          ...prev,
          title: meta.title,
          artist: meta.artist,
          artwork: meta.artwork,
        };
      });
    });
    return () => {
      active = false;
    };
  }, []);

  // Subtle pointer parallax for web-preview twilight hills (zero React re-renders)
  useEffect(() => {
    if (native) return;
    const onMove = (e: PointerEvent) => {
      const el = mainRef.current;
      if (!el) return;
      const nx = (e.clientX / Math.max(1, window.innerWidth) - 0.5) * 2;
      const ny = (e.clientY / Math.max(1, window.innerHeight) - 0.5) * 2;
      el.style.setProperty("--px", nx.toFixed(3));
      el.style.setProperty("--py", ny.toFixed(3));
    };
    const onReset = () => {
      const el = mainRef.current;
      if (!el) return;
      el.style.setProperty("--px", "0");
      el.style.setProperty("--py", "0");
    };
    window.addEventListener("pointermove", onMove, { passive: true });
    document.documentElement.addEventListener("pointerleave", onReset);
    return () => {
      window.removeEventListener("pointermove", onMove);
      document.documentElement.removeEventListener("pointerleave", onReset);
    };
  }, []);

  // Track user activity to support sleepy idle mood gently
  useEffect(() => {
    const bump = () => {
      lastActivityRef.current = Date.now();
      setIdleMs(0);
    };
    window.addEventListener("pointerdown", bump);
    window.addEventListener("keydown", bump);
    return () => {
      window.removeEventListener("pointerdown", bump);
      window.removeEventListener("keydown", bump);
    };
  }, []);

  // Poll clock, idle time, and native Windows system snapshot
  useEffect(() => {
    function refresh() {
      setTime(formatClock());
      setIdleMs(Date.now() - lastActivityRef.current);
      if (native) {
        invoke<MediaSnapshot>("snapshot")
          .then((snap) => {
            const now = performance.now();
            const pending = pendingSeek.current;
            if (
              now < pending.until &&
              pending.key === snap.title + "\0" + snap.artist
            )
              return;
            const age = snap.sampled
              ? Math.max(0, Date.now() / 1000 - snap.sampled)
              : 0;
            const pos = Math.min(
              snap.duration,
              snap.position + (snap.playing ? age * (snap.rate || 1) : 0),
            );
            nativeAnchorRef.current = { pos, at: now };
            setSong({ ...snap, position: pos });
            setPlaybackTime(pos);
          })
          .catch(() => {});
      }
    }
    refresh();
    const id = window.setInterval(refresh, native ? 500 : 1300);

    function onKey(e: KeyboardEvent) {
      if (e.defaultPrevented || e.isComposing) return;
      if (e.key === "Escape") expand(false);
    }
    window.addEventListener("keydown", onKey);
    return () => {
      clearInterval(id);
      window.removeEventListener("keydown", onKey);
    };
  }, []);

  const [pillWidth, measurePill] = useState(0);
  const [custom, setCustom] = useState<{
    track: string;
    lyrics: ParsedLyrics;
  } | null>(null);
  const [lyricShift, setShift] = useState(0);
  const trackId = JSON.stringify([song.title, song.artist]);
  function shift(value: number) {
    setShift(value);
    timing(trackId, value);
  }
  useEffect(() => {
    setShift(timing(trackId));
    setCustom((old) => (old?.track === trackId ? old : null));
  }, [trackId]);
  // Fetch synced lyrics from LRCLIB whenever the active track changes
  const trackTitle = song.title.trim();
  const trackArtist = song.artist.trim();
  const roundedDuration =
    Number.isFinite(song.duration) && song.duration > 10
      ? Math.round(song.duration)
      : 0;

  useEffect(() => {
    if (custom?.track === trackId) {
      setLyrics(custom.lyrics);
      setLyricsStatus("ready");
      return;
    }
    if (!native && usingSample) {
      setLyrics(timedLyrics(paperMoon, 42));
      setLyricsStatus("ready");
      return;
    }
    if (!trackTitle) {
      setLyrics(null);
      setLyricsStatus("idle");
      return;
    }

    const controller = new AbortController();
    setLyrics(null);
    setLyricsStatus("loading");

    fetchLrclibLyrics({
      title: trackTitle,
      artist: trackArtist,
      duration: roundedDuration || undefined,
      signal: controller.signal,
    })
      .then((result) => {
        if (controller.signal.aborted) return;
        setLyrics(result);
        setLyricsStatus(result ? "ready" : "not_found");
      })
      .catch((err: unknown) => {
        if ((err as Error)?.name === "AbortError" || controller.signal.aborted)
          return;
        setLyrics(null);
        setLyricsStatus("error");
      });

    return () => {
      controller.abort();
    };
  }, [
    trackTitle,
    trackArtist,
    roundedDuration,
    lyricsRetry,
    usingSample,
    custom,
    trackId,
  ]);

  const showTimed =
    !open && prefs.pill && lyricsStatus === "ready" && !!lyrics?.lines.length;
  // Keep interpolation running while the compact lyric capsule is visible.
  useEffect(() => {
    if (
      !song.playing ||
      (native && !song.duration) ||
      (!showTimed && !(open && (view === "lyrics" || view === "media")))
    ) {
      setPlaybackTime(song.position || 0);
      return;
    }

    let rafId = 0;
    let lastFrame = 0;
    const step = (now: number) => {
      if (view !== "lyrics" && now - lastFrame < (showTimed ? 30 : 45)) {
        rafId = requestAnimationFrame(step);
        return;
      }
      lastFrame = now;
      if (native) {
        const elapsed = (performance.now() - nativeAnchorRef.current.at) / 1000;
        const estimated =
          nativeAnchorRef.current.pos + Math.max(0, elapsed) * (song.rate || 1);
        setPlaybackTime(
          song.duration > 0 ? Math.min(song.duration, estimated) : estimated,
        );
      } else {
        setPlaybackTime(
          Number.isFinite(player.currentTime) ? player.currentTime : 0,
        );
      }
      rafId = requestAnimationFrame(step);
    };
    rafId = requestAnimationFrame(step);
    return () => cancelAnimationFrame(rafId);
  }, [
    showTimed,
    open,
    view,
    song.playing,
    song.position,
    song.duration,
    song.rate,
  ]);

  // Use a deadline so a throttled window never loses focus minutes.
  useEffect(() => {
    if (!focus.running) return;
    let last = Date.now();
    const id = setInterval(() => {
      const delta = Math.floor((Date.now() - last) / 1000);
      if (delta <= 0) return;
      last += delta * 1000;
      setFocus((old) => tickFocus(old, delta).state);
    }, 250);
    return () => clearInterval(id);
  }, [focus.running, focus.minutes]);
  useEffect(() => {
    if (focus.completed) {
      setCelebrateTick((n) => n + 1);
      triggerHappy(2600);
      flash("Xong phiên rồi!");
    }
  }, [focus.completed, triggerHappy, flash]);

  useEffect(() => {
    const wasRunning = prevFocusRunningRef.current;
    prevFocusRunningRef.current = focus.running;
    if (wasRunning === focus.running) return;
    setSoundscape((prev) => {
      if (!prev.syncWithFocus) return prev;
      if (focus.running && !prev.playing) {
        return toggleSoundscapePlaying(prev);
      }
      if (!focus.running && prev.playing) {
        return { ...prev, playing: false };
      }
      return prev;
    });
  }, [focus.running]);

  // Collapse resets sub-view back to media so opening feels predictable
  useEffect(() => {
    if (!open) setView("media");
  }, [open]);

  // Compute exact island dimensions and sync with Rust click-through hit-tester
  const showCompactTimer = !open && focus.running;
  const [hoverTrack, setHoverTrack] = useState(false);
  useEffect(() => {
    if (open || !hovered || !prefs.peek || !song.title) {
      setHoverTrack(false);
      return;
    }
    const id = window.setTimeout(() => setHoverTrack(true), 360);
    return () => window.clearTimeout(id);
  }, [open, hovered, prefs.peek, song.title]);
  const previewTrack =
    !open &&
    !!song.title &&
    !notice &&
    (peek || (hoverTrack && !showCompactTimer && !remaining));
  const miniNotice = !open && !!notice;
  const compactAi = resolveCompactPresence(
    aiSnapshot,
    prefs.aiActivityEnabled,
    prefs.aiAutoFollow,
  );
  const showCompactAi = !open && !!compactAi && !previewTrack && !miniNotice;
  const ambientActive = soundscape.playing && hasAudibleLayer(soundscape);
  const showCompactAmbient =
    !open && ambientActive && !previewTrack && !miniNotice;
  const skyAtmosphere = computeSkyAtmosphere(soundscape);
  const pinnedFocusTask = getPinnedFocusTask(focusTasks);
  const petAiStatus =
    prefs.aiActivityEnabled && !areBothSourcesDisconnected(aiSnapshot)
      ? !open && compactAi
        ? compactAi.status
        : aiSnapshot.sources[aiSnapshot.pinnedSource].status
      : null;
  const listening = open && view === "media" && !!song.title;
  const cinema = open && view === "lyrics";
  const collapsedBaseWidth = previewTrack
    ? 360
    : miniNotice
      ? 302
      : showCompactAi
        ? compactAi.otherActive
          ? showCompactTimer || remaining
            ? 454
            : 408
          : showCompactTimer || remaining
            ? 444
            : 392
        : showCompactTimer || remaining
          ? 312
          : 256;
  const islandWidth = open
    ? cinema || view === "ai" || view === "sanctuary"
      ? 484
      : 460
    : Math.min(
        500,
        collapsedBaseWidth +
          (showCompactAmbient ? 28 : 0) +
          (native ? 38 : 0),
      );
  const lyricTime = playbackTime + lyricShift / 1000;
  const caption =
    showTimed && song.playing ? currentCaption(lyrics, lyricTime) : null;
  const hitWidth = caption ? pillWidth : 0;
  const islandHeight = open
    ? cinema
      ? 332
      : view === "ai" || view === "sanctuary"
        ? 324
        : view === "files"
          ? 308
          : 266
    : 46;
  const docked = true;
  const islandRadius = open ? 26 : 16;

  useEffect(() => {
    if (native) {
      const node = mainRef.current?.querySelector("section");
      if (!node) return;
      const sync = () => {
        const rect = node.getBoundingClientRect();
        const { width, height } = rect;
        // Snap the painted edges without resizing the observed layout.
        const dpr = window.devicePixelRatio;
        const offset = (v: number) => Math.round(v * dpr) / dpr - v;
        node.style.setProperty(
          "--panel-inset",
          `0 ${-offset(rect.right)}px ${-offset(rect.bottom)}px ${offset(rect.left)}px`,
        );
        void invoke("set_layout", {
          width,
          height,
          radius: islandRadius,
          pillWidth: hitWidth,
          docked,
        }).catch(() => {});
      };
      const resize = new ResizeObserver(sync);
      resize.observe(node);
      sync();
      return () => resize.disconnect();
    }
  }, [islandWidth, islandHeight, islandRadius, hitWidth, docked]);

  // Sync Windows desktop features
  useEffect(() => {
    if (!native) return;
    void invoke("set_hide_fullscreen", { enabled: prefs.hideFullscreen }).catch(
      () => {},
    );
  }, [prefs.hideFullscreen]);

  useEffect(() => {
    if (!native) return;

    invoke<MonitorOption[]>("monitors")
      .then((list) => {
        setMonitors(list);
        if (prefs.monitor > 0 && prefs.monitor < list.length) {
          void invoke("set_monitor", { index: prefs.monitor }).catch(() => {});
        }
      })
      .catch(() => {});

    invoke<boolean>("get_autostart")
      .then(setAutostart)
      .catch(() => {});

    const hoverListener = listen<boolean>("island-hover", (e) =>
      hover(e.payload),
    );
    let unlistenGaze: (() => void) | undefined;
    let unlistenTray: (() => void) | undefined;

    void listen<[number, number, boolean]>("gaze", (e) => {
      const [x, y, active] = e.payload;
      setGaze({ x, y, active });
    }).then((fn) => {
      unlistenGaze = fn;
    });

    void listen<string>("tray-action", (e) => {
      if (e.payload === "toggle") {
        expand((v) => !v);
      } else if (e.payload === "focus") {
        expand(true);
        setView("focus");
      } else if (e.payload === "settings") {
        expand(true);
        setView("studio");
      }
    }).then((fn) => {
      unlistenTray = fn;
    });

    return () => {
      void hoverListener.then((fn) => fn());
      unlistenGaze?.();
      unlistenTray?.();
    };
  }, []);

  // Web audio timeline updates
  useEffect(() => {
    if (native) return;
    const syncTime = () => {
      const pos = Number.isFinite(player.currentTime) ? player.currentTime : 0;
      setPlaybackTime(pos);
      setSong((s) => ({
        ...s,
        position: pos,
        duration:
          Number.isFinite(player.duration) && player.duration > 0
            ? player.duration
            : s.duration,
      }));
    };
    player.addEventListener("timeupdate", syncTime);
    player.addEventListener("loadedmetadata", syncTime);
    return () => {
      player.removeEventListener("timeupdate", syncTime);
      player.removeEventListener("loadedmetadata", syncTime);
    };
  }, []);

  const clearBlobUrl = useCallback(() => {
    if (objectUrlRef.current) {
      URL.revokeObjectURL(objectUrlRef.current);
      objectUrlRef.current = null;
    }
  }, []);

  // Web-preview sample track activation (strictly !native)
  const activateSampleTrack = useCallback(
    (autoplay: boolean, seekSeconds?: number) => {
      if (native) return;
      const token = ++playIdRef.current;
      if (autoplay) ensureWebAudioGraph();
      setUsingSample(true);
      clearBlobUrl();

      const expectedSrc = new URL(WEB_PREVIEW_SAMPLE.url, window.location.href)
        .href;
      const isAlreadyLoaded = player.src === expectedSrc;

      if (!isAlreadyLoaded) {
        player.src = WEB_PREVIEW_SAMPLE.url;
      }

      player.onplaying = () =>
        setSong((s) => ({
          ...s,
          playing: true,
          duration:
            Number.isFinite(player.duration) && player.duration > 0
              ? player.duration
              : WEB_PREVIEW_SAMPLE.duration,
        }));
      player.onpause = () => setSong((s) => ({ ...s, playing: false }));
      player.onended = () => setSong((s) => ({ ...s, playing: false }));

      if (seekSeconds !== undefined) {
        setPlaybackTime(seekSeconds);
      }

      setSong((prev) => ({
        ...prev,
        title: WEB_PREVIEW_SAMPLE.title,
        artist: WEB_PREVIEW_SAMPLE.artist,
        duration:
          Number.isFinite(player.duration) && player.duration > 0
            ? player.duration
            : WEB_PREVIEW_SAMPLE.duration,
        position:
          seekSeconds !== undefined
            ? seekSeconds
            : isAlreadyLoaded
              ? player.currentTime
              : 0,
      }));

      void loadSampleTrackMeta().then((meta) => {
        if (playIdRef.current !== token) return;
        setSong((prev) => ({
          ...prev,
          title: meta.title,
          artist: meta.artist,
          artwork: meta.artwork,
        }));
      });

      const applySeek = () => {
        if (seekSeconds === undefined) return;
        player.currentTime = seekSeconds;
        setPlaybackTime(seekSeconds);
        setSong((s) => ({ ...s, position: seekSeconds }));
      };

      if (seekSeconds !== undefined) {
        if (player.readyState >= 1) {
          applySeek();
        } else {
          player.addEventListener("loadedmetadata", applySeek, { once: true });
        }
      }

      if (autoplay) {
        player.play().catch(() => {
          setSong((s) => ({ ...s, playing: false }));
        });
      }
    },
    [clearBlobUrl],
  );

  const startTrack = useCallback(
    (list: File[], i: number) => {
      if (!list.length) {
        inputRef.current?.click();
        return;
      }
      ensureWebAudioGraph();
      setUsingSample(false);
      setIndex(i);
      const file = list[i];
      const token = ++playIdRef.current;

      clearBlobUrl();
      const blobUrl = URL.createObjectURL(file);
      objectUrlRef.current = blobUrl;
      player.src = blobUrl;

      const fallbackTitle = file.name.replace(/\.[^.]+$/, "");
      setPlaybackTime(0);
      setSong((prev) => ({
        ...prev,
        title: fallbackTitle,
        artist: "Nhạc trên máy",
        playing: true,
        position: 0,
        duration: 0,
        artwork: undefined,
      }));

      void readAudioFileMeta(file).then((meta) => {
        if (playIdRef.current !== token) return;
        setSong((prev) => ({
          ...prev,
          title: meta.title,
          artist: meta.artist,
          artwork: meta.artwork,
        }));
      });

      player.onplaying = () =>
        setSong((s) => ({
          ...s,
          playing: true,
          duration: Number.isFinite(player.duration)
            ? player.duration
            : s.duration,
        }));
      player.onpause = () => setSong((s) => ({ ...s, playing: false }));
      player.onended = () => {
        if (list.length > 1) startTrack(list, (i + 1) % list.length);
        else setSong((s) => ({ ...s, playing: false }));
      };

      player.play().catch(() =>
        setSong({
          ...emptySong,
          artist: "Không mở được tệp",
        }),
      );
    },
    [clearBlobUrl],
  );

  const loadAudioFiles = useCallback(
    (incoming: File[]) => {
      const valid = incoming.filter(isAudioFile);
      if (!valid.length) return;
      setFiles(valid);
      setView("media");
      expand(true);
      startTrack(valid, 0);
    },
    [startTrack],
  );

  function handleMedia(action: string) {
    if (action === "up" || action === "down" || action === "mute")
      flash(
        action === "up"
          ? "Tăng âm lượng"
          : action === "down"
            ? "Giảm âm lượng"
            : "Bật / tắt tiếng",
      );
    if (native) {
      void invoke("media", { action });
      return;
    }
    if (action === "mute") {
      player.muted = !player.muted;
      setMuted(player.muted);
      return;
    }
    if (action === "up" || action === "down") {
      player.volume = Math.max(
        0,
        Math.min(1, player.volume + (action === "up" ? 0.1 : -0.1)),
      );
      player.muted = false;
      setMuted(false);
      return;
    }
    if (usingSample) {
      if (action === "play") {
        if (!player.src) {
          activateSampleTrack(true);
        } else if (player.paused) {
          ensureWebAudioGraph();
          void player.play();
        } else {
          player.pause();
        }
      } else if (action === "prev" || action === "next") {
        activateSampleTrack(true, 0);
      }
      return;
    }
    if (!files.length) {
      inputRef.current?.click();
      return;
    }
    if (action === "play") {
      if (player.paused) {
        ensureWebAudioGraph();
        void player.play();
      } else {
        player.pause();
      }
    } else {
      startTrack(
        files,
        (index + files.length + (action === "prev" ? -1 : 1)) % files.length,
      );
    }
  }

  function handleSeekTime(seconds: number) {
    const clamped = Math.max(0, Math.min(song.duration || seconds, seconds));
    if (native) {
      if (!song.seekable || !song.duration || !Number.isFinite(clamped)) return;
      const now = performance.now();
      const request = {
        until: now + 1500,
        key: song.title + "\0" + song.artist,
      };
      pendingSeek.current = request;
      nativeAnchorRef.current = { pos: clamped, at: now };
      setPlaybackTime(clamped);
      setSong((s) => ({ ...s, position: clamped }));
      void invoke<boolean>("seek", {
        seconds: clamped,
        title: song.title,
        artist: song.artist,
      })
        .then((ok) => {
          if (!ok) request.until = 0;
        })
        .catch(() => {
          request.until = 0;
        });
      return;
    }
    if (usingSample && !player.src) {
      activateSampleTrack(false, clamped);
      return;
    }
    if (Number.isFinite(player.duration) && player.duration > 0) {
      player.currentTime = Math.min(player.duration, clamped);
      setPlaybackTime(player.currentTime);
      setSong((s) => ({ ...s, position: player.currentTime }));
    } else {
      setPlaybackTime(clamped);
      setSong((s) => ({ ...s, position: clamped }));
    }
  }

  function handleSeek(ratio: number) {
    if (!Number.isFinite(song.duration) || song.duration <= 0) return;
    handleSeekTime(ratio * song.duration);
  }

  function handleSelectMonitor(monitorIdx: number) {
    savePrefs({ ...prefs, monitor: monitorIdx });
    if (native) {
      void invoke("set_monitor", { index: monitorIdx }).catch(() => {});
    }
  }

  function handleToggleAutostart(enabled: boolean) {
    setAutostart(enabled);
    if (native) {
      void invoke<boolean>("set_autostart", { enabled })
        .then(setAutostart)
        .catch(() => setAutostart(!enabled));
    }
  }

  useEffect(() => {
    if (!open) return;
    function shortcuts(e: KeyboardEvent) {
      if (
        e.defaultPrevented ||
        e.isComposing ||
        e.metaKey ||
        e.ctrlKey ||
        e.altKey ||
        e.shiftKey
      )
        return;
      if (
        e.target instanceof Element &&
        e.target.closest("input,select,textarea,[contenteditable=true]")
      )
        return;
      const key = e.key.toLowerCase();
      if (key === "a" && !e.repeat && prefs.aiActivityEnabled) {
        setView((v) => (v === "ai" ? "media" : "ai"));
        return;
      }
      if (key === "s" && !e.repeat) {
        setView((v) => (v === "sanctuary" ? "media" : "sanctuary"));
        return;
      }
      if (view !== "lyrics" && view !== "media") return;
      if (key === "l" && !e.repeat) {
        setView((v) => (v === "lyrics" ? "media" : "lyrics"));
      } else if (
        e.code === "Space" &&
        !e.repeat &&
        !(e.target instanceof HTMLButtonElement)
      ) {
        e.preventDefault();
        handleMedia("play");
      }
    }
    window.addEventListener("keydown", shortcuts);
    return () => window.removeEventListener("keydown", shortcuts);
  }, [
    open,
    view,
    prefs.aiActivityEnabled,
    song.title,
    files,
    index,
    usingSample,
  ]);

  const mood = resolvePetMood({
    hour: new Date().getHours(),
    cpu: song.cpu,
    ram: song.ram,
    idleMs,
    playing: song.playing,
  });

  const hasSyncedLyrics =
    lyrics !== null && (lyrics.mode === "word" || lyrics.mode === "line");

  const sleeveColor = useSleeveColor(song.artwork);
  const vars = {
    "--sleeve": sleeveColor || theme.accent,
    "--accent": theme.accent,
    "--ink": theme.ink,
    "--sky": theme.sky,
    "--horizon": theme.horizon,
    "--sun": theme.sun,
    "--hill-far": theme.hillFar,
    "--hill-mid": theme.hillMid,
    "--hill-near": theme.hillNear,
    "--opacity": prefs.glass + "%",
    "--speed": speed,
  } as React.CSSProperties;

  return (
    <MotionConfig reducedMotion="user">
      <main
        ref={mainRef}
        className={
          (native ? "native" : "preview") + (dragging ? " dragging" : "")
        }
        style={vars}
        onDragEnter={(e) => {
          if (native) return;
          e.preventDefault();
          dragDepthRef.current++;
          setDragging(true);
        }}
        onDragOver={(e) => {
          if (native) return;
          e.preventDefault();
        }}
        onDragLeave={(e) => {
          if (native) return;
          e.preventDefault();
          dragDepthRef.current = Math.max(0, dragDepthRef.current - 1);
          if (dragDepthRef.current === 0) setDragging(false);
        }}
        onDrop={(e) => {
          if (native) return;
          e.preventDefault();
          dragDepthRef.current = 0;
          setDragging(false);
          const dropped = Array.from(e.dataTransfer.files || []);
          loadAudioFiles(dropped);
        }}
      >
        {!native && (
          <>
            <PreviewScene stars={prefs.stars} calm={prefs.calm} />
            {dragging && (
              <div className="drop-hint" role="status">
                Thả tệp âm thanh để phát trên PawIsland
              </div>
            )}
            {!native &&
              prefs.aiActivityEnabled &&
              showSimDock &&
              aiProviderRef.current?.mockControls && (
                <div
                  className="preview-ai-dock"
                  role="region"
                  aria-label="Điều khiển mô phỏng Hoạt động AI"
                  data-testid="preview-ai-dock"
                >
                  <span className="preview-ai-dock-title">Mô phỏng AI</span>
                  <select
                    aria-label="Mô phỏng trạng thái Codex"
                    value={aiSnapshot.sources.codex.status}
                    onChange={(e) =>
                      aiProviderRef.current?.mockControls?.setSourceStatus(
                        "codex",
                        e.target.value as AiActivityStatus,
                      )
                    }
                  >
                    {AI_STATUS_ORDER.map((st) => (
                      <option key={st} value={st}>
                        Codex: {AI_STATUS_LABELS[st]}
                      </option>
                    ))}
                  </select>
                  <select
                    aria-label="Mô phỏng trạng thái Antigravity"
                    value={aiSnapshot.sources.antigravity.status}
                    onChange={(e) =>
                      aiProviderRef.current?.mockControls?.setSourceStatus(
                        "antigravity",
                        e.target.value as AiActivityStatus,
                      )
                    }
                  >
                    {AI_STATUS_ORDER.map((st) => (
                      <option key={st} value={st}>
                        Antigravity: {AI_STATUS_LABELS[st]}
                      </option>
                    ))}
                  </select>
                  <select
                    aria-label="Chọn nguồn AI ghim lên thanh"
                    value={aiSnapshot.pinnedSource}
                    onChange={(e) =>
                      handlePinAiSource(e.target.value as AiSourceId)
                    }
                  >
                    <option value="codex">Ghim: Codex</option>
                    <option value="antigravity">Ghim: Antigravity</option>
                  </select>
                  <button
                    type="button"
                    className="ai-btn"
                    onClick={() =>
                      aiProviderRef.current?.mockControls?.runConcurrent()
                    }
                  >
                    Chạy song song
                  </button>
                  <button
                    type="button"
                    className="ai-btn"
                    onClick={() =>
                      aiProviderRef.current?.mockControls?.disconnectOne()
                    }
                  >
                    Ngắt 1 nguồn
                  </button>
                  <button
                    type="button"
                    className="ai-btn"
                    onClick={() =>
                      aiProviderRef.current?.mockControls?.disconnectAll()
                    }
                  >
                    Ngắt cả 2
                  </button>
                  <button
                    type="button"
                    className="ai-btn"
                    onClick={() =>
                      aiProviderRef.current?.mockControls?.resetDemo()
                    }
                  >
                    <RotateCcw />
                    Khôi phục
                  </button>
                </div>
              )}
            <footer className="preview-footer">
              <button type="button" onClick={() => inputRef.current?.click()}>
                <FolderOpen />
                Chọn hoặc kéo thả nhạc
              </button>
              {!usingSample && (
                <button
                  type="button"
                  onClick={() => {
                    activateSampleTrack(true, 0);
                    expand(true);
                  }}
                >
                  <Music />
                  Bài mẫu
                </button>
              )}
              {prefs.aiActivityEnabled && (
                <button
                  type="button"
                  aria-pressed={showSimDock}
                  onClick={() => setShowSimDock((v) => !v)}
                >
                  <Activity />
                  Mô phỏng AI
                </button>
              )}
              <input
                ref={inputRef}
                hidden
                type="file"
                multiple
                accept="audio/*"
                onChange={(e) => {
                  const list = Array.from(e.target.files || []);
                  loadAudioFiles(list);
                  e.target.value = "";
                }}
              />
            </footer>
          </>
        )}

        <motion.section
          onPointerEnter={() => hover(true)}
          onPointerLeave={() => hover(false)}
          onWheel={(e) => {
            if (
              e.target instanceof Element &&
              e.target.closest(
                "select,input,.verse-index,.lyrics-plain-scroll,.settings-group,.shelf-view,.ai-settings-scroll,.ai-settings-compact,.ai-log-list,.ai-json-pre,.sanctuary-task-list",
              )
            )
              return;
            if (
              Math.abs(e.deltaY) < 1 ||
              performance.now() - wheelTime.current < 85
            )
              return;
            wheelTime.current = performance.now();
            handleMedia(e.deltaY < 0 ? "up" : "down");
          }}
          initial={false}
          animate={{ width: islandWidth, height: islandHeight }}
          transition={{
            type: "spring",
            stiffness: 390 * speed * speed,
            damping: 32 * speed,
          }}
          className={open ? "open" : "closed"}
          data-docked={native && docked}
          data-testid="island"
          data-view={view}
          data-listening={listening}
          data-playing={song.playing}
          data-calm={prefs.calm ? "true" : "false"}
        >
          <AnimatePresence>
            {caption && (
              <LyricPill
                key={trackId}
                caption={caption}
                measure={measurePill}
                open={() => {
                  expand(true);
                  setView("lyrics");
                }}
              />
            )}
          </AnimatePresence>
          <div className="panel">
            {!!shelf.incoming && <DropHint count={shelf.incoming} />}
            {(cinema || listening) && (
              <div className="sleeve-light" aria-hidden="true">
                {song.artwork ? (
                  <img
                    src={song.artwork}
                    alt=""
                    referrerPolicy="no-referrer"
                  />
                ) : listening ? (
                  <Tide stars={prefs.stars} />
                ) : null}
              </div>
            )}
            <AnimatePresence>
              {listening && (
                <Record
                  art={song.artwork}
                  name={trackId}
                  playing={song.playing}
                  open={() => setView("lyrics")}
                />
              )}
            </AnimatePresence>
            <AnimatePresence>
              {open && !cinema && !listening && (
                <motion.div
                  key="night"
                  className="night"
                  initial={{ opacity: 0, x: -18 }}
                  animate={{ opacity: 1, x: 0 }}
                  exit={{ opacity: 0 }}
                  transition={{ duration: 0.28 / speed }}
                >
                  <Sky stars={prefs.stars} atmosphere={skyAtmosphere} />
                </motion.div>
              )}
            </AnimatePresence>
            {open && !cinema && !listening && (
              <>
                <div className="pet-halo" aria-hidden="true" />
                {song.artwork && (
                  <img
                    className="art-aura"
                    src={song.artwork}
                    alt=""
                    aria-hidden="true"
                    referrerPolicy="no-referrer"
                  />
                )}
              </>
            )}

            <motion.button
              initial={false}
              animate={{
                width: listening ? 78 : cinema ? 54 : open ? 192 : 52,
                height: listening ? 72 : cinema ? 50 : open ? 180 : 46,
                left: listening ? 14 : cinema ? 14 : open ? 0 : 12,
              }}
              transition={{
                type: "spring",
                stiffness: 335 * speed * speed,
                damping: 29 * speed,
              }}
              type="button"
              className="pet"
              aria-label="Xoa đầu mèo cáo"
              title="Xoa hoặc vuốt đầu · Chuột phải để vẫy tai"
              onClick={() => triggerHappy(1200)}
            >
              <Pet
                bass={bass}
                dance={prefs.dance && song.playing}
                speed={speed}
                open={open}
                happy={happy}
                calm={prefs.calm}
                mood={mood}
                gaze={gaze}
                celebrateTick={celebrateTick}
                accent={theme.accent}
                aiStatus={petAiStatus}
              />
            </motion.button>

            {open && (
              <motion.div
                className="hub-head"
                initial={{ opacity: 0, y: -12 }}
                animate={{ opacity: 1, y: 0 }}
                transition={{ delay: 0.12 / speed }}
              >
                <button
                  type="button"
                  className="hub-button"
                  title={view === "hub" ? "Quay lại nhạc" : "Mở Hub"}
                  aria-pressed={view === "hub"}
                  onClick={() => setView(view === "hub" ? "media" : "hub")}
                >
                  {view === "hub" ? <ArrowLeft /> : <LayoutGrid />}{" "}
                  {view === "hub" ? "Nhạc" : "Hub"}
                </button>
                {native && (
                  <ShelfButton
                    count={shelf.paths.length}
                    active={view === "files"}
                    click={toggleShelf}
                  />
                )}
                <button
                  className="date"
                  onClick={() => setView(remaining ? "hub" : "focus")}
                  title={remaining ? "Hẹn dừng nhạc" : "Mở bộ đếm"}
                >
                  {remaining ? (
                    <>
                      <MoonStar />
                      {formatFocusCountdown(remaining)}
                    </>
                  ) : focus.running ? (
                    <>
                      <Timer />
                      {formatFocusCountdown(focus.remainingSec)}
                    </>
                  ) : (
                    new Date()
                      .toLocaleDateString("vi-VN", {
                        weekday: "short",
                        day: "2-digit",
                        month: "2-digit",
                      })
                      .replace(",", "")
                  )}
                </button>
                <AnimatePresence>
                  {notice && view !== "files" && (
                    <motion.span
                      className="toast"
                      key={notice}
                      initial={{ opacity: 0, y: 7 }}
                      animate={{ opacity: 1, y: 0 }}
                      exit={{ opacity: 0, y: -5 }}
                    >
                      <PawPrint />
                      {notice}
                    </motion.span>
                  )}
                </AnimatePresence>
              </motion.div>
            )}

            <motion.header
              initial={false}
              animate={{ left: open ? 190 : 72 }}
              transition={{
                type: "spring",
                stiffness: 390 * speed * speed,
                damping: 32 * speed,
              }}
            >
              {previewTrack && (
                <button
                  className="peek-play"
                  title={song.playing ? "Tạm dừng" : "Phát"}
                  onClick={() => handleMedia("play")}
                >
                  {song.playing ? <Pause /> : <Play />}
                </button>
              )}
              <button
                type="button"
                className="toggle"
                aria-label={open ? "Thu gọn PawIsland" : "Mở PawIsland"}
                title={open ? "Thu gọn" : "Mở PawIsland"}
                onClick={() => expand(!open)}
              >
                {previewTrack ? (
                  <motion.span
                    key={song.title}
                    className="peek"
                    initial={{ opacity: 0, x: 9 }}
                    animate={{ opacity: 1, x: 0 }}
                  >
                    {song.artwork ? (
                      <img src={song.artwork} alt="" />
                    ) : (
                      <Headphones />
                    )}
                    <span>
                      <strong>{song.title}</strong>
                      <small>{song.artist}</small>
                    </span>
                  </motion.span>
                ) : miniNotice ? (
                  <span className="mini-notice">{notice}</span>
                ) : (
                  <span className="clock-wrap">
                    <b>{time}</b>
                    {showCompactTimer && (
                      <em className="mini-focus" data-testid="mini-focus">
                        {formatFocusCountdown(focus.remainingSec)}
                      </em>
                    )}
                    {!open && !showCompactTimer && remaining > 0 && (
                      <em className="mini-focus">
                        <MoonStar />
                        {formatFocusCountdown(remaining)}
                      </em>
                    )}
                  </span>
                )}
                <Spectrum
                  bass={bass}
                  native={native}
                  player={player}
                  accent={theme.accent}
                  getAnalyser={getAnalyser}
                />
              </button>

              {showCompactAi && compactAi && (
                <button
                  type="button"
                  className="ai-compact-btn"
                  data-testid="ai-compact-presence"
                  data-source={compactAi.sourceId}
                  data-status={compactAi.status}
                  data-auto-followed={
                    compactAi.followedAutomatically ? "true" : "false"
                  }
                  aria-label={`${compactAi.name}: ${compactAi.statusLabel}${compactAi.otherActive ? ", thêm 1 nguồn đang chạy" : ""}. Mở Hoạt động AI`}
                  title={`${compactAi.name} · ${compactAi.statusLabel}${compactAi.otherActive ? " (+1 nguồn đang chạy)" : ""}${compactAi.followedAutomatically ? " · Tự theo" : ""}`}
                  onClick={() => {
                    expand(true);
                    setView("ai");
                  }}
                >
                  <AiSourceIcon
                    source={compactAi.sourceId}
                    className={`ai-source-svg ai-tone-${compactAi.status}`}
                  />
                  <span
                    className={`ai-compact-label ai-tone-${compactAi.status}`}
                  >
                    {compactAi.statusLabel}
                  </span>
                  {compactAi.otherActive && (
                    <span
                      className="ai-compact-plus"
                      data-testid="ai-compact-plus"
                      aria-hidden="true"
                    >
                      +1
                    </span>
                  )}
                </button>
              )}

              {showCompactAmbient && (
                <button
                  type="button"
                  className="ambient-compact-btn"
                  data-testid="ambient-compact-btn"
                  aria-label={`Tắt âm thanh nền (${getSoundscapeSummary(soundscape)})`}
                  title={`Âm thanh nền: ${getSoundscapeSummary(soundscape)} · Bấm để tắt`}
                  onClick={handleToggleSoundscape}
                >
                  <CloudRain />
                </button>
              )}

              {native && !open && (
                <ShelfButton
                  count={shelf.paths.length}
                  active={false}
                  click={toggleShelf}
                />
              )}
              {open && (
                <>
                  <button
                    type="button"
                    className={
                      view === "lyrics" || hasSyncedLyrics ? "accent-btn" : ""
                    }
                    aria-label={
                      view === "lyrics" ? "Quay lại nhạc" : "Mở lời bài hát"
                    }
                    title={view === "lyrics" ? "Quay lại" : "Lời bài hát (L)"}
                    data-testid="lyrics-btn"
                    onClick={() =>
                      setView((v) => (v === "lyrics" ? "media" : "lyrics"))
                    }
                  >
                    {view === "lyrics" ? <ArrowLeft /> : <AlignLeft />}
                  </button>
                  <button
                    type="button"
                    className={
                      view === "focus" || focus.running ? "accent-btn" : ""
                    }
                    aria-label={
                      view === "focus" ? "Quay lại nhạc" : "Mở tập trung"
                    }
                    title={view === "focus" ? "Quay lại" : "Tập trung yên tĩnh"}
                    onClick={() =>
                      setView((v) => (v === "focus" ? "media" : "focus"))
                    }
                  >
                    {view === "focus" ? <ArrowLeft /> : <Timer />}
                  </button>
                  <button
                    type="button"
                    className={
                      view === "sanctuary" || ambientActive ? "accent-btn" : ""
                    }
                    aria-label={
                      view === "sanctuary" ? "Quay lại nhạc" : "Mở Không gian"
                    }
                    title={
                      view === "sanctuary"
                        ? "Quay lại"
                        : "Không gian âm thanh & Việc làm (S)"
                    }
                    data-testid="sanctuary-btn"
                    onClick={() =>
                      setView((v) => (v === "sanctuary" ? "media" : "sanctuary"))
                    }
                  >
                    {view === "sanctuary" ? <ArrowLeft /> : <CloudRain />}
                  </button>
                  {prefs.aiActivityEnabled && (
                    <button
                      type="button"
                      className={
                        view === "ai" ||
                        (petAiStatus !== null &&
                          petAiStatus !== "idle" &&
                          petAiStatus !== "disconnected")
                          ? "accent-btn"
                          : ""
                      }
                      aria-label={
                        view === "ai" ? "Quay lại nhạc" : "Mở Hoạt động AI"
                      }
                      title={
                        view === "ai" ? "Quay lại" : "Hoạt động AI (A)"
                      }
                      data-testid="ai-activity-btn"
                      onClick={() =>
                        setView((v) => (v === "ai" ? "media" : "ai"))
                      }
                    >
                      {view === "ai" ? <ArrowLeft /> : <Activity />}
                    </button>
                  )}
                  <button
                    type="button"
                    className={view === "studio" ? "accent-btn" : ""}
                    aria-label={
                      view === "studio" ? "Đóng tuỳ chỉnh" : "Mở tuỳ chỉnh"
                    }
                    title={view === "studio" ? "Quay lại" : "Tuỳ chỉnh"}
                    onClick={() =>
                      setView((v) => (v === "studio" ? "media" : "studio"))
                    }
                  >
                    {view === "studio" ? <ArrowLeft /> : <Settings2 />}
                  </button>
                  {native && (
                    <button
                      type="button"
                      className="power-btn"
                      title="Thoát PawIsland"
                      aria-label="Thoát PawIsland"
                      onClick={() => void invoke("quit")}
                    >
                      <Power />
                    </button>
                  )}
                </>
              )}

              <button
                type="button"
                aria-label={open ? "Gập xuống" : "Mở rộng"}
                title={open ? "Gập" : "Mở"}
                onClick={() => expand(!open)}
              >
                {open ? <ChevronUp /> : <ChevronDown />}
              </button>
            </motion.header>
            {!open && song.duration > 0 && (
              <div
                className="mini-track"
                style={{
                  transform:
                    "scaleX(" +
                    Math.min(1, Math.max(0, song.position / song.duration)) +
                    ")",
                }}
              />
            )}

            <AnimatePresence initial={false}>
              {open && (
                <motion.article
                  key="content"
                  exit={{
                    opacity: 0,
                    x: 20,
                    y: 8,
                    transition: { duration: 0.1 / speed },
                  }}
                  initial={{ opacity: 0, x: 14, y: 6 }}
                  animate={{ opacity: 1, x: 0, y: 0 }}
                  transition={{ delay: 0.1 / speed, duration: 0.23 / speed }}
                >
                  <AnimatePresence mode="sync" initial={false}>
                    <motion.div
                      key={view}
                      className="view-shell"
                      initial={{
                        opacity: 0,
                        x: view === "media" ? -20 : 20,
                        scale: 0.965,
                      }}
                      animate={{ opacity: 1, x: 0, scale: 1 }}
                      exit={{
                        opacity: 0,
                        x: view === "media" ? -16 : 16,
                        scale: 0.97,
                        pointerEvents: "none",
                      }}
                      transition={{
                        duration: 0.22 / speed,
                        ease: [0.22, 1, 0.36, 1],
                      }}
                    >
                      {view === "files" ? (
                        <ShelfView shelf={shelf} notice={notice} />
                      ) : view === "hub" ? (
                        <Hub
                          native={native}
                          series={series}
                          prefs={prefs}
                          save={savePrefs}
                          remaining={remaining}
                          setSleep={setSleep}
                          focus={() => setView("focus")}
                          focusText={formatFocusCountdown(focus.remainingSec)}
                          status={sleepStatus}
                        />
                      ) : view === "sanctuary" ? (
                        <SanctuaryView
                          soundscape={soundscape}
                          tasks={focusTasks}
                          onTogglePlay={handleToggleSoundscape}
                          onSelectPreset={handleSelectSoundscapePreset}
                          onChangeLayer={handleChangeSoundscapeLayer}
                          onChangeMaster={handleChangeSoundscapeMaster}
                          onToggleSyncFocus={handleToggleSoundscapeSync}
                          onAddTask={handleAddFocusTask}
                          onToggleTask={handleToggleFocusTask}
                          onPinTask={handlePinFocusTask}
                          onDeleteTask={handleDeleteFocusTask}
                          onClearDoneTasks={handleClearDoneTasks}
                        />
                      ) : view === "ai" ? (
                        <AiActivityView
                          snapshot={aiSnapshot}
                          mcai={mcai}
                          aiEnabled={prefs.aiActivityEnabled}
                          showProject={prefs.aiShowProject}
                          autoFollow={prefs.aiAutoFollow}
                          mockControls={aiProviderRef.current?.mockControls}
                          onPinSource={handlePinAiSource}
                          onClearEvents={handleClearAiEvents}
                          onToggleAiEnabled={handleToggleAiEnabled}
                          onToggleShowProject={handleToggleAiShowProject}
                          onToggleAutoFollow={handleToggleAiAutoFollow}
                          onToggleMcai={handleToggleMcai}
                          onDisconnectMcai={handleDisconnectMcai}
                        />
                      ) : view === "studio" ? (
                        <SettingsView
                          native={native}
                          prefs={prefs}
                          monitors={monitors}
                          autostart={autostart}
                          aiSnapshot={aiSnapshot}
                          mcai={mcai}
                          aiMockControls={aiProviderRef.current?.mockControls}
                          onToggleAiEnabled={handleToggleAiEnabled}
                          onToggleAiShowProject={handleToggleAiShowProject}
                          onToggleAiAutoFollow={handleToggleAiAutoFollow}
                          onToggleMcai={handleToggleMcai}
                          onDisconnectMcai={handleDisconnectMcai}
                          onSave={savePrefs}
                          onSelectMonitor={handleSelectMonitor}
                          onToggleAutostart={handleToggleAutostart}
                          onQuit={() => void invoke("quit")}
                        />
                      ) : view === "focus" ? (
                        <FocusView
                          focus={focus}
                          pinnedTask={pinnedFocusTask?.text ?? null}
                          onSelectPreset={(m) => {
                            savePrefs({ ...prefs, focusMinutes: m });
                            setFocus(selectFocusPreset(m));
                          }}
                          onToggle={() => setFocus((prev) => toggleFocus(prev))}
                          onReset={() => setFocus((prev) => resetFocus(prev))}
                        />
                      ) : view === "lyrics" ? (
                        <LyricsView
                          key={trackId}
                          native={native}
                          song={song}
                          playbackTime={playbackTime}
                          shift={lyricShift}
                          onShift={shift}
                          pill={prefs.pill}
                          togglePill={() =>
                            savePrefs({ ...prefs, pill: !prefs.pill })
                          }
                          onLoadLrc={async (file) => {
                            try {
                              if (file.size > 1500000) throw Error();
                              const parsed = timedLyrics(
                                await file.text(),
                                song.duration,
                              );
                              if (!parsed) throw Error();
                              setCustom({ track: trackId, lyrics: parsed });
                              shift(0);
                              flash("Đã nạp lời");
                            } catch {
                              flash("LRC không hợp lệ");
                            }
                          }}
                          lyrics={lyrics}
                          status={lyricsStatus}
                          calm={prefs.calm}
                          onTogglePlay={() => handleMedia("play")}
                          onSeekTime={handleSeekTime}
                          onRetry={() => setLyricsRetry((n) => n + 1)}
                        />
                      ) : (
                        <MediaView
                          lyric={
                            hasSyncedLyrics
                              ? currentCaption(lyrics, lyricTime)?.line.text
                              : undefined
                          }
                          native={native}
                          song={
                            native ? { ...song, position: playbackTime } : song
                          }
                          muted={muted}
                          fileCount={files.length}
                          hasSyncedLyrics={hasSyncedLyrics}
                          onMedia={handleMedia}
                          onSeek={handleSeek}
                          onHub={() => setView("hub")}
                          onOpenFiles={() => inputRef.current?.click()}
                          onOpenLyrics={() => setView("lyrics")}
                        />
                      )}
                    </motion.div>
                  </AnimatePresence>
                </motion.article>
              )}
            </AnimatePresence>
          </div>
        </motion.section>
      </main>
    </MotionConfig>
  );
}

createRoot(document.getElementById("root")!).render(<App />);
