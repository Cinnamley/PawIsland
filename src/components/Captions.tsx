import { useMemo, useRef, useLayoutEffect } from "react";
import { motion, AnimatePresence } from "motion/react";
import { AudioLines } from "lucide-react";
import { phrases, currentCaption } from "../utils/captions";
import { computeWordFillPercent } from "../utils/cinemaLayout";
import type { LyricLine, ActiveLyricState } from "../utils/lyrics";

export function Words({
  line,
  state,
  first = 0,
  last = line.words.length,
  calm = false,
}: {
  line: LyricLine;
  state: ActiveLyricState;
  first?: number;
  last?: number;
  calm?: boolean;
}) {
  if (!line.words.length) return <>{line.text}</>;
  const fillPct = computeWordFillPercent(state.wordProgress, calm);
  return (
    <>
      {line.words.slice(first, last).map((w, i) => {
        const n = first + i,
          active = n === state.wordIndex;
        return (
          <span
            key={n}
            className={
              "sing " +
              (active ? "lit" : n < state.wordIndex ? "sung" : "waiting")
            }
            data-word-active={active || undefined}
            style={
              active
                ? ({
                    "--fill": fillPct + "%",
                  } as React.CSSProperties)
                : undefined
            }
          >
            {w.text}
          </span>
        );
      })}
    </>
  );
}

export function usePhrase(
  line: LyricLine | undefined,
  index: number,
  compact = false,
) {
  const parts = useMemo(() => {
    if (!line) return [];
    const ctx = document.createElement("canvas").getContext("2d")!;
    ctx.font = compact
      ? '500 14.5px "Segoe UI Variable Display", "Segoe UI", system-ui, sans-serif'
      : '500 24px "Segoe UI Variable Display", "Segoe UI", system-ui, sans-serif';
    return phrases(line, (s) => ctx.measureText(s).width, compact ? 344 : 680);
  }, [line, compact]);
  return parts.find((p) => p.last > index) ?? parts.at(-1);
}

type Caption = NonNullable<ReturnType<typeof currentCaption>>;
export function LyricPill({
  caption,
  open,
  measure,
}: {
  caption: Caption;
  open: () => void;
  measure: (w: number) => void;
}) {
  const { line, state } = caption;
  const part = usePhrase(line, state.wordIndex, true)!;
  const ref = useRef<HTMLButtonElement>(null);
  useLayoutEffect(() => {
    const button = ref.current!;
    const observer = new ResizeObserver(() => measure(button.offsetWidth));
    observer.observe(button);
    measure(button.offsetWidth);
    return () => observer.disconnect();
  }, [measure]);
  return (
    <motion.button
      layout="size"
      ref={ref}
      layoutDependency={part.label}
      className="lyric-pill"
      type="button"
      onClick={open}
      title={line.text}
      aria-label={"Mở lời bài hát · " + part.label}
      data-testid="lyric-pill"
      initial={{ opacity: 0, scale: 0.84, y: -12 }}
      animate={{ opacity: 1, scale: 1, y: 0 }}
      exit={{ opacity: 0, scale: 0.92, y: -10, transition: { duration: 0.16 } }}
      transition={{ type: "spring", stiffness: 420, damping: 29 }}
    >
      <AudioLines />
      <span className="pill-line">
        <AnimatePresence initial={false} mode="popLayout">
          <motion.span
            key={state.lineIndex + ":" + part.first}
            initial={{ opacity: 0, y: 12, filter: "blur(3px)" }}
            animate={{ opacity: 1, y: 0, filter: "blur(0px)" }}
            exit={{ opacity: 0, y: -13, filter: "blur(3px)" }}
            transition={{ duration: 0.25, ease: [0.2, 0.7, 0.25, 1] }}
          >
            <Words
              line={line}
              state={state}
              first={part.first}
              last={part.last}
            />
          </motion.span>
        </AnimatePresence>
      </span>
    </motion.button>
  );
}
