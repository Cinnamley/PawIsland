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
  const [tab, setTab] = useState<"look" | "ai" | "system">("look");
  const currentTheme = THEMES[prefs.theme] || THEMES[3];

  const glassPct = ((prefs.glass - 50) / (100 - 50)) * 100;
  const motionPct = ((prefs.motion - 60) / (150 - 60)) * 100;
  const tabs: Array<{ id: "look" | "ai" | "system"; label: string }> = native
    ? [
        { id: "look", label: "Giao diện" },
        { id: "ai", label: "Hoạt động AI" },
        { id: "system", label: "Hệ thống" },
      ]
    : [
        { id: "look", label: "Giao diện" },
        { id: "ai", label: "Hoạt động AI" },
      ];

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
      ) : tab === "look" ? (
        <div className="settings-group">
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

          <label className="slider-row">
            <span>Độ đục</span>
            <input
              type="range"
              min={50}
              max={100}
              value={prefs.glass}
              style={{ "--val": `${glassPct}%` } as React.CSSProperties}
              onChange={(e) => onSave({ ...prefs, glass: +e.target.value })}
            />
            <span className="num">{prefs.glass}%</span>
          </label>

          <label className="slider-row">
            <span>Tốc độ</span>
            <input
              type="range"
              min={60}
              max={150}
              value={prefs.motion}
              style={{ "--val": `${motionPct}%` } as React.CSSProperties}
              onChange={(e) => onSave({ ...prefs, motion: +e.target.value })}
            />
            <span className="num">{prefs.motion}%</span>
          </label>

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
                  ...DEFAULT_PREFS,
                  monitor: prefs.monitor,
                })
              }
            >
              Mặc định
            </button>
          </div>
        </div>
      ) : (
        <div className="settings-group system-group">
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

          <div className="options system-footer">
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
        </div>
      )}
    </div>
  );
}
