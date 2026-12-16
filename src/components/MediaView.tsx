import { Timeline } from "./Timeline";
import { useRef, useLayoutEffect } from "react";
import { motion } from "motion/react";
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
  AudioLines,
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
    if (window.matchMedia("(prefers-reduced-motion: reduce)").matches) {
      el.classList.add("shorten");
      return () => el.classList.remove("shorten");
    }
    el.classList.add("marquee");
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
    return () => {
      anim.cancel();
      el.classList.remove("marquee");
    };
  }, [name]);
  return (
    <strong ref={ref} className="song-name">
      <b>{name}</b>
    </strong>
  );
}

export interface MediaSnapshot {
  session?: number;
  source?: string;
  players?: string[];
  cover?: number;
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
  lyric?: string;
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
  lyric,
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
  const hasTimeline = Number.isFinite(song.duration) && song.duration > 0;
  const ratio = hasTimeline
    ? Math.max(0, Math.min(1, song.position / song.duration))
    : 0;
  const canSeek = (!native || !!song.seekable) && hasTimeline;

  return (
    <div className="media-view">
      <div className="track-row">
        {!song.title && (
          <div className="cover" aria-hidden="true">
            <i className="vinyl">
              <PawPrint />
            </i>
          </div>
        )}
        <motion.div
          key={song.title + song.artist}
          initial={{ opacity: 0, y: 6 }}
          animate={{ opacity: 1, y: 0 }}
          className="track"
          title={song.title || undefined}
        >
          {song.title && (
            <small className="play-state">
              {song.playing ? "Đang phát" : "Tạm dừng"}
            </small>
          )}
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
          song.title ? (
            <button
              className="line-preview"
              onClick={onOpenLyrics}
              title="Mở lời bài hát"
            >
              <AudioLines />
              <span>
                <motion.b
                  key={lyric}
                  initial={{ y: 7, opacity: 0 }}
                  animate={{ y: 0, opacity: 1 }}
                >
                  {lyric || (hasSyncedLyrics ? "Đoạn nhạc dạo" : "Lời bài hát")}
                </motion.b>
              </span>
              <ChevronRight />
            </button>
          ) : (
            <button className="metric-link" onClick={onHub}>
              Hiệu năng <span /> CPU {Math.round(song.cpu)}% · RAM{" "}
              {Math.round(song.ram)}% <ChevronRight />
            </button>
          )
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
