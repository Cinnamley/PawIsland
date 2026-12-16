import { useState, useEffect } from "react";
import { Check, FileMusic, RotateCcw, Search, Trash2, X } from "lucide-react";
import { libraryTracks } from "../utils/lyricLibrary";
import { recordingMode } from "../utils/lyrics";
import { formatDuration } from "../utils/petMood";
import type { LyricLibrary } from "./useSongLyrics";

export function LyricLibraryView({library, close}: {library: LyricLibrary; close: () => void}) {
  const [tab, setTab] = useState<"match"|"files">(library.imported || !library.online ? "files" : "match");
  const [title, setTitle] = useState(library.query.title);
  const [artist, setArtist] = useState(library.query.artist);
  const [items, setItems] = useState<Awaited<ReturnType<typeof libraryTracks>>>([]);
  const [remove, setRemove] = useState("");
  const [failed, setFailed] = useState(false);
  useEffect(() => {
    let live = true;
    libraryTracks().then(rows => { if (live) setItems(rows); }).catch(() => { if (live) setFailed(true); });
    return () => { live = false; };
  }, [library.imported]);
  const disabled = library.imported || !library.online;
  const message = library.imported ? "Gỡ LRC của bài này để tìm lời trực tuyến." :
    !library.online ? "Bật LRCLIB trong Tuỳ chỉnh → Nhạc để tìm lời." :
    library.status === "loading" ? "Đang tìm trên LRCLIB…" :
    library.status === "error" ? "Không kết nối được LRCLIB. Bấm tìm để thử lại." :
    library.status === "not_found" ? "Thử bỏ tên kênh hoặc sửa tên bài." : "Nhập tên bài và nghệ sĩ để chọn bản thu.";
  return <div className="lyric-library" onKeyDown={e => { if(e.key === "Escape") { e.stopPropagation(); close(); } }}>
    <div className="lib-nav">
      <button type="button" aria-pressed={tab === "match"} onClick={() => setTab("match")}>Bản thu</button>
      <button type="button" aria-pressed={tab === "files"} onClick={() => setTab("files")}>LRC đã lưu · {items.length}</button>
      <button type="button" aria-label="Đóng thư viện" onClick={close}><X/></button>
    </div>
    {tab === "match" ? <>
      <form onSubmit={e => {
        e.preventDefault();
        if (title.trim() && !disabled) library.correct({title:title.trim(), artist:artist.trim()});
      }}>
        <input aria-label="Tên bài để tìm lời" placeholder="Tên bài" maxLength={220} disabled={disabled}
          value={title} onChange={e => setTitle(e.target.value)}/>
        <input aria-label="Nghệ sĩ để tìm lời" placeholder="Nghệ sĩ" maxLength={220} disabled={disabled}
          value={artist} onChange={e => setArtist(e.target.value)}/>
        <button type="submit" disabled={!title.trim() || disabled} title="Tìm trên LRCLIB" aria-label="Tìm trên LRCLIB"><Search/></button>
        {library.modified && <button type="button" title="Dùng tên gốc" aria-label="Dùng tên gốc"
          onClick={() => {library.correct(null);close();}}><RotateCcw/></button>}
      </form>
      <div className="lib-list">
        {library.choices.map(row => <button className="lib-song" type="button" key={row.id}
          title={[row.trackName, row.artistName, row.albumName].filter(Boolean).join(" · ")}
          aria-pressed={library.selected === row.id} onClick={() => { if (library.pick(row)) close(); }}>
          <span>{row.trackName || row.name} · {row.artistName || "Chưa rõ"}</span>
          <small>{recordingMode(row)}</small>
          <time>{row.duration ? formatDuration(row.duration) : "–:––"}</time>
        </button>)}
        {!library.choices.length && <p role="status">{message}</p>}
      </div>
    </> : <div className="lib-list">
      {items.map(item => <div className="lib-file" key={item.key} aria-current={item.key===library.key}>
        <FileMusic/>
        <span title={item.title + " · " + item.artist}>{item.title}{item.artist && " · " + item.artist}</span>
        {remove === item.key ? <>
          <button className="lib-delete" type="button" onClick={async() => {
            try {
              await library.forget(item.key);
              setItems(old => old.filter(entry => entry.key !== item.key));
              setRemove("");
            } catch { library.flash("Không gỡ được lời"); }
          }}><Check/> Gỡ LRC</button>
          <button type="button" aria-label="Hủy gỡ lời" onClick={() => setRemove("")}><X/></button>
        </> : <button type="button" aria-label={"Gỡ lời " + item.title} title="Chỉ gỡ bản lưu trong PawIsland"
          onClick={() => setRemove(item.key)}><Trash2/></button>}
      </div>)}
      {!items.length && <p>{failed ? "Thư viện chưa khả dụng" : "Bấm biểu tượng thư mục để nạp LRC cho bài đang phát."}</p>}
    </div>}
  </div>;
}
