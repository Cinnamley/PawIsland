import React, { useState, useRef, useEffect } from "react";
import { createRoot } from "react-dom/client";
import { motion, MotionConfig } from "motion/react";
import {
  Settings2,
  ChevronDown,
  ChevronUp,
  ArrowLeft,
  Power,
  Play,
  Pause,
  SkipBack,
  SkipForward,
  Volume1,
  Volume2,
  VolumeX,
  Check,
  Heart,
  FolderOpen,
} from "lucide-react";
import { invoke, isTauri } from "@tauri-apps/api/core";
import { Pet } from "./Pet";
import "./style.css";
const native = isTauri();
const themes = [
  ["Sakura", "#ffb7c6", "#261c26"],
  ["Mint", "#99dfc5", "#132426"],
  ["Peach", "#ffb58d", "#291d1c"],
  ["Moon", "#b7c8ff", "#151723"],
];
const defaults = { theme: 3, glass: 98, motion: 100, stars: true };
function read() {
  try {
    return {
      ...defaults,
      ...JSON.parse(localStorage.pawIsland || "{}"),
    } as typeof defaults;
  } catch {
    return defaults;
  }
}
const empty = { title: "", artist: "", cpu: 0, ram: 0, playing: false };
const clock = () =>
  new Date().toLocaleTimeString("vi-VN", {
    hour: "2-digit",
    minute: "2-digit",
  });
