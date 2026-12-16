import { useEffect, useSyncExternalStore } from "react";
import { check, type Update } from "@tauri-apps/plugin-updater";

declare const __PAW_SIGNED__: boolean;
const listeners = new Set<() => void>();
let pending: Update | null = null;
let busy = false;
let ready = false;
let status = "";
let announce = (_message: string) => {};
const enabled = (key: string) => localStorage.getItem(key) !== "off";
const notify = (message: string) => {
  status = message;
  listeners.forEach(fn => fn());
};

async function download(update: Update) {
  let bytes = 0, total = 0;
  notify("Đang tải…");
  await update.download(event => {
    if (event.event === "Started") total = event.data.contentLength ?? 0;
    if (event.event === "Progress") {
      bytes += event.data.chunkLength;
      if (total) notify("Đang tải · " + Math.floor(100 * bytes / total) + "%");
    }
  }, { timeout: 120000 });
  ready = true;
  notify("Sẵn sàng · " + update.version);
  announce("Bản mới · Hệ thống");
}

async function refresh(manual = false) {
  if (busy || (!manual && !enabled("autoCheck"))) return;
  busy = true;
  const oldStatus = status;
  notify("Đang kiểm tra…");
  try {
    const found = await check({ timeout: 15000 });
    if (!found) {
      await pending?.close();
      pending = null;
      ready = false;
      notify("Đã dùng bản mới nhất");
      return;
    }
    if (pending?.version === found.version) {
      await found.close();
      notify(ready ? "Sẵn sàng · " + pending.version : "Có bản " + pending.version);
    } else {
      await pending?.close();
      pending = found;
      ready = false;
      notify("Có bản " + found.version);
      announce("Bản mới · Hệ thống");
    }
    if (!ready && enabled("autoDownload")) await download(pending);
  } catch {
    notify(pending && ready ? oldStatus : "Không thể kiểm tra hoặc tải bản mới");
  } finally {
    busy = false;
    notify(status);
  }
}

async function apply() {
  if (!pending || busy) return;
  busy = true;
  try {
    if (!ready) await download(pending);
    else {
      notify("Đang mở bộ cài…");
      await pending.install();
    }
  } catch {
    ready = false;
    notify("Cập nhật thất bại · Tải lại");
  } finally {
    busy = false;
    notify(status);
  }
}

export function useUpdates(native: boolean, flash: (message: string) => void) {
  useEffect(() => {
    if (!native || !__PAW_SIGNED__) return;
    announce = flash;
    const first = window.setTimeout(() => void refresh(), 8000);
    const timer = window.setInterval(() => void refresh(), 1800000);
    return () => {
      clearTimeout(first);
      clearInterval(timer);
      announce = () => {};
    };
  }, [native, flash]);
}

function subscribe(fn: () => void) {
  listeners.add(fn);
  return () => { listeners.delete(fn); };
}
export function UpdateControls() {
  useSyncExternalStore(subscribe, () => JSON.stringify([status, busy, ready, pending?.version]));
  if (!__PAW_SIGNED__) return <span className="row-label">Cập nhật tự động cần bản cài đặt</span>;
  return <>
    <label className="check-row"><input type="checkbox" defaultChecked={enabled("autoCheck")}
      onChange={e => localStorage.setItem("autoCheck", e.target.checked ? "on" : "off")} />
      Tự kiểm tra mỗi 30 phút</label>
    <label className="check-row"><input type="checkbox" defaultChecked={enabled("autoDownload")}
      onChange={e => localStorage.setItem("autoDownload", e.target.checked ? "on" : "off")} />
      Tự tải bản mới</label>
    <span role="status" className="row-label">{status || "Cập nhật PawIsland"}</span>
    <div className="options">
      <button disabled={busy} onClick={() => void refresh(true)}>Kiểm tra</button>
      {pending && <button disabled={busy} onClick={() => void apply()}>
        {ready ? "Cài và mở lại" : "Tải ngay"}
      </button>}
    </div>
  </>;
}
