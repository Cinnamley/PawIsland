import React, { useState, useRef, useEffect, useCallback } from "react";
import { createRoot } from "react-dom/client";
import { AnimatePresence, motion, MotionConfig } from "motion/react";
import {
  Settings2,
  ChevronDown,
  ChevronUp,
  ArrowLeft,
  FolderOpen,
  Timer,
  AlignLeft,
  Music,
} from "lucide-react";
import { invoke, isTauri } from "@tauri-apps/api/core";
import { listen } from "@tauri-apps/api/event";
import { Pet, type GlobalGaze } from "./Pet";
import { Spectrum } from "./components/Spectrum";
import { MediaView, type MediaSnapshot } from "./components/MediaView";
import { LyricsView, type LyricsStatus } from "./components/LyricsView";
import { FocusView } from "./components/FocusView";
import { SettingsView, type MonitorOption } from "./components/SettingsView";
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
import { isAudioFile, readAudioFileMeta } from "./utils/audioMeta";
import { fetchLrclibLyrics, type ParsedLyrics } from "./utils/lyrics";
import { WEB_PREVIEW_SAMPLE, loadSampleTrackMeta } from "./utils/sampleTrack";
import "./style.css";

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

type PanelView = "media" | "lyrics" | "focus" | "studio";

function App() {
  const [open, expand] = useState(!native);
  const [view, setView] = useState<PanelView>("media");
  const [prefs, setPrefs] = useState<Prefs>(readPrefs);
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

  const mainRef = useRef<HTMLElement>(null);
  const happyTimer = useRef(0);
  const inputRef = useRef<HTMLInputElement>(null);
  const lastActivityRef = useRef(Date.now());
  const dragDepthRef = useRef(0);
  const playIdRef = useRef(0);
  const objectUrlRef = useRef<string | null>(null);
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
            nativeAnchorRef.current = {
              pos: snap.position || 0,
              at: performance.now(),
            };
            setSong(snap);
            setPlaybackTime(snap.position || 0);
          })
          .catch(() => {});
      }
    }
    refresh();
    const id = window.setInterval(refresh, 1300);

    function onKey(e: KeyboardEvent) {
      if (e.key === "Escape") expand(false);
    }
    window.addEventListener("keydown", onKey);
    return () => {
      clearInterval(id);
      window.removeEventListener("keydown", onKey);
    };
  }, []);

  // Fetch synced lyrics from LRCLIB whenever the active track changes
  const trackTitle = song.title.trim();
  const trackArtist = song.artist.trim();
  const roundedDuration =
    Number.isFinite(song.duration) && song.duration > 10
      ? Math.round(song.duration)
      : 0;

  useEffect(() => {
    if (!trackTitle) {
      setLyrics(null);
      setLyricsStatus("idle");
      return;
    }

    const controller = new AbortController();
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
  }, [trackTitle, trackArtist, roundedDuration, lyricsRetry]);

  // Smooth 60fps playback clock while Lyrics view is open & audio is playing
  useEffect(() => {
    if (view !== "lyrics" || !song.playing) {
      setPlaybackTime(song.position || 0);
      return;
    }

    let rafId = 0;
    const step = () => {
      if (native) {
        const elapsed =
          (performance.now() - nativeAnchorRef.current.at) / 1000;
        const estimated = nativeAnchorRef.current.pos + Math.max(0, elapsed);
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
  }, [view, song.playing, song.position, song.duration]);

  // Quiet Focus countdown loop
  useEffect(() => {
    if (!focus.running) return;
    const id = window.setInterval(() => {
      setFocus((prev) => {
        const { state, justCompleted } = tickFocus(prev, 1);
        if (justCompleted) {
          setCelebrateTick((n) => n + 1);
          triggerHappy(2600);
        }
        return state;
      });
    }, 1000);
    return () => clearInterval(id);
  }, [focus.running, triggerHappy]);

  // Collapse resets sub-view back to media so opening feels predictable
  useEffect(() => {
    if (!open) setView("media");
  }, [open]);

  // Compute exact island dimensions and sync with Rust click-through hit-tester
  const showCompactTimer = !open && focus.running;
  const islandWidth = open ? 452 : showCompactTimer ? 312 : 256;
  const islandHeight = open ? 218 : 46;
  const islandRadius = open ? 24 : 16;

  useEffect(() => {
    if (native) {
      void invoke("set_layout", {
        width: islandWidth,
        height: islandHeight,
        radius: islandRadius,
      }).catch(() => {});
    }
  }, [islandWidth, islandHeight, islandRadius]);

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

      const expectedSrc = new URL(
        WEB_PREVIEW_SAMPLE.url,
        window.location.origin,
      ).href;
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
    if (native) return;
    const clamped = Math.max(0, Math.min(song.duration || seconds, seconds));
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
    if (native || !Number.isFinite(song.duration) || song.duration <= 0) return;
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

  const mood = resolvePetMood({
    hour: new Date().getHours(),
    cpu: song.cpu,
    ram: song.ram,
    idleMs,
    playing: song.playing,
  });

  const hasSyncedLyrics =
    lyrics !== null && (lyrics.mode === "word" || lyrics.mode === "line");

  const vars = {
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
    <MotionConfig reducedMotion="never">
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
          initial={false}
          animate={{ width: islandWidth, height: islandHeight }}
          transition={{
            type: "spring",
            stiffness: 390 * speed * speed,
            damping: 32 * speed,
          }}
          className={open ? "open" : "closed"}
          data-testid="island"
          data-view={view}
          data-calm={prefs.calm ? "true" : "false"}
        >
          <div className="panel">
            {open && (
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

            <button
              type="button"
              className="pet"
              aria-label="Xoa đầu mèo cáo"
              title="Xoa hoặc vuốt đầu · Chuột phải để vẫy tai"
              onClick={() => triggerHappy(1200)}
            >
              <Pet
                speed={speed}
                open={open}
                happy={happy}
                calm={prefs.calm}
                mood={mood}
                gaze={gaze}
                celebrateTick={celebrateTick}
                accent={theme.accent}
              />
            </button>

            {open && prefs.stars && (
              <div className="stars" aria-hidden="true">
                ✦<i>✧</i>
              </div>
            )}

            <header>
              <button
                type="button"
                className="toggle"
                aria-label={open ? "Thu gọn PawIsland" : "Mở PawIsland"}
                title={open ? "Thu gọn" : "Mở PawIsland"}
                onClick={() => expand(!open)}
              >
                <span className="clock-wrap">
                  <b>{time}</b>
                  {showCompactTimer && (
                    <em className="mini-focus" data-testid="mini-focus">
                      {formatFocusCountdown(focus.remainingSec)}
                    </em>
                  )}
                </span>
                <Spectrum
                  native={native}
                  player={player}
                  accent={theme.accent}
                  getAnalyser={getAnalyser}
                />
              </button>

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
                    title={
                      view === "lyrics"
                        ? "Quay lại"
                        : "Lời bài hát đồng bộ (LRCLIB)"
                    }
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
            </header>

            {open && (
              <article>
                <AnimatePresence mode="wait" initial={false}>
                  <motion.div
                    key={view}
                    className="view-shell"
                    initial={{ opacity: 0, y: 6, scale: 0.988 }}
                    animate={{ opacity: 1, y: 0, scale: 1 }}
                    exit={{ opacity: 0, y: -4, scale: 0.99 }}
                    transition={{
                      duration: 0.18 / speed,
                      ease: [0.22, 1, 0.36, 1],
                    }}
                  >
                    {view === "studio" ? (
                      <SettingsView
                        native={native}
                        prefs={prefs}
                        monitors={monitors}
                        autostart={autostart}
                        onSave={savePrefs}
                        onSelectMonitor={handleSelectMonitor}
                        onToggleAutostart={handleToggleAutostart}
                        onQuit={() => void invoke("quit")}
                      />
                    ) : view === "focus" ? (
                      <FocusView
                        focus={focus}
                        onSelectPreset={(m) => {
                          savePrefs({ ...prefs, focusMinutes: m });
                          setFocus(selectFocusPreset(m));
                        }}
                        onToggle={() => setFocus((prev) => toggleFocus(prev))}
                        onReset={() => setFocus((prev) => resetFocus(prev))}
                      />
                    ) : view === "lyrics" ? (
                      <LyricsView
                        native={native}
                        song={song}
                        playbackTime={playbackTime}
                        lyrics={lyrics}
                        status={lyricsStatus}
                        calm={prefs.calm}
                        onTogglePlay={() => handleMedia("play")}
                        onSeekTime={handleSeekTime}
                        onRetry={() => setLyricsRetry((n) => n + 1)}
                      />
                    ) : (
                      <MediaView
                        native={native}
                        song={song}
                        muted={muted}
                        fileCount={files.length}
                        hasSyncedLyrics={hasSyncedLyrics}
                        onMedia={handleMedia}
                        onSeek={handleSeek}
                        onOpenFiles={() => inputRef.current?.click()}
                        onOpenLyrics={() => setView("lyrics")}
                      />
                    )}
                  </motion.div>
                </AnimatePresence>
              </article>
            )}
          </div>
        </motion.section>
      </main>
    </MotionConfig>
  );
}

createRoot(document.getElementById("root")!).render(<App />);
