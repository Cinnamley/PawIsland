import {
  getActiveLyricState,
  parseLrc,
  type ParsedLyrics,
  type LyricLine,
} from "./lyrics";

export function timedLyrics(
  source: string,
  duration?: number,
): ParsedLyrics | null {
  const result = parseLrc(source, duration);
  if (!result.lines.some((l) => l.text.trim())) return null;
  return {
    mode: result.hasWordSync ? "word" : "line",
    source: "local",
    lines: result.lines,
    plainLines: [],
  };
}

export function currentCaption(lyrics: ParsedLyrics | null, time: number) {
  if (!lyrics?.lines.length || !Number.isFinite(time)) return null;
  const state = getActiveLyricState(lyrics, time);
  const line = lyrics.lines[state.lineIndex];
  if (state.inInterlude || !line?.text || time >= line.end) return null;
  return { state, line };
}

// Split long captions at word boundaries. Keep each phrase until the next one starts.
export function phrases(
  line: LyricLine,
  widthOf: (text: string) => number,
  maxWidth: number,
) {
  const result: { first: number; last: number; label: string }[] = [];
  let first = 0,
    label = "";
  line.words.forEach(({ text }, i) => {
    if (label.trim() && widthOf((label + text).trim()) > maxWidth) {
      result.push({ first, last: i, label: label.trim() });
      first = i;
      label = "";
    }
    label += text;
  });
  result.push({
    first,
    last: line.words.length,
    label: label.trim() || line.text,
  });
  return result;
}
export const paperMoon = `[00:00.00]<00:00.00>Gấp <00:00.42>một <00:00.96>vầng <00:01.41>trăng <00:02.16>bằng <00:02.72>giấy
[00:03.75]Thả lên trời đêm nay
[00:07.50]Mây trôi ngang ô cửa
[00:11.25]Chạm khẽ vào bàn tay
[00:15.00]Mình đi qua phố ngủ
[00:18.75]Nghe đèn vàng ngân nga
[00:22.50]
[00:25.00]Một vì sao bé xíu
[00:28.75]Đậu trên vai chúng ta
[00:32.50]Gấp một vầng trăng giấy
[00:36.25]Để dành ngày mưa xa
[00:40.00]`;
