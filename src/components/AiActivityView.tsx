import { useEffect, useState } from "react";
import { motion } from "motion/react";
import {
  ArrowRight,
  Pin,
  Play,
  RotateCcw,
  Trash2,
  Unplug,
  WifiOff,
} from "lucide-react";
import {
  AI_SOURCE_ORDER,
  AI_STATUS_LABELS,
  AI_STATUS_ORDER,
  type AiActivitySnapshot,
  type AiActivityStatus,
  type AiSourceId,
  type McaiBridgeState,
  areBothSourcesDisconnected,
  formatEventClock,
  formatSessionElapsed,
} from "../utils/aiActivity";
import type { MockAiActivityControls } from "../utils/aiActivityProvider";
import { AiSourceIcon } from "./AiSourceIcon";
import { AiActivitySettingsSection } from "./AiActivitySettingsSection";

interface AiActivityViewProps {
  snapshot: AiActivitySnapshot;
  mcai: McaiBridgeState;
  aiEnabled: boolean;
  showProject: boolean;
  autoFollow: boolean;
  mockControls?: MockAiActivityControls;
  onPinSource: (sourceId: AiSourceId) => void;
  onClearEvents: () => void;
  onToggleAiEnabled: (enabled: boolean) => void;
  onToggleShowProject: (show: boolean) => void;
  onToggleAutoFollow: (autoFollow: boolean) => void;
  onToggleMcai: (enabled: boolean) => void;
  onDisconnectMcai: () => void;
}

