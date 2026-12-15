import { motion } from "motion/react";
import { Play, Pause, RotateCw } from "lucide-react";
import type { MediaSnapshot } from "./MediaView";
import { formatDuration } from "../utils/petMood";
import {
  getActiveLyricState,
  type LyricLine,
  type ParsedLyrics,
} from "../utils/lyrics";

export type LyricsStatus = "idle" | "loading" | "ready" | "not_found" | "error";

interface LyricsViewProps {
  native: boolean;
  song: MediaSnapshot;
  playbackTime: number;
  lyrics: ParsedLyrics | null;
  status: LyricsStatus;
  calm: boolean;
  onTogglePlay: () => void;
  onSeekTime: (seconds: number) => void;
  onRetry: () => void;
}

function getSourceLabel(
  status: LyricsStatus,
  lyrics: ParsedLyrics | null,
): string {
  if (status === "loading") return "Đang tìm...";
  if (!lyrics) return "LRCLIB";
  if (lyrics.mode === "word") return "LRCLIB · Từng từ";
  if (lyrics.mode === "line") return "LRCLIB · Đồng bộ";
  if (lyrics.mode === "plain") return "LRCLIB · Chữ";
  return "Nhạc không lời";
}

interface VisibleSlot {
  line: LyricLine;
  originalIndex: number;
  role: "past" | "current" | "upcoming" | "far";
}

function selectWindowSlots(
  lines: LyricLine[],
  activeLineIndex: number,
  nextLineIndex: number,
  inInterlude: boolean,
): VisibleSlot[] {
  const vocal: Array<{ line: LyricLine; idx: number }> = [];
  for (let i = 0; i < lines.length; i++) {
    if (lines[i].text.length > 0) vocal.push({ line: lines[i], idx: i });
  }
  if (!vocal.length) return [];

  if (inInterlude) {
    const nextPos = vocal.findIndex((v) => v.idx >= nextLineIndex);
    const startPos = nextPos === -1 ? Math.max(0, vocal.length - 2) : nextPos;
    const slots: VisibleSlot[] = [];
    if (startPos > 0) {
      slots.push({
        line: vocal[startPos - 1].line,
        originalIndex: vocal[startPos - 1].idx,
        role: "past",
      });
    }
    for (let k = 0; k < 2 && startPos + k < vocal.length; k++) {
      slots.push({
        line: vocal[startPos + k].line,
        originalIndex: vocal[startPos + k].idx,
        role: k === 0 ? "upcoming" : "far",
      });
    }
    return slots;
  }

  const pos = vocal.findIndex((v) => v.idx === activeLineIndex);
  const center = pos === -1 ? 0 : pos;
  const slots: VisibleSlot[] = [];

  if (center > 0) {
    slots.push({
      line: vocal[center - 1].line,
      originalIndex: vocal[center - 1].idx,
      role: "past",
    });
  }
  slots.push({
    line: vocal[center].line,
    originalIndex: vocal[center].idx,
    role: "current",
  });
  if (center + 1 < vocal.length) {
    slots.push({
      line: vocal[center + 1].line,
      originalIndex: vocal[center + 1].idx,
      role: "upcoming",
    });
  }
  if (center === 0 && center + 2 < vocal.length) {
    slots.push({
      line: vocal[center + 2].line,
      originalIndex: vocal[center + 2].idx,
      role: "far",
    });
  }
  return slots;
}

