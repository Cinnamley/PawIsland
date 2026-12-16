import { useState, useMemo, useLayoutEffect, useRef, memo } from "react";
import { Search, X, Bookmark, Crosshair } from "lucide-react";
import { simplify } from "../utils/verses";
import { formatDuration } from "../utils/petMood";
import type { LyricLine } from "../utils/lyrics";

export const VerseIndex = memo(function VerseIndex({
  lines,
  active,
  seek,
  close,
  shift,
  marks,
  mark,
  align,
}: {
  align: (start:number) => void;
  marks: number[];
  mark: (n: number) => void;
  lines: LyricLine[];
  active: number;
  seek?: (seconds: number) => void;
  close: () => void;
  shift: number;
}) {
  const [onlySaved, filterSaved] = useState(false);
  const [query, setQuery] = useState("");
  const list = useRef<HTMLDivElement>(null);
  const matches = useMemo(() => {
    const q = simplify(query);
    return lines
      .map((line, index) => ({ line, index }))
      .filter(
        ({ line }) =>
          line.text &&
          (!onlySaved || marks.includes(line.start)) &&
          (!q || simplify(line.text).includes(q)),
      );
  }, [query, lines, onlySaved, marks]);
  useLayoutEffect(() => {
    const el = list.current!;
    const current = el.querySelector<HTMLElement>('[aria-current="true"]');
    el.scrollTop =
      !query && current
        ? current.offsetTop - el.clientHeight / 2 + current.offsetHeight / 2
        : 0;
  }, [query, onlySaved]);
  const time = (line: LyricLine) => Math.max(0, line.start - shift / 1000);
  return (
    <div
      className="verse-index"
      onKeyDown={(e) => {
        if (e.key === "Escape") {
          e.stopPropagation();
          close();
        }
      }}
    >
      <div className="search-field">
        <Search />
        <input
          type="text"
          autoFocus
          placeholder="Tìm câu hát…"
          aria-label="Tìm câu hát"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          onKeyDown={(e) => {
            if (
              e.key === "Enter" &&
              !e.nativeEvent.isComposing &&
              matches.length
            )
              seek?.(time(matches[0].line));
          }}
        />
        <small>{matches.length} câu</small>
        <button
          type="button"
          title={onlySaved ? "Hiện mọi câu" : "Chỉ hiện câu đã lưu"}
          aria-pressed={onlySaved}
          onClick={() => filterSaved(!onlySaved)}
        >
          <Bookmark />
        </button>
        <button type="button" title="Trở về lời đang phát" onClick={close}>
          <X />
        </button>
      </div>
      <div ref={list} className="verse-rows">
        {matches.map(({ line, index }) => (
          <div key={index} className="index-row">
            <button
              type="button"
              aria-current={index === active}
              disabled={!seek}
              title={seek ? line.text : "Ứng dụng phát không hỗ trợ tua"}
              onClick={() => seek?.(time(line))}
            >
              <time>{formatDuration(time(line))}</time>
              <span>{line.text}</span>
            </button>
            <button type="button" className="mark" title="Căn câu này vào thời điểm đang phát"
              aria-label={"Căn lời " + line.text} onClick={() => align(line.start)}><Crosshair/></button>
            <button
              className="mark"
              title={
                marks.includes(line.start) ? "Bỏ đánh dấu" : "Đánh dấu câu"
              }
              aria-pressed={marks.includes(line.start)}
              onClick={() => mark(line.start)}
            >
              <Bookmark />
            </button>
          </div>
        ))}
        {!matches.length && (
          <p>
            {onlySaved && !query
              ? "Chưa đánh dấu câu nào"
              : "Không có câu nào khớp"}
          </p>
        )}
      </div>
    </div>
  );
});
