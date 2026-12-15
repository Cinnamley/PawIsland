import { useState, useEffect } from "react";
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
  Disc3,
  AlignLeft,
} from "lucide-react";
import { formatDuration } from "../utils/petMood";

export interface MediaSnapshot {
  title: string;
  artist: string;
  cpu: number;
  ram: number;
  playing: boolean;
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
  const canSeek = !native && hasTimeline;

  return (
    <div className="media-view">
      <div className="track-row">
        <div className={"cover" + (song.playing ? " active" : "")} aria-hidden="true">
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
                <Disc3 className={song.playing ? "spin" : ""} />
              </motion.span>
            )}
          </AnimatePresence>
        </div>
        <div className="track" title={song.title || undefined}>
          <strong>
            {song.title || (native ? "Chưa có bài hát" : "Chọn một bài hát")}
          </strong>
          <span>
            {song.artist ||
              (native ? "Âm thanh hệ thống" : "Kéo thả hoặc mở tệp nhạc")}
          </span>
        </div>
      </div>

      <div className="timeline">
        <button
          type="button"
          className={"progress-bar" + (canSeek ? " seekable" : "")}
          aria-label="Tiến trình bài hát"
          disabled={!canSeek}
          onClick={(e) => {
            if (!canSeek) return;
            const rect = e.currentTarget.getBoundingClientRect();
            if (rect.width <= 0) return;
            onSeek(Math.max(0, Math.min(1, (e.clientX - rect.left) / rect.width)));
          }}
        >
          <span className="progress-track">
            <span
              className="progress-fill"
              style={{ width: `${ratio * 100}%` }}
            />
          </span>
          {canSeek && (
            <span
              className="progress-thumb"
              style={{ left: `${ratio * 100}%` }}
            />
          )}
        </button>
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
          <>
            <span>CPU {Math.round(song.cpu)}%</span>
            <span className="sep" aria-hidden="true">·</span>
            <span>RAM {Math.round(song.ram)}%</span>
          </>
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