export function LyricsView({
  native,
  song,
  playbackTime,
  lyrics,
  status,
  calm,
  onTogglePlay,
  onSeekTime,
  onRetry,
}: LyricsViewProps) {
  const isSynced =
    lyrics !== null && (lyrics.mode === "word" || lyrics.mode === "line");
  const active = isSynced ? getActiveLyricState(lyrics, playbackTime) : null;

  const hasTimeline = Number.isFinite(song.duration) && song.duration > 0;
  const ratio = hasTimeline
    ? Math.max(0, Math.min(1, playbackTime / song.duration))
    : 0;
  const canSeek = !native && hasTimeline;
  const sourceLabel = getSourceLabel(status, lyrics);

  const visibleSlots =
    isSynced && lyrics && active
      ? selectWindowSlots(
          lyrics.lines,
          active.lineIndex,
          active.nextLineIndex,
          active.inInterlude,
        )
      : [];

  const windowKey = active
    ? `${active.inInterlude ? "i" : "l"}-${active.lineIndex}-${active.nextLineIndex}`
    : "empty";

  return (
    <div className="lyrics-view" data-testid="lyrics-view">
      <div className="lyrics-head">
        <span className="lyrics-title" title={song.title || undefined}>
          {song.title || "Lời bài hát"}
        </span>
        <span
          className={
            "lyrics-meta" +
            (lyrics?.mode === "word" || lyrics?.mode === "line" ? " synced" : "")
          }
          data-testid="lyrics-source"
        >
          {sourceLabel}
        </span>
      </div>

      <div className="lyrics-stage" data-testid="lyrics-stage">
        {!song.title ? (
          <div className="lyrics-empty">Phát nhạc để đồng bộ lời từ LRCLIB</div>
        ) : status === "loading" ? (
          <div className="lyrics-empty">Đang tìm lời trên LRCLIB...</div>
        ) : status === "error" || status === "not_found" ? (
          <div className="lyrics-empty">
            <span>
              {status === "error"
                ? "Không kết nối được LRCLIB"
                : "Chưa có lời đồng bộ cho bài này"}
            </span>
            <button type="button" className="lyrics-retry" onClick={onRetry}>
              <RotateCw />
              Thử lại
            </button>
          </div>
        ) : lyrics?.mode === "instrumental" ? (
          <div className="lyrics-empty">Bản nhạc không lời</div>
        ) : lyrics?.mode === "plain" ? (
          <div className="lyrics-plain-scroll">
            {lyrics.plainLines.map((line, i) => (
              <p key={i} className="lyric-line plain">
                {line}
              </p>
            ))}
          </div>
        ) : isSynced && lyrics && active ? (
          <motion.div
            key={windowKey}
            className="lyrics-window"
            initial={calm ? { opacity: 0.78 } : { opacity: 0.65, y: 7 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: calm ? 0.16 : 0.24, ease: [0.22, 1, 0.36, 1] }}
          >
            {active.inInterlude && (
              <div
                className="interlude"
                aria-label="Đoạn dạo"
                data-testid="lyric-interlude"
              >
                {[0, 1, 2].map((dot) => {
                  const lit = active.interludeProgress >= (dot + 0.35) / 3;
                  return <i key={dot} className={lit ? "lit" : ""} />;
                })}
              </div>
            )}

            {visibleSlots.map((slot) => {
              const isCurrent = slot.role === "current";
              const lineClass =
                "lyric-line " + slot.role + (canSeek ? " clickable" : "");

              const content = isCurrent ? (
                slot.line.words.map((w, wi) => {
                  const isWordPast = wi < active.wordIndex;
                  const isWordActive = wi === active.wordIndex;
                  const pct = Math.round(active.wordProgress * 100);
                  return (
                    <span
                      key={wi}
                      className={
                        "lw" +
                        (isWordPast
                          ? " past"
                          : isWordActive
                            ? calm
                              ? " active calm"
                              : " active"
                            : " next")
                      }
                      style={
                        isWordActive
                          ? ({
                              "--wp": `${pct}%`,
                            } as React.CSSProperties)
                          : undefined
                      }
                      data-word-active={isWordActive ? "true" : undefined}
                    >
                      {w.text}
                    </span>
                  );
                })
              ) : (
                slot.line.text
              );

              if (canSeek) {
                return (
                  <button
                    key={slot.originalIndex}
                    type="button"
                    className={lineClass}
                    data-lyric-active={isCurrent ? "true" : undefined}
                    onClick={() => onSeekTime(slot.line.start)}
                  >
                    {content}
                  </button>
                );
              }

              return (
                <p
                  key={slot.originalIndex}
                  className={lineClass}
                  data-lyric-active={isCurrent ? "true" : undefined}
                >
                  {content}
                </p>
              );
            })}
          </motion.div>
        ) : (
          <div className="lyrics-empty">Chưa có lời bài hát</div>
        )}
      </div>

      <div className="lyrics-foot">
        <button
          type="button"
          className="lyrics-play"
          aria-label={song.playing ? "Tạm dừng" : "Phát"}
          title={song.playing ? "Tạm dừng" : "Phát"}
          onClick={onTogglePlay}
        >
          {song.playing ? <Pause /> : <Play />}
        </button>

        <button
          type="button"
          className={"progress-bar" + (canSeek ? " seekable" : "")}
          aria-label="Tiến trình bài hát"
          disabled={!canSeek}
          onClick={(e) => {
            if (!canSeek) return;
            const rect = e.currentTarget.getBoundingClientRect();
            if (rect.width <= 0) return;
            const r = Math.max(
              0,
              Math.min(1, (e.clientX - rect.left) / rect.width),
            );
            onSeekTime(r * song.duration);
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

        <span className="lyrics-time">
          {hasTimeline ? formatDuration(playbackTime) : "--:--"}
        </span>
      </div>
    </div>
  );
}
