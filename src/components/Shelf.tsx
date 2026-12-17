import { memo, useState, useEffect, useRef, useCallback } from "react";
import { invoke } from "@tauri-apps/api/core";
import { listen } from "@tauri-apps/api/event";
import {
  FolderOpen,
  Images,
  Plus,
  Check,
  Inbox,
  File,
  Film,
  Music,
  Image as Picture,
  X,
  GripVertical,
  ArrowDownToLine,
} from "lucide-react";
import "./shelf.css";
type Snapshot = { paths: string[]; revision: number };
export function useShelf(
  enabled: boolean,
  reveal: () => void,
  flash: (s: string) => void,
) {
  const [state, setState] = useState<Snapshot>({ paths: [], revision: 0 });
  const [media, tab] = useState(false);
  const [folder, select] = useState<string | null>(null);
  const [recent, list] = useState<string[]>([]);
  const [status, report] = useState("");
  const [incoming, enter] = useState(0);
  const [busy, lock] = useState(false);
  const update = useCallback((s: Snapshot) => {
    if (s?.paths) setState((old) => (old.revision > s.revision ? old : s));
  }, []);
  useEffect(() => {
    if (!enabled) return;
    const listeners = [
      listen<number>("shelf-hover", (ev) => enter(ev.payload)),
      listen<[Snapshot, number]>("shelf-drop", (ev) => {
        const [snapshot, n] = ev.payload;
        enter(0);
        update(snapshot);
        tab(false);
        reveal();
        flash(n ? "Đã thêm " + n + " tệp" : "Không có tệp mới");
      }),
    ];
    void Promise.all(listeners)
      .then(() => invoke<Snapshot>("shelf_list"))
      .then(update)
      .catch(() => flash("Không kết nối được khay"));
    return () =>
      listeners.forEach((l) => void l.then((fn) => fn()).catch(() => {}));
  }, [enabled, reveal, update, flash]);
  const forget = useCallback(
    (path: string) => {
      void invoke<Snapshot>("shelf_forget", { path })
        .then(update)
        .catch(() => flash("Không thể bỏ khỏi khay"));
    },
    [update, flash],
  );
  const drag = useCallback(
    async (path: string) => {
      lock(true);
      try {
        await invoke("shelf_drag", { path });
      } catch (err) {
        flash(typeof err === "string" ? err : "Không thể kéo tệp");
      } finally {
        lock(false);
      }
    },
    [flash],
  );
  useEffect(() => {
    if (!folder || !enabled) return;
    let live = true,
      timer = 0;
    async function refresh() {
      try {
        const paths = await invoke<string[]>("recent_list");
        if (live) {
          list(paths);
          report("");
        }
      } catch {
        if (live) {
          list([]);
          report("Không đọc được thư mục");
        }
      }
      if (live) timer = window.setTimeout(refresh, 4000);
    }
    void refresh();
    return () => {
      live = false;
      clearTimeout(timer);
    };
  }, [folder, enabled]);
  const choose = async () => {
    lock(true);
    try {
      const path = await invoke<string | null>("recent_choose");
      if (path && path !== folder) {
        list([]);
        report("Đang cập nhật…");
        select(path);
      }
    } catch (err) {
      flash(typeof err === "string" ? err : "Không chọn được thư mục");
    } finally {
      lock(false);
    }
  };
  const stop = async () => {
    lock(true);
    try {
      await invoke("recent_stop");
      select(null);
      list([]);
      report("");
    } catch {
      flash("Chưa tắt được Media gần đây");
    } finally {
      lock(false);
    }
  };
  const pin = useCallback(
    (path: string) => {
      void invoke<Snapshot>("shelf_pin", { path })
        .then((s) => {
          update(s);
          flash("Đã thêm vào khay");
        })
        .catch(() => flash("Không thêm được tệp"));
    },
    [update, flash],
  );
  return {
    paths: state.paths,
    incoming,
    busy,
    forget,
    drag,
    media,
    tab,
    folder,
    recent,
    status,
    choose,
    stop,
    pin,
  };
}
type Shelf = ReturnType<typeof useShelf>;
export function ShelfButton({
  label,
  active,
  count,
  click,
}: {
  label: string;
  active: boolean;
  count: number;
  click: () => void;
}) {
  return (
    <button
      type="button"
      className="tray-key"
      title={label}
      aria-pressed={active}
      aria-label={label}
      onClick={click}
    >
      <Inbox />
      {count > 0 && <b>{count > 99 ? "99+" : count}</b>}
    </button>
  );
}
export function DropHint({ count }: { count: number }) {
  return (
    <div className="drop-shelf" role="status">
      <ArrowDownToLine />
      Thả {count} tệp vào khay
    </div>
  );
}
const Tile = memo(function Tile({
  path,
  drag,
  forget,
  eager,
  media = false,
  pin,
  pinned,
}: {
  eager: boolean;
  media?: boolean;
  pin?: Shelf["pin"];
  pinned?: boolean;
  path: string;
  drag: Shelf["drag"];
  forget: Shelf["forget"];
}) {
  const name = path.split(/[\\/]/).at(-1) ?? path;
  const ext = name.includes(".") ? name.split(".").at(-1)!.toLowerCase() : "";
  const image = /^(png|jpe?g|gif|webp|bmp|ico)$/.test(ext);
  const Icon =
    image || /^(avif|heic|heif|tiff?)$/.test(ext)
      ? Picture
      : /^(mp3|flac|wav|ogg|m4a|aac|opus|wma|aiff|alac)$/.test(ext)
        ? Music
        : /^(mp4|mov|mkv|webm|avi|m4v|wmv|mpe?g|flv)$/.test(ext)
          ? Film
          : File;
  const [preview, show] = useState<string | null>(null);
  const tile = useRef<HTMLDivElement>(null);
  const start = useRef<{ x: number; y: number; id: number } | null>(null);
  useEffect(() => {
    if (media || !image || !tile.current) return;
    let live = true;
    let io: IntersectionObserver | undefined;
    const load = () => {
      io?.disconnect();
      void invoke<string | null>("shelf_thumb", { path })
        .then((s) => {
          if (live) show(s);
        })
        .catch(() => {});
    };
    // Rows above the fold can mount before the expanding island is measurable.
    if (eager) load();
    else {
      io = new IntersectionObserver(
        (entries) => {
          if (entries.some((e) => e.isIntersecting)) load();
        },
        { root: tile.current.parentElement, rootMargin: "70px 0px" },
      );
      io.observe(tile.current);
    }
    return () => {
      io?.disconnect();
      live = false;
    };
  }, [media, image, path, eager]);
  return (
    <div className="file-tile" ref={tile}>
      <div
        className="grip-zone"
        title={path}
        data-testid="drag-file"
        onPointerDown={(e) => {
          if (e.button !== 0 || !e.isPrimary) return;
          e.preventDefault();
          e.currentTarget.setPointerCapture(e.pointerId);
          start.current = { x: e.clientX, y: e.clientY, id: e.pointerId };
        }}
        onPointerMove={(e) => {
          const p = start.current;
          if (
            !p ||
            p.id !== e.pointerId ||
            !(e.buttons & 1) ||
            Math.hypot(e.clientX - p.x, e.clientY - p.y) < 5
          )
            return;
          start.current = null;
          e.currentTarget.releasePointerCapture(p.id);
          void drag(path);
        }}
        onPointerCancel={() => (start.current = null)}
        onPointerUp={() => (start.current = null)}
        onLostPointerCapture={() => (start.current = null)}
        onDragStart={(e) => e.preventDefault()}
      >
        <GripVertical className="file-grip" />
        <span className="file-icon">
          {preview ? <img alt="" draggable={false} src={preview} /> : <Icon />}
        </span>
        <span className="file-label">
          <b dir="auto">{name}</b>
          <small>{path.slice(0, -name.length)}</small>
        </span>
      </div>
      {media ? (
        <button
          title={pinned ? "Đã có trong khay" : "Thêm vào khay"}
          disabled={pinned}
          onClick={() => pin?.(path)}
        >
          {pinned ? <Check /> : <Plus />}
        </button>
      ) : (
        <button
          title="Bỏ khỏi khay"
          aria-label={"Bỏ khỏi khay · " + name}
          onClick={() => forget(path)}
        >
          <X />
        </button>
      )}
    </div>
  );
});
export function ShelfView({
  overlay,
  shelf: s,
  notice,
}: {
  overlay: boolean;
  shelf: Shelf;
  notice: string;
}) {
  const files = s.media ? s.recent : s.paths;
  const hint = s.media
    ? s.folder
      ? "30 tệp mới nhất · Kéo để dùng hoặc bấm + để thêm vào khay."
      : "Tắt mặc định. Chỉ theo dõi trong phiên này."
    : "Khay chỉ giữ đường dẫn. Bỏ khỏi khay không xóa tệp gốc.";
  return (
    <div className="shelf-view">
      <div className="shelf-tabs">
        <button
          className={!s.media ? "chosen" : ""}
          aria-pressed={!s.media}
          onClick={() => s.tab(false)}
        >
          Khay file <b>{s.paths.length}</b>
        </button>
        <button
          className={s.media ? "chosen" : ""}
          aria-pressed={s.media}
          onClick={() => s.tab(true)}
        >
          Media gần đây {s.folder && <b>{s.recent.length}</b>}
        </button>
      </div>
      {s.media && s.folder && (
        <div className="watch-controls">
          <FolderOpen />
          <span title={s.folder}>{s.folder}</span>
          <button disabled={s.busy} onClick={s.choose}>
            Đổi thư mục
          </button>
          <button disabled={s.busy} onClick={s.stop}>
            Tắt
          </button>
        </div>
      )}
      {files.length ? (
        <div key={String(s.media)} className="file-list">
          {files.map((path, index) => (
            <Tile
              key={path}
              eager={index < 4}
              path={path}
              drag={s.drag}
              forget={s.forget}
              media={s.media}
              pin={s.pin}
              pinned={s.media && s.paths.includes(path)}
            />
          ))}
        </div>
      ) : !s.media ? (
        <div className="file-empty">
          <Inbox />
          <b>{overlay ? "Thả tệp từ Explorer vào đảo" : "Mở Media gần đây để thêm tệp vào khay"}</b>
          <span>Kéo từng tệp từ đây sang nơi cần dùng.</span>
        </div>
      ) : (
        <div className="file-empty">
          <Images />
          {s.folder ? (
            <b>{s.status || "Chưa có ảnh, video hoặc nhạc"}</b>
          ) : (
            <>
              <b>Ảnh, video và nhạc mới</b>
              <span>Chỉ xem danh sách trong một thư mục. Không tự mở tệp.</span>
              <button disabled={s.busy} onClick={s.choose}>
                <FolderOpen /> Chọn thư mục
              </button>
            </>
          )}
        </div>
      )}
      <div className="file-foot" role="status">
        {notice || hint}
      </div>
    </div>
  );
}
