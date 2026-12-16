import { useEffect, useRef, useState } from "react";
import { timedLyrics, paperMoon } from "../utils/captions";
import { cleanSong, fetchRecordings, parseLrclibRecord, pickBestLrclibCandidate, type ParsedLyrics, type LrclibRecord } from "../utils/lyrics";
import { readLrc, recordingFor, removeLrc, saveLrc, type SongMatch } from "../utils/lyricLibrary";
import { timing } from "../utils/verses";

export type LyricsStatus = "idle" | "loading" | "ready" | "not_found" | "error" | "offline" | "choose";
type Result = {
  key: string;
  status: LyricsStatus;
  lyrics: ParsedLyrics | null;
  choices: LrclibRecord[];
  selected?: number;
  imported: boolean;
};
const empty: Result = {key: "", status: "idle", lyrics: null, choices: [], imported: false};

export function useSongLyrics(title: string, artist: string, seconds: number, sample: boolean,
                              online: boolean, flash: (msg: string) => void) {
  const key = JSON.stringify([title, artist]);
  const current = useRef(key);
  current.current = key;
  const duration = Number.isFinite(seconds) && seconds > 10 ? Math.round(seconds) : undefined;
  const [state, setState] = useState(empty);
  const [revision, reload] = useState(0);
  const [shift, setShift] = useState(0);
  const [selection, select] = useState<{key:string; value:SongMatch | null}>(() => ({key,value:recordingFor(key)}));
  const bypass = useRef(false);
  const pending = useRef(0);
  useEffect(() => {
    select(old => old.key === key ? old : {key, value:recordingFor(key)});
    setShift(timing(key));
    bypass.current = false;
  }, [key]);

  const match = selection.key === key ? selection.value : null;
  useEffect(() => {
    if (selection.key !== key) return;
    if (!title.trim()) { setState(empty); return; }
    const controller = new AbortController();
    const signal = controller.signal;
    const force = bypass.current;
    bypass.current = false;
    let timer = 0;
    const report = (patch: Partial<Result>) => {
      if (!signal.aborted && current.current === key) setState({...empty, key, ...patch});
    };
    const query = {title:match?.title ?? title, artist: match?.artist ?? artist, duration};
    async function search(attempt = 0) {
      if (signal.aborted) return;
      try {
        const choices = await fetchRecordings(query, signal, force || attempt > 0);
        if (signal.aborted) return;
        const best = match?.id !== undefined ? choices.find(x => x.id === match.id) :
          pickBestLrclibCandidate(choices, query);
        const lyrics = best ? parseLrclibRecord(best, duration) : null;
        report({choices, lyrics, status: lyrics ? "ready" : choices.length ? "choose" : "not_found", selected: best?.id});
      } catch {
        if (signal.aborted) return;
        report({status:"error"});
        if (attempt < 2) timer = window.setTimeout(() => void search(attempt + 1), attempt ? 45000 : 15000);
      }
    }
    async function open() {
      report({status:"loading"});
      const raw = await readLrc(key);
      if (signal.aborted) return;
      if (raw) {
        const lyrics = timedLyrics(raw, duration);
        report({lyrics, status: lyrics ? "ready" : "not_found", imported:true});
      } else if (sample && !match) {
        report({lyrics: timedLyrics(paperMoon, 42), status:"ready"});
      } else if (!online) {
        report({status:"offline"});
      } else await search();
    }
    void open();
    return () => { controller.abort(); window.clearTimeout(timer); };
  }, [key, selection, title, artist, duration, sample, online, revision]);

  const result = state.key === key ? state : empty;
  function adjust(value:number) {
    const safe = Math.round(Math.max(-120000, Math.min(120000, value)));
    timing(key, safe);
    if (key === current.current) setShift(safe);
  }
  function retry() { bypass.current = true; reload(n => n + 1); }
  function correct(next: SongMatch | null) {
    recordingFor(key, next);
    adjust(0);
    select({key, value:next});
    retry();
  }
  function pick(row: LrclibRecord) {
    const lyrics = parseLrclibRecord(row, duration);
    if (!lyrics) { flash("Bản này không có lời hợp lệ"); return false; }
    const choice = {title:match?.title ?? title, artist:match?.artist ?? artist, id:row.id};
    recordingFor(key, choice);
    select({key, value:choice});
    setState({...result, selected: row.id, lyrics, status:"ready"});
    adjust(0);
    return true;
  }
  async function load(file: File) {
    if (!title || file.size > 1500000) { flash("Tệp LRC tối đa 1,5 MB"); return; }
    const ticket = ++pending.current;
    try {
      const raw = new TextDecoder("utf-8", {fatal:true}).decode(await file.arrayBuffer());
      if (!timedLyrics(raw, duration)) throw Error();
      if (pending.current !== ticket) return;
      const saved = await saveLrc(key, raw);
      if (pending.current !== ticket) return;
      adjust(0);
      if (key === current.current) reload(n => n + 1);
      flash(saved ? "Đã lưu lời vào thư viện" : "Chỉ lưu lời trong phiên này");
    } catch { flash("Cần LRC UTF-8 có mốc thời gian"); }
  }
  async function forget(track: string) {
    await removeLrc(track);
    timing(track, 0);
    if (track === current.current) {
      setShift(0);
      reload(n => n + 1);
    }
    flash("Đã gỡ bản LRC trong ứng dụng");
  }
  return { ...result, key, online, retry, adjust, shift, load, pick, forget, correct,
    query: match ?? cleanSong(title,artist), modified: !!match, flash };
}

export type LyricLibrary = ReturnType<typeof useSongLyrics>;
