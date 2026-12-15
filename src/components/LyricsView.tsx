import { Timeline } from "./Timeline";
import { useEffect, useCallback, useMemo, useRef, useState } from "react";
import { VerseIndex } from "./VerseIndex";
import { loopRange, marksFor } from "../utils/verses";
import { Words, usePhrase } from "./Captions";
import { motion, AnimatePresence } from "motion/react";
import {
  Play,
  Pause,
  RotateCw,
  Captions,
  FolderOpen,
  Minus,
  Plus,
  Music2,
  Search,
  Repeat1,
  SlidersHorizontal,
  X,
} from "lucide-react";
import type { MediaSnapshot } from "./MediaView";
import { formatDuration } from "../utils/petMood";
import {
  getActiveLyricState,
  type LyricLine,
  type ParsedLyrics,
} from "../utils/lyrics";

export type LyricsStatus = "idle" | "loading" | "ready" | "not_found" | "error";

interface LyricsViewProps {
  shift: number;
  onShift: (n: number) => void;
  pill: boolean;
  togglePill: () => void;
  onLoadLrc: (file: File) => void;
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
  if (lyrics.source === "local") return "LRC";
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
    const startPos =
      nextLineIndex < 0 || nextPos === -1 ? vocal.length : nextPos;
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
  shift,
  onShift,
  pill,
  togglePill,
  onLoadLrc,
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
  const file = useRef<HTMLInputElement>(null);
  const active = isSynced
    ? getActiveLyricState(lyrics, playbackTime + shift / 1000)
    : null;
  const current = lyrics?.lines[active?.lineIndex ?? -1];
  const phrase = usePhrase(current, active?.wordIndex ?? 0);

  const hasTimeline = Number.isFinite(song.duration) && song.duration > 0;
  const ratio = hasTimeline
    ? Math.max(0, Math.min(1, playbackTime / song.duration))
    : 0;
  const canSeek = (!native || !!song.seekable) && hasTimeline;
  const sourceLabel = getSourceLabel(status, lyrics);
  const nextLine = lyrics?.lines[active?.nextLineIndex ?? -1];

  const markKey = JSON.stringify([song.title, song.artist]);
  const [marks, setMarks] = useState(() => marksFor(markKey));
  const mark = useCallback(
    (start: number) => {
      const next = marks.includes(start)
        ? marks.filter((t) => t !== start)
        : [...marks, start];
      setMarks(next);
      marksFor(markKey, next);
    },
    [markKey, marks],
  );
  const [browse, setBrowse] = useState(false);
  const [trim, setTrim] = useState(false);
  const [loop, setLoop] = useState<LyricLine | null>(null);
  const lastJump = useRef(-Infinity);
  const range = loop && loopRange(loop, shift, song.duration);
  const canRepeat =
    canSeek &&
    current &&
    !active?.inInterlude &&
    !!loopRange(current, shift, song.duration);
  const callback = useRef(onSeekTime);
  callback.current = onSeekTime;
  const jump = useCallback((seconds: number) => {
    setLoop(null);
    setBrowse(false);
    callback.current(seconds);
  }, []);
  const closeIndex = useCallback(() => setBrowse(false), []);
  useEffect(() => {
    setLoop(null);
    setBrowse(false);
    setTrim(false);
  }, [lyrics, canSeek]);
  useEffect(() => {
    if (loop && !range) {
      setLoop(null);
      return;
    }
    if (!range || !song.playing || !canSeek) return;
    if (performance.now() - lastJump.current < 650) return;
    if (playbackTime < range.start - 0.4 || playbackTime > range.end + 0.65) {
      setLoop(null);
    } else if (playbackTime >= range.end - 0.055) {
      lastJump.current = performance.now();
      onSeekTime(range.start);
    }
  }, [
    range?.start,
    range?.end,
    song.playing,
    canSeek,
    playbackTime,
    onSeekTime,
  ]);
  const visibleSlots = useMemo(
    () =>
      isSynced && lyrics && active
        ? selectWindowSlots(
            lyrics.lines,
            active.lineIndex,
            active.nextLineIndex,
            active.inInterlude,
          )
        : [],
    [lyrics, active?.lineIndex, active?.nextLineIndex, active?.inInterlude],
  );