export function AiActivityView({
  snapshot,
  mcai,
  aiEnabled,
  showProject,
  autoFollow,
  mockControls,
  onPinSource,
  onClearEvents,
  onToggleAiEnabled,
  onToggleShowProject,
  onToggleAutoFollow,
  onToggleMcai,
  onDisconnectMcai,
}: AiActivityViewProps) {
  const [subTab, setSubTab] = useState<"live" | "log" | "settings">("live");
  const [now, setNow] = useState(() => Date.now());

  useEffect(() => {
    const id = window.setInterval(() => setNow(Date.now()), 1000);
    return () => clearInterval(id);
  }, []);

  const bothDisconnected = areBothSourcesDisconnected(snapshot);

  return (
    <div className="ai-view" data-testid="ai-activity-view">
      <div className="ai-head">
        <div className="ai-title-wrap">
          <span className="ai-title">Hoạt động AI</span>
          {snapshot.sourceKind === "mock" && (
            <>
              <span className="ai-sep" aria-hidden="true">
                ·
              </span>
              <span className="ai-mock-note">Mô phỏng</span>
            </>
          )}
        </div>

        <div
          className="segment ai-subtabs"
          role="tablist"
          aria-label="Mục Hoạt động AI"
        >
          {(
            [
              { id: "live", label: "Trực tiếp" },
              { id: "log", label: "Nhật ký" },
              { id: "settings", label: "Cài đặt" },
            ] as const
          ).map((item) => {
            const active = subTab === item.id;
            return (
              <button
                key={item.id}
                type="button"
                role="tab"
                aria-selected={active}
                className={active ? "active" : ""}
                onClick={() => setSubTab(item.id)}
              >
                {active && (
                  <motion.span
                    layoutId="ai-subtab-bg"
                    className="seg-indicator"
                    transition={{ type: "spring", stiffness: 460, damping: 34 }}
                  />
                )}
                <span className="seg-text">{item.label}</span>
              </button>
            );
          })}
        </div>
      </div>

      {subTab === "live" ? (
        <div className="ai-live">
          <div className="ai-cards">
            {AI_SOURCE_ORDER.map((id) => {
              const source = snapshot.sources[id];
              const pinned = snapshot.pinnedSource === id;
              const elapsedText = formatSessionElapsed(
                source.sessionStartedAt,
                now,
              );

              return (
                <div
                  key={id}
                  className={
                    "ai-card" +
                    (pinned ? " ai-card-pinned" : "") +
                    (source.status === "disconnected" ? " ai-card-offline" : "")
                  }
                  data-testid={`ai-card-${id}`}
                  data-status={source.status}
                  data-pinned={pinned ? "true" : "false"}
                >
                  <div className="ai-card-top">
                    <div className="ai-source-id">
                      <AiSourceIcon
                        source={id}
                        className={`ai-source-svg ai-tone-${source.status}`}
                      />
                      <span className="ai-source-name">{source.name}</span>
                    </div>
                    <time
                      className="ai-timer"
                      data-testid={`ai-timer-${id}`}
                      title="Thời gian phiên"
                    >
                      {elapsedText}
                    </time>
                  </div>

                  <div className="ai-card-meta">
                    <span
                      className={`ai-status-text ai-tone-${source.status}`}
                      data-testid={`ai-status-${id}`}
                    >
                      {AI_STATUS_LABELS[source.status]}
                    </span>
                    {showProject &&
                      source.projectName &&
                      source.status !== "disconnected" && (
                        <>
                          <span className="ai-sep" aria-hidden="true">
                            ·
                          </span>
                          <span
                            className="ai-project-name"
                            data-testid={`ai-project-${id}`}
                          >
                            {source.projectName}
                          </span>
                        </>
                      )}
                  </div>

                  <div className="ai-card-controls">
                    {mockControls && (
                      <select
                        className="ai-status-select"
                        aria-label={`Đổi trạng thái ${source.name} (Mô phỏng)`}
                        value={source.status}
                        onChange={(e) =>
                          mockControls.setSourceStatus(
                            id,
                            e.target.value as AiActivityStatus,
                          )
                        }
                      >
                        {AI_STATUS_ORDER.map((st) => (
                          <option key={st} value={st}>
                            {AI_STATUS_LABELS[st]}
                          </option>
                        ))}
                      </select>
                    )}

                    <button
                      type="button"
                      className={"ai-pin-btn" + (pinned ? " pinned" : "")}
                      aria-pressed={pinned}
                      aria-label={
                        pinned
                          ? `${source.name} đang được ghim lên thanh`
                          : `Ghim ${source.name} lên thanh`
                      }
                      onClick={() => onPinSource(id)}
                    >
                      <Pin />
                      <span>{pinned ? "Đang ghim" : "Ghim lên thanh"}</span>
                    </button>
                  </div>
                </div>
              );
            })}
          </div>

          {mockControls && (
            <div className="ai-sim-bar">
              {bothDisconnected ? (
                <div className="ai-sim-offline-row">
                  <span className="ai-sim-hint">
                    Mất cả 2 nguồn — thanh thu gọn về bố cục cũ
                  </span>
                  <button
                    type="button"
                    className="ai-btn"
                    onClick={mockControls.resetDemo}
                  >
                    <RotateCcw />
                    Khôi phục
                  </button>
                </div>
              ) : (
                <div className="ai-sim-actions">
                  <button
                    type="button"
                    className="ai-btn"
                    title="Mô phỏng Codex và Antigravity chạy cùng lúc"
                    onClick={mockControls.runConcurrent}
                  >
                    <Play />
                    Song song
                  </button>
                  <button
                    type="button"
                    className="ai-btn"
                    title="Mô phỏng nguồn đang ghim bị mất kết nối"
                    onClick={() => mockControls.disconnectOne()}
                  >
                    <Unplug />
                    Ngắt 1 nguồn
                  </button>
                  <button
                    type="button"
                    className="ai-btn"
                    title="Mô phỏng cả hai nguồn mất tín hiệu"
                    onClick={mockControls.disconnectAll}
                  >
                    <WifiOff />
                    Ngắt cả 2
                  </button>
                </div>
              )}
            </div>
          )}
        </div>
      ) : subTab === "log" ? (
        <div className="ai-log-panel" data-testid="ai-log-panel">
          <div className="ai-log-list">
            {snapshot.events.length === 0 ? (
              <p className="ai-log-empty">
                Chưa có thay đổi trạng thái nào trong phiên này.
              </p>
            ) : (
              snapshot.events.map((ev) => {
                const src = snapshot.sources[ev.sourceId];
                return (
                  <div key={ev.id} className="ai-log-row">
                    <AiSourceIcon
                      source={ev.sourceId}
                      className={`ai-log-icon ai-tone-${ev.toStatus}`}
                    />
                    <div className="ai-log-body">
                      <span className="ai-log-source">{src.shortName}</span>
                      <span className="ai-log-transition">
                        {ev.fromStatus ? (
                          <>
                            <span className="ai-log-from">
                              {AI_STATUS_LABELS[ev.fromStatus]}
                            </span>
                            <ArrowRight
                              className="ai-log-arrow"
                              aria-hidden="true"
                            />
                          </>
                        ) : null}
                        <span className={`ai-tone-${ev.toStatus}`}>
                          {AI_STATUS_LABELS[ev.toStatus]}
                        </span>
                      </span>
                    </div>
                    <time className="ai-log-time">
                      {formatEventClock(ev.at)}
                    </time>
                  </div>
                );
              })
            )}
          </div>

          <div className="ai-log-foot">
            <span className="ai-log-caption">
              Chỉ lưu mốc đổi trạng thái cục bộ
            </span>
            <button
              type="button"
              className="ai-btn"
              disabled={snapshot.events.length === 0}
              onClick={onClearEvents}
            >
              <Trash2 />
              Xoá nhật ký
            </button>
          </div>
        </div>
      ) : (
        <div className="ai-settings-scroll">
          <AiActivitySettingsSection
            aiEnabled={aiEnabled}
            showProject={showProject}
            autoFollow={autoFollow}
            snapshot={snapshot}
            mcai={mcai}
            mockControls={mockControls}
            onToggleAiEnabled={onToggleAiEnabled}
            onToggleShowProject={onToggleShowProject}
            onToggleAutoFollow={onToggleAutoFollow}
            onToggleMcai={onToggleMcai}
            onDisconnectMcai={onDisconnectMcai}
          />
        </div>
      )}
    </div>
  );
}
