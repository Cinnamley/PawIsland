import { DiscordSettings } from './DiscordSettings';
import { UpdateControls } from "./Updates";
import { useState } from "react";
import { motion } from "motion/react";
import { Check, Power } from "lucide-react";
import { DEFAULT_PREFS, THEMES, type Prefs } from "../utils/prefs";
import type {
  AiActivitySnapshot,
  McaiBridgeState,
} from "../utils/aiActivity";
import type { MockAiActivityControls } from "../utils/aiActivityProvider";
import { AiActivitySettingsSection } from "./AiActivitySettingsSection";

export interface MonitorOption {
  index: number;
  name: string;
  primary: boolean;
}

interface SettingsViewProps {
  native: boolean;
  prefs: Prefs;
  monitors: MonitorOption[];
  players: string[];
  activePlayer: string;
  autostart: boolean;
  aiSnapshot: AiActivitySnapshot;
  mcai: McaiBridgeState;
  aiMockControls?: MockAiActivityControls;
  onToggleAiEnabled: (enabled: boolean) => void;
  onToggleAiShowProject: (show: boolean) => void;
  onToggleAiAutoFollow: (autoFollow: boolean) => void;
  onToggleMcai: (enabled: boolean) => void;
  onDisconnectMcai: () => void;
  onSave: (next: Prefs) => void;
  onSelectMonitor: (index: number) => void;
  onToggleAutostart: (enabled: boolean) => void;
  onQuit: () => void;
}