  return (
    <div className="lyrics-view" data-testid="lyrics-view">
      <div className="lyrics-head">
        {song.artwork ? <img src={song.artwork} alt="" /> : <Music2 />}
        <span className="lyrics-title" title={song.title || undefined}>
          {song.title || "Lời bài hát"}
          {song.artist && <em> · {song.artist}</em>}
        </span>
        {isSynced && (
          <button
            className="verse-search"
            aria-pressed={browse}
            title="Tìm trong lời bài hát"
            onClick={() => {
              setTrim(false);
              setBrowse((v) => !v);
            }}
          >
            <Search />
          </button>
        )}
        <input
          ref={file}
          hidden
          type="file"
          accept=".lrc"
          onChange={(e) => {
            const f = e.target.files?.[0];
            if (f) onLoadLrc(f);
            e.target.value = "";
          }}
        />
        <button
          title="Mở tệp lời .lrc"
          disabled={!song.title}
          onClick={() => file.current?.click()}
        >
          <FolderOpen />
        </button>
        <button
          className="pill-switch"
          aria-pressed={pill}
          onClick={togglePill}
          title={pill ? "Tắt lời nổi khi thu gọn" : "Bật lời nổi khi thu gọn"}
        >
          <Captions />
        </button>
      </div>
      <div className="lyrics-stage" data-testid="lyrics-stage">
        {browse && lyrics && isSynced ? (
          <VerseIndex
            lines={lyrics.lines}
            shift={shift}
            active={active?.lineIndex ?? -1}
            seek={canSeek ? jump : undefined}
            close={closeIndex}
            marks={marks}
            mark={mark}
          />
        ) : !song.title ? (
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
          <div className="reel">
            <AnimatePresence initial={false}>
              {active.inInterlude && (
                <motion.div
                  className="interlude"
                  key="rest"
                  aria-label="Đoạn dạo"
                  data-testid="lyric-interlude"
                  initial={{ opacity: 0 }}
                  animate={{ opacity: 1 }}
                  exit={{ opacity: 0 }}
                >
                  {[0, 1, 2].map((i) => (
                    <i
                      key={i}
                      className={
                        active.interludeProgress >= (i + 0.3) / 3 ? "lit" : ""
                      }
                    />
                  ))}
                  <span>
                    {nextLine
                      ? "Vào lời sau " +
                        Math.max(
                          1,
                          Math.ceil(
                            nextLine.start - playbackTime - shift / 1000,
                          ),
                        ) +
                        "s"
                      : "Đoạn kết"}
                  </span>
                </motion.div>
              )}
              {visibleSlots
                .filter((slot) => slot.role !== "far")
                .map((slot) => {
                  const now = slot.role === "current";
                  const y = now ? 0 : slot.role === "past" ? -54 : 54;
                  return (
                    <motion.button
                      type="button"
                      key={slot.originalIndex}
                      className={"verse " + slot.role}
                      disabled={!canSeek}
                      data-lyric-active={now ? "true" : undefined}
                      initial={{ opacity: 0, y: y + 14 }}
                      animate={{
                        y,
                        opacity: now ? 1 : slot.role === "past" ? 0.45 : 0.64,
                        scale: now ? 1 : 0.97,
                        filter: now || calm ? "blur(0px)" : "blur(.6px)",
                      }}
                      exit={{
                        opacity: 0,
                        y: y - 16,
                        transition: { duration: 0.13 },
                      }}
                      transition={{
                        duration: calm ? 0.3 : 0.43,
                        ease: [0.23, 0.85, 0.28, 1],
                      }}
                      onClick={() =>
                        jump(Math.max(0, slot.line.start - shift / 1000))
                      }
                    >
                      {now ? (
                        <span
                          key={phrase?.first}
                          className="lead"
                          style={{
                            fontSize:
                              (phrase?.label.length ?? 0) > 45 ? 21 : undefined,
                          }}
                        >
                          <Words
                            line={slot.line}
                            state={active}
                            first={phrase?.first}
                            last={phrase?.last}
                          />
                        </span>
                      ) : (
                        <span>{slot.line.text}</span>
                      )}
                    </motion.button>
                  );
                })}
            </AnimatePresence>
          </div>
        ) : (
          <div className="lyrics-empty">Chưa có lời bài hát</div>
        )}
      </div>

      <div className="lyrics-foot">
        {trim && (
          <div className="trim-panel">
            <span className="lyrics-meta" data-testid="lyrics-source">
              {sourceLabel}
              <small>
                {current?.hasNativeWordTiming
                  ? "Mốc từ gốc"
                  : current?.text
                    ? "Mốc từ ước tính"
                    : "Căn lời theo bài"}
              </small>
            </span>
            <div className="sync-trim">
              <button
                title="Hiện lời muộn hơn 0,1 giây"
                disabled={!isSynced || shift <= -5000}
                onClick={() => onShift(shift - 100)}
              >
                <Minus />
              </button>
              <button
                title="Đặt lại độ lệch lời"
                disabled={!isSynced}
                onClick={() => onShift(0)}
              >
                {shift > 0 ? "+" : ""}
                {(shift / 1000).toFixed(1)}s
              </button>
              <button
                title="Hiện lời sớm hơn 0,1 giây"
                disabled={!isSynced || shift >= 5000}
                onClick={() => onShift(shift + 100)}
              >
                <Plus />
              </button>
            </div>
            <button title="Đóng căn lời" onClick={() => setTrim(false)}>
              <X />
            </button>
          </div>
        )}
        <button
          type="button"
          className="lyrics-play"
          aria-label={song.playing ? "Tạm dừng" : "Phát"}
          title={song.playing ? "Tạm dừng" : "Phát"}
          onClick={onTogglePlay}
        >
          {song.playing ? <Pause /> : <Play />}
        </button>

        <Timeline
          key={song.title + ":" + song.artist}
          ratio={ratio}
          duration={song.duration}
          enabled={canSeek}
          seek={(r) => jump(r * song.duration)}
          preview={
            isSynced
              ? (seconds) => {
                  const state = getActiveLyricState(
                    lyrics,
                    seconds + shift / 1000,
                  );
                  return state.inInterlude
                    ? "Đoạn nhạc dạo"
                    : lyrics?.lines[state.lineIndex]?.text;
                }
              : undefined
          }
        />

        <span className="lyrics-time">
          {hasTimeline ? formatDuration(playbackTime) : "--:--"}
        </span>
        <button
          className="repeat-line"
          title={
            loop
              ? "Tắt lặp câu"
              : canSeek
                ? "Lặp câu đang hát"
                : "Ứng dụng phát không hỗ trợ tua"
          }
          disabled={!loop && !canRepeat}
          aria-pressed={!!loop}
          onClick={() => {
            lastJump.current = -Infinity;
            setLoop(loop ? null : (current ?? null));
          }}
        >
          <Repeat1 />
        </button>
        <button
          className="trim-toggle"
          aria-pressed={trim}
          title="Căn thời gian lời"
          disabled={!isSynced}
          onClick={() => {
            setBrowse(false);
            setTrim((v) => !v);
          }}
        >
          <SlidersHorizontal />
        </button>
      </div>
    </div>
  );
}
