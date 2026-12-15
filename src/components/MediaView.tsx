import { Timeline } from "./Timeline";
import { useState, useEffect, useRef, useLayoutEffect } from "react";
import { AnimatePresence, motion } from "motion/react";
import {
  Play,
  Pause,
  SkipBack,
  SkipForward,
  Volume1,
  Volume2,
  VolumeX,
  FolderOpen,
  PawPrint,
  Cpu,
  MemoryStick,
  ChevronRight,
  AlignLeft,
} from "lucide-react";
import { formatDuration } from "../utils/petMood";

function TrackName({ name }: { name: string }) {
  const ref = useRef<HTMLElement>(null);
  useLayoutEffect(() => {
    const el = ref.current!;
    const over = el.scrollWidth - el.clientWidth;
    if (over <= 1) return;
    const anim = el.firstElementChild!.animate(
      [
        { transform: "translateX(0)", offset: 0 },
        { transform: "translateX(0)", offset: 0.18 },
        { transform: "translateX(-" + over + "px)", offset: 0.82 },
        { transform: "translateX(-" + over + "px)", offset: 1 },
      ],
      {
        duration: Math.max(4600, over * 48),
        direction: "alternate",
        iterations: Infinity,
      },
    );
    return () => anim.cancel();
  }, [name]);
  return (
    <strong ref={ref} className="song-name">
      <b>{name}</b>
    </strong>
  );
}

export interface MediaSnapshot {
  title: string;
  artist: string;
  cpu: number;
  ram: number;
  playing: boolean;
  seekable?: boolean;
  sampled?: number;
  rate?: number;
  position: number;
  duration: number;
  artwork?: string;
}

interface MediaViewProps {
  native: boolean;
  song: MediaSnapshot;
  muted: boolean;
  fileCount: number;
  hasSyncedLyrics: boolean;
  onMedia: (action: string) => void;
  onSeek: (ratio: number) => void;
  onHub: () => void;
  onOpenFiles: () => void;
  onOpenLyrics: () => void;
}

export function MediaView({
  native,
  song,
  muted,
  fileCount,
  hasSyncedLyrics,
  onMedia,
  onSeek,
  onHub,
  onOpenFiles,
  onOpenLyrics,
}: MediaViewProps) {
  const [artFailed, setArtFailed] = useState(false);

  useEffect(() => {
    setArtFailed(false);
  }, [song.artwork]);

  const hasTimeline = Number.isFinite(song.duration) && song.duration > 0;
  const ratio = hasTimeline
    ? Math.max(0, Math.min(1, song.position / song.duration))
    : 0;
  const canSeek = (!native || !!song.seekable) && hasTimeline;

  return (
    <div className="media-view">
      <div className="track-row">
        <div
          className={"cover" + (song.playing ? " active" : "")}
          aria-hidden="true"
        >
          <AnimatePresence mode="wait" initial={false}>
            {song.artwork && !artFailed ? (
              <motion.img
                key={song.artwork}
                src={song.artwork}
                alt=""
                referrerPolicy="no-referrer"
                initial={{ opacity: 0, scale: 0.94 }}
                animate={{ opacity: 1, scale: 1 }}
                exit={{ opacity: 0, scale: 0.96 }}
                transition={{ duration: 0.24, ease: [0.22, 1, 0.36, 1] }}
                onError={() => setArtFailed(true)}
              />
            ) : (
              <motion.span
                key="fallback"
                className="cover-fallback"
                initial={{ opacity: 0 }}
                animate={{ opacity: 1 }}
                exit={{ opacity: 0 }}
                transition={{ duration: 0.18 }}
              >
                <i className={"vinyl " + (song.playing ? "playing" : "")}>
                  <PawPrint />
                </i>
              </motion.span>
            )}
          </AnimatePresence>
        </div>
        <motion.div
          key={song.title + song.artist}
          initial={{ opacity: 0, y: 6 }}
          animate={{ opacity: 1, y: 0 }}
          className="track"
          title={song.title || undefined}
        >
          <TrackName
            name={
              song.title || (native ? "Chưa có bài hát" : "Chọn một bài hát")
            }
          />
          <span>
            {song.artist ||
              (native ? "Âm thanh hệ thống" : "Kéo thả hoặc mở tệp nhạc")}
          </span>
        </motion.div>
      </div>

      <div className="timeline">
        <Timeline
          key={song.title + ":" + song.artist}
          ratio={ratio}
          duration={song.duration}
          enabled={canSeek}
          seek={onSeek}
        />
        <div className="time-row">
          <span>{hasTimeline ? formatDuration(song.position) : ""}</span>
          <span>{hasTimeline ? formatDuration(song.duration) : ""}</span>
        </div>
      </div>

      <div className="controls">
        <button
          type="button"
          className="ctrl-btn"
          aria-label="Bài trước"
          title="Bài trước"
          onClick={() => onMedia("prev")}
        >
          <SkipBack />
        </button>
        <button
          type="button"
          className="ctrl-btn play"
          aria-label={song.playing ? "Tạm dừng" : "Phát"}
          title={song.playing ? "Tạm dừng" : "Phát"}
          onClick={() => onMedia("play")}
        >
          {song.playing ? <Pause /> : <Play />}
        </button>
        <button
          type="button"
          className="ctrl-btn"
          aria-label="Bài tiếp"
          title="Bài tiếp"
          onClick={() => onMedia("next")}
        >
          <SkipForward />
        </button>
        <div className="divider" aria-hidden="true" />
        <button
          type="button"
          className="ctrl-btn"
          aria-label="Giảm âm lượng"
          title="Giảm âm lượng"
          onClick={() => onMedia("down")}
        >
          <Volume1 />
        </button>
        <button
          type="button"
          className={"ctrl-btn" + (muted ? " muted" : "")}
          aria-label={muted ? "Mở tiếng" : "Tắt tiếng"}
          title={muted ? "Mở tiếng" : "Tắt tiếng"}
          onClick={() => onMedia("mute")}
        >
          <VolumeX />
        </button>
        <button
          type="button"
          className="ctrl-btn"
          aria-label="Tăng âm lượng"
          title="Tăng âm lượng"
          onClick={() => onMedia("up")}
        >
          <Volume2 />
        </button>
      </div>

      <aside>
        {native ? (
          <button
            className="metric-link"
            title="Mở biểu đồ hiệu năng"
            onClick={onHub}
          >
            <Cpu /> CPU <b>{Math.round(song.cpu)}%</b>
            <span />
            <MemoryStick /> RAM <b>{Math.round(song.ram)}%</b>
            <ChevronRight />
          </button>
        ) : (
          <>
            <button type="button" onClick={onOpenFiles}>
              <FolderOpen />
              {fileCount ? `Đổi nhạc (${fileCount})` : "Mở tệp nhạc"}
            </button>
            <button
              type="button"
              className={hasSyncedLyrics ? "accent-btn" : ""}
              onClick={onOpenLyrics}
            >
              <AlignLeft />
              Lời nhạc
            </button>
          </>
        )}
      </aside>
    </div>
  );
}