export function SettingsView({
  native,
  prefs,
  monitors,
  players,
  activePlayer,
  autostart,
  aiSnapshot,
  mcai,
  aiMockControls,
  onToggleAiEnabled,
  onToggleAiShowProject,
  onToggleAiAutoFollow,
  onToggleMcai,
  onDisconnectMcai,
  onSave,
  onSelectMonitor,
  onToggleAutostart,
  onQuit,
}: SettingsViewProps) {
  type Section = "look" | "music" | "ai" | "system";
  const [tab, setTab] = useState<Section>("look");
  const currentTheme = THEMES[prefs.theme] || THEMES[3];
  const tabs: Array<{ id: Section; label: string }> = [
    { id: "look", label: "Giao diện" },
    { id: "music", label: "Nhạc" },
    { id: "ai", label: "AI" },
    { id: "system", label: native ? "Hệ thống" : "Hành vi" },
  ];
  const slider = (label: string, key: "edgeWidth" | "edgeGain" | "bloom" | "glass" | "motion" | "horizontal" | "gap" | "foldSeconds",
                  min: number, max: number, unit: string) => {
    const value = key === "glass" ? 100 - prefs.glass : prefs[key];
    return <label className="slider-row">
      <span>{label}</span>
      <input type="range" aria-label={label} min={min} max={max} value={value}
        style={{ "--val": ((value - min) * 100 / (max - min)) + "%" } as React.CSSProperties}
        onChange={e => onSave({ ...prefs, [key]: key === "glass" ? 100 - +e.target.value : +e.target.value })}/>
      <span className="num">{value}{unit}</span>
    </label>;
  };
  const playerName = (source: string) => source.split("!")[0].split("_")[0].replace(/\.exe$/i, "").replace(/^Microsoft\./i, "");
  const apps = Array.from(new Set([...players, prefs.player].filter(Boolean)));

  return (
    <div className="settings-view">
      <div
        className="settings-tabs"
        role="tablist"
        aria-label="Nhóm tuỳ chỉnh"
      >
        {tabs.map((t) => {
          const active = tab === t.id;
          return (
            <button
              key={t.id}
              type="button"
              role="tab"
              aria-selected={active}
              className={active ? "active" : ""}
              onClick={() => setTab(t.id)}
            >
              {active && (
                <motion.span
                  layoutId="settings-tab-bg"
                  className="seg-indicator"
                  transition={{ type: "spring", stiffness: 460, damping: 34 }}
                />
              )}
              <span className="seg-text">{t.label}</span>
            </button>
          );
        })}
      </div>

      {tab === "ai" ? (
        <AiActivitySettingsSection
          compact
          aiEnabled={prefs.aiActivityEnabled}
          showProject={prefs.aiShowProject}
          autoFollow={prefs.aiAutoFollow}
          snapshot={aiSnapshot}
          mcai={mcai}
          mockControls={aiMockControls}
          onToggleAiEnabled={onToggleAiEnabled}
          onToggleShowProject={onToggleAiShowProject}
          onToggleAutoFollow={onToggleAiAutoFollow}
          onToggleMcai={onToggleMcai}
          onDisconnectMcai={onDisconnectMcai}
        />
      ) : tab === "music" ? (
        <div className="settings-group music-options">
          {native && <>
            <label className="check-row"><input type="checkbox" checked={prefs.stereoEdges} onChange={e => onSave({...prefs, stereoEdges: e.target.checked})}/>Audio 3D · Viền màn hình trái / phải</label>
            {prefs.stereoEdges && <>
              {slider("Độ rộng", "edgeWidth", 12, 112, " px")}
              {slider("Độ nhạy", "edgeGain", 0, 250, "%")}
              <label className="check-row"><input type="checkbox" checked={prefs.edgeTrails} onChange={e => onSave({...prefs, edgeTrails: e.target.checked})}/>Vệt sáng theo nhịp</label>
            </>}
          </>}
          {slider("Bloom", "bloom", 0, 175, "%")}
          <label className="check-row"><input type="checkbox" checked={prefs.wave} onChange={e => onSave({...prefs, wave: e.target.checked})}/>Phổ âm dạng sóng</label>
          {native && <>
            <label className="row-between">
              <span>Ưu tiên</span>
              <select aria-label="Trình phát ưu tiên" value={prefs.player} onChange={e => onSave({...prefs, player: e.target.value})}>
                <option value="">Tự động</option>
                {apps.map(app => <option key={app} value={app} title={app}>{playerName(app)}{players.includes(app) ? "" : " · Đã đóng"}</option>)}
              </select>
            </label>
            <small title={activePlayer}>{activePlayer ? "Đang theo · " + playerName(activePlayer) : "Mở trình phát để chọn nguồn"}</small>
          </>}
          <label className="check-row"><input type="checkbox" checked={prefs.pill} onChange={e => onSave({...prefs, pill: e.target.checked})}/>Lời nổi khi thu gọn</label>
          <DiscordSettings value={prefs.discord} save={discord=>onSave({...prefs,discord})}/>
          <label className="check-row"><input type="checkbox" checked={prefs.onlineLyrics} onChange={e => onSave({...prefs, onlineLyrics: e.target.checked})}/>Tìm lời trên LRCLIB</label>
          <small>Ưu tiên LRC trên máy. Khi thiếu tệp, gửi tên bài và nghệ sĩ đến LRCLIB nếu bật.</small>
        </div>
      ) : tab === "look" ? (
        <div className="settings-group">
          <div className="row-between">
            <span className="row-label">Skin</span>
            <div className="segment" role="group" aria-label="Skin nhân vật">
              {(["shark", "layered"] as const).map(skin => (
                <button type="button" key={skin} aria-pressed={prefs.skin === skin}
                  className={prefs.skin === skin ? "active" : ""}
                  onClick={() => onSave({...prefs, skin})}>
                  {prefs.skin === skin && <motion.span layoutId="skin-bg" className="seg-indicator" />}
                  <span className="seg-text">{skin === "shark" ? "Cá mập" : "Bông"}</span>
                </button>
              ))}
            </div>
          </div>
          <div className="colors">
            <div className="swatches">
              {THEMES.map((t, i) => (
                <button
                  type="button"
                  title={t.name}
                  aria-label={`Chủ đề ${t.name}`}
                  aria-pressed={i === prefs.theme}
                  className={i === prefs.theme ? "selected" : ""}
                  key={t.name}
                  style={{ background: t.accent }}
                  onClick={() => onSave({ ...prefs, theme: i })}
                >
                  {i === prefs.theme && <Check />}
                </button>
              ))}
            </div>
            <span className="theme-name">{currentTheme.name}</span>
          </div>

          <div className="row-between">
            <span className="row-label">Nhịp nhân vật</span>
            <div className="segment" role="group" aria-label="Nhịp nhân vật">
              {[
                { label: "Tĩnh", val: true },
                { label: "Sinh động", val: false },
              ].map((opt) => {
                const active = prefs.calm === opt.val;
                return (
                  <button
                    key={opt.label}
                    type="button"
                    className={active ? "active" : ""}
                    aria-pressed={active}
                    onClick={() => onSave({ ...prefs, calm: opt.val })}
                  >
                    {active && (
                      <motion.span
                        layoutId="calm-seg-bg"
                        className="seg-indicator"
                        transition={{
                          type: "spring",
                          stiffness: 460,
                          damping: 34,
                        }}
                      />
                    )}
                    <span className="seg-text">{opt.label}</span>
                  </button>
                );
              })}
            </div>
          </div>

          {slider("Trong suốt", "glass", 0, 100, "%")}
          {slider("Tốc độ", "motion", 60, 150, "%")}

          <div className="options">
            <label className="check-row">
              <input
                type="checkbox"
                checked={prefs.stars}
                onChange={() => onSave({ ...prefs, stars: !prefs.stars })}
              />
              Sao
            </label>
            <button
              type="button"
              onClick={() =>
                onSave({
                  ...prefs,
                  theme: DEFAULT_PREFS.theme, glass: DEFAULT_PREFS.glass,
                  motion: DEFAULT_PREFS.motion, calm: DEFAULT_PREFS.calm, stars: DEFAULT_PREFS.stars,
                })
              }
            >
              Mặc định
            </button>
          </div>
        </div>
      ) : (
        <div className="settings-group system-group">
          {native && <>
          <label className="row-between">
            <span className="row-label">Màn hình</span>
            <select
              aria-label="Chọn màn hình hiển thị"
              value={prefs.monitor}
              onChange={(e) => onSelectMonitor(Number(e.target.value))}
            >
              {monitors.length ? (
                monitors.map((m) => (
                  <option key={m.index} value={m.index}>
                    {m.name}
                  </option>
                ))
              ) : (
                <option value={0}>Màn hình chính</option>
              )}
            </select>
          </label>

          {slider("Vị trí ngang", "horizontal", 0, 100, "%")}
          {slider("Cách đỉnh", "gap", 0, 160, " px")}
          </>}
          <label className="check-row"><input type="checkbox" checked={prefs.fold}
            onChange={e => onSave({...prefs, fold:e.target.checked})}/>Tự gập khi rời chuột</label>
          {prefs.fold && slider("Đợi", "foldSeconds", 3, 20, " giây")}
          {native && <>
          <label className="check-row full">
            <input
              type="checkbox"
              checked={prefs.hideFullscreen}
              onChange={(e) =>
                onSave({ ...prefs, hideFullscreen: e.target.checked })
              }
            />
            Tự ẩn khi mở toàn màn hình
          </label>

          <label className="check-row full">
            <input
              type="checkbox"
              checked={autostart}
              onChange={(e) => onToggleAutostart(e.target.checked)}
            />
            Khởi động cùng Windows
          </label>

          <UpdateControls />
          <div className="options system-footer">
            <button type="button" onClick={() => onSave({...prefs, horizontal:50, gap:0})}>Về giữa</button>
            <button
              type="button"
              className="quit-btn"
              title="Thoát PawIsland"
              onClick={onQuit}
            >
              <Power />
              Thoát PawIsland
            </button>
          </div>
          </>}
        </div>
      )}
    </div>
  );
}