const player = new Audio();
let context: AudioContext | undefined, analyser: AnalyserNode | undefined;
function Spectrum() {
  const ref = useRef<HTMLSpanElement>(null);
  const [lost, fail] = useState(false);
  useEffect(() => {
    let stopped = false,
      id = 0,
      previous = false;
    const levels = Array(24).fill(0),
      bins = new Uint8Array(1024);
    async function frame() {
      let values: number[] | null = null;
      if (native)
        values = await invoke<number[] | null>("spectrum").catch(() => null);
      else if (
        analyser &&
        context &&
        !player.paused &&
        !player.muted &&
        player.volume > 0
      ) {
        analyser.getByteFrequencyData(bins);
        const edge = (i: number) =>
          Math.min(
            1024,
            Math.round(
              (180 * (Math.pow(1 + 16000 / 180, i / 24) - 1) * 2048) /
                context!.sampleRate,
            ),
          );
        values = levels.map(
          (_, i) =>
            Math.max(
              0,
              ...bins.subarray(edge(i), Math.max(edge(i) + 1, edge(i + 1))),
            ) / 255,
        );
      }
      if (stopped) return;
      const missing = native && !values;
      if (previous !== missing) {
        previous = missing;
        fail(missing);
      }
      levels.forEach((v, i) => {
        const target = values?.[i] || 0;
        const next = target > v ? target : Math.max(target, v - 0.105);
        if (next !== v) {
          levels[i] = next;
          (ref.current!.children[i] as HTMLElement).style.height =
            2 + next * 25 + "px";
        }
      });
      id = window.setTimeout(frame, values || levels.some(Boolean) ? 32 : 140);
    }
    frame();
    return () => {
      stopped = true;
      clearTimeout(id);
    };
  }, []);
  return (
    <span
      ref={ref}
      className={"wave " + (lost ? "lost" : "")}
      title={
        lost
          ? "Không kết nối được đầu ra âm thanh, đang thử lại"
          : native
            ? "Âm thanh hệ thống"
            : "Âm thanh từ tệp"
      }
    >
      {Array.from({ length: 24 }, (_, i) => (
        <i key={i} />
      ))}
    </span>
  );
}
function App() {
  const [open, expand] = useState(!native),
    [studio, edit] = useState(false),
    [prefs, save] = useState(read);
  const [time, tick] = useState(clock),
    [happy, pet] = useState(false),
    [song, update] = useState(empty);
  const [files, load] = useState<File[]>([]),
    [index, select] = useState(0),
    [muted, mute] = useState(false);
  const timer = useRef(0),
    input = useRef<HTMLInputElement>(null);
  const [name, accent, ink] = themes[prefs.theme] || themes[3];
  useEffect(() => {
    try {
      localStorage.pawIsland = JSON.stringify(prefs);
    } catch {}
  }, [prefs]);
  useEffect(() => {
    function refresh() {
      tick(clock());
      if (native)
        invoke<typeof empty>("snapshot")
          .then(update)
          .catch(() => {});
    }
    refresh();
    const id = setInterval(refresh, 1300);
    function esc(e: KeyboardEvent) {
      if (e.key === "Escape") expand(false);
    }
    window.addEventListener("keydown", esc);
    return () => {
      clearInterval(id);
      window.removeEventListener("keydown", esc);
    };
  }, []);
  useEffect(() => {
    if (native) void invoke("expanded", { open });
    if (!open) edit(false);
  }, [open]);
  function start(list: File[], i: number) {
    if (!list.length) {
      input.current?.click();
      return;
    }
    if (!context) {
      context = new AudioContext();
      analyser = context.createAnalyser();
      analyser.fftSize = 2048;
      analyser.smoothingTimeConstant = 0.53;
      analyser.minDecibels = -78;
      analyser.maxDecibels = -12;
      context
        .createMediaElementSource(player)
        .connect(analyser)
        .connect(context.destination);
    }
    void context.resume();
    select(i);
    const file = list[i];
    if (player.src) URL.revokeObjectURL(player.src);
    player.src = URL.createObjectURL(file);
    player.onplaying = () =>
      update({
        ...empty,
        title: file.name.replace(/\.[^.]+$/, ""),
        artist: "Nhạc trên máy",
        playing: true,
      });
    player.onpause = () => update((s) => ({ ...s, playing: false }));
    player.onended = () => {
      if (list.length > 1) start(list, (i + 1) % list.length);
    };
    player
      .play()
      .catch(() => update({ ...empty, artist: "Không mở được tệp" }));
  }
  function media(action: string) {
    if (native) {
      void invoke("media", { action });
      return;
    }
    if (action === "mute") {
      player.muted = !player.muted;
      mute(player.muted);
      return;
    }
    if (action === "up" || action === "down") {
      player.volume = Math.max(
        0,
        Math.min(1, player.volume + (action === "up" ? 0.1 : -0.1)),
      );
      player.muted = false;
      mute(false);
      return;
    }
    if (!files.length) {
      input.current?.click();
      return;
    }
    if (action === "play") {
      if (player.paused) void player.play();
      else player.pause();
    } else
      start(
        files,
        (index + files.length + (action === "prev" ? -1 : 1)) % files.length,
      );
  }
  const speed = prefs.motion / 100;
  const vars = {
    "--accent": accent,
    "--ink": ink,
    "--opacity": prefs.glass + "%",
    "--speed": speed,
  } as React.CSSProperties;
  return (
    <MotionConfig reducedMotion="never">
      <main className={native ? "native" : "preview"} style={vars}>
        {!native && (
          <>
            <div className="hills" />
            <footer>
              <button onClick={() => input.current?.click()}>
                <FolderOpen />
                Chọn nhạc để thử visualizer
              </button>
              <input
                ref={input}
                hidden
                type="file"
                multiple
                accept="audio/*"
                onChange={(e) => {
                  const list = Array.from(e.target.files || []);
                  if (list.length) {
                    load(list);
                    start(list, 0);
                  }
                  e.target.value = "";
                }}
              />
            </footer>
          </>
        )}
        <motion.section
          initial={false}
          animate={{ width: open ? 440 : 252, height: open ? 196 : 46 }}
          transition={{
            type: "spring",
            stiffness: 390 * speed * speed,
            damping: 32 * speed,
          }}
          className={open ? "open" : "closed"}
        >
          <div className="panel">
            <button
              className="pet"
              title="Xoa đầu · Chuột phải để vẫy tai"
              onClick={() => {
                pet(true);
                clearTimeout(timer.current);
                timer.current = window.setTimeout(() => pet(false), 1200);
              }}
            >
              <Pet speed={speed} open={open} happy={happy} />
              {happy && <Heart className="heart" />}
            </button>
            {open && prefs.stars && (
              <div className="stars">
                ✦<i>✧</i>
              </div>
            )}
            <header>
              <button
                className="toggle"
                title={open ? "Thu gọn" : "Mở PawIsland"}
                onClick={() => expand(!open)}
              >
                <b>{time}</b>
                <Spectrum />
              </button>
              {open && (
                <button
                  title={studio ? "Quay lại" : "Tuỳ chỉnh"}
                  onClick={() => edit(!studio)}
                >
                  {studio ? <ArrowLeft /> : <Settings2 />}
                </button>
              )}
              <button title={open ? "Gập" : "Mở"} onClick={() => expand(!open)}>
                {open ? <ChevronUp /> : <ChevronDown />}
              </button>
            </header>
            {open && (
              <article key={studio ? "studio" : "song"}>
                {studio ? (
                  <>
                    <div className="colors">
                      {themes.map(([n, c], i) => (
                        <button
                          title={n}
                          key={n}
                          style={{ background: c }}
                          onClick={() => save({ ...prefs, theme: i })}
                        >
                          {i === prefs.theme && <Check />}
                        </button>
                      ))}
                      {name}
                    </div>
                    {(["glass", "motion"] as const).map((k) => (
                      <label key={k}>
                        {k === "glass" ? "Độ đục" : "Tốc độ"}
                        <input
                          type="range"
                          min={k === "glass" ? 55 : 60}
                          max={k === "glass" ? 100 : 150}
                          value={prefs[k]}
                          onChange={(e) =>
                            save({ ...prefs, [k]: +e.target.value })
                          }
                        />
                        {prefs[k]}%
                      </label>
                    ))}
                    <div className="options">
                      <label>
                        <input
                          type="checkbox"
                          checked={prefs.stars}
                          onChange={() =>
                            save({ ...prefs, stars: !prefs.stars })
                          }
                        />
                        Sao
                      </label>
                      <button onClick={() => save(defaults)}>Mặc định</button>
                      {native && (
                        <button
                          title="Thoát PawIsland"
                          onClick={() => invoke("quit")}
                        >
                          <Power />
                          Thoát
                        </button>
                      )}
                    </div>
                  </>
                ) : (
                  <>
                    <div className="track" title={song.title}>
                      <strong>
                        {song.title ||
                          (native ? "Chưa có bài hát" : "Chọn một bài hát")}
                      </strong>
                      <span>
                        {song.artist ||
                          (native
                            ? "Âm thanh hệ thống"
                            : "Phát tệp từ máy của bạn")}
                      </span>
                    </div>
                    <div className="controls">
                      <button title="Bài trước" onClick={() => media("prev")}>
                        <SkipBack />
                      </button>
                      <button
                        className="play"
                        title="Phát / Tạm dừng"
                        onClick={() => media("play")}
                      >
                        {song.playing ? <Pause /> : <Play />}
                      </button>
                      <button title="Bài tiếp" onClick={() => media("next")}>
                        <SkipForward />
                      </button>
                      <div />
                      {[Volume1, VolumeX, Volume2].map((Icon, i) => (
                        <button
                          className={i === 1 && muted ? "muted" : ""}
                          key={i}
                          title={["Giảm", "Tắt / mở tiếng", "Tăng"][i]}
                          onClick={() => media(["down", "mute", "up"][i])}
                        >
                          <Icon />
                        </button>
                      ))}
                    </div>
                    <aside>
                      {native ? (
                        <>
                          <span>CPU　{Math.round(song.cpu)}%</span>
                          <span>RAM　{Math.round(song.ram)}%</span>
                        </>
                      ) : (
                        <button onClick={() => input.current?.click()}>
                          <FolderOpen />
                          {files.length ? "Đổi danh sách" : "Mở tệp âm thanh"}
                        </button>
                      )}
                    </aside>
                  </>
                )}
              </article>
            )}
          </div>
        </motion.section>
      </main>
    </MotionConfig>
  );
}
createRoot(document.getElementById("root")!).render(<App />);
