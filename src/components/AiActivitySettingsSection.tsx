import { useEffect, useRef, useState } from "react";
import { Check, Code2, Copy, Power, RefreshCw, Unplug } from "lucide-react";
import {
  AI_STATUS_LABELS,
  type AiActivitySnapshot,
  type McaiBridgeState,
  MCAI_STATUS_LABELS,
  buildMcaiReadOnlyPayload,
} from "../utils/aiActivity";
import type { MockAiActivityControls } from "../utils/aiActivityProvider";

interface AiActivitySettingsSectionProps {
  aiEnabled: boolean;
  showProject: boolean;
  autoFollow: boolean;
  snapshot: AiActivitySnapshot;
  mcai: McaiBridgeState;
  mockControls?: MockAiActivityControls;
  onToggleAiEnabled: (enabled: boolean) => void;
  onToggleShowProject: (show: boolean) => void;
  onToggleAutoFollow: (autoFollow: boolean) => void;
  onToggleMcai: (enabled: boolean) => void;
  onDisconnectMcai: () => void;
  compact?: boolean;
}

export function AiActivitySettingsSection({
  aiEnabled,
  showProject,
  autoFollow,
  snapshot,
  mcai,
  mockControls,
  onToggleAiEnabled,
  onToggleShowProject,
  onToggleAutoFollow,
  onToggleMcai,
  onDisconnectMcai,
  compact = false,
}: AiActivitySettingsSectionProps) {
  const [showJson, setShowJson] = useState(false);
  const [copied, setCopied] = useState(false);
  const jsonRef = useRef<HTMLPreElement>(null);

  useEffect(() => {
    if (showJson && jsonRef.current) {
      jsonRef.current.scrollIntoView({ block: "nearest", behavior: "smooth" });
    }
  }, [showJson]);

  const payload = buildMcaiReadOnlyPayload(snapshot, {
    aiEnabled,
    showProject,
    mcai,
  });

  const canDisconnect = mcai.enabled || mcai.status !== "disabled";
  const jsonText = payload ? JSON.stringify(payload, null, 2) : "";

  const handleCopyJson = () => {
    if (!jsonText) return;
    if (typeof navigator !== "undefined" && navigator.clipboard?.writeText) {
      void navigator.clipboard.writeText(jsonText).catch(() => {});
    }
    setCopied(true);
    window.setTimeout(() => setCopied(false), 1800);
  };

  return (
    <div
      className={"ai-settings" + (compact ? " ai-settings-compact" : "")}
      data-testid="ai-settings-panel"
    >
      <div className="ai-setting-block">
        <label className="check-row ai-check">
          <input
            type="checkbox"
            checked={aiEnabled}
            onChange={(e) => onToggleAiEnabled(e.target.checked)}
          />
          <span>Bật Hoạt động AI</span>
        </label>

        <label className="check-row ai-check">
          <input
            type="checkbox"
            checked={showProject}
            disabled={!aiEnabled}
            onChange={(e) => onToggleShowProject(e.target.checked)}
          />
          <span>Hiện tên dự án</span>
        </label>
      </div>

      <label className="check-row ai-check ai-check-wide">
        <input
          type="checkbox"
          checked={autoFollow}
          disabled={!aiEnabled}
          onChange={(e) => onToggleAutoFollow(e.target.checked)}
        />
        <span>Tự theo nguồn đang chạy khi thu gọn</span>
      </label>

      <div className="ai-mcai-box" data-mcai-status={mcai.status}>
        <div className="ai-mcai-head">
          <div className="ai-mcai-title-wrap">
            <span className="ai-mcai-title">Kết nối MCAI</span>
            <span className="ai-sep" aria-hidden="true">
              ·
            </span>
            <span
              className={`ai-mcai-state ai-mcai-${mcai.status}`}
              data-testid="mcai-status-text"
            >
              {MCAI_STATUS_LABELS[mcai.status]}
            </span>
          </div>

          <label className="ai-inline-switch">
            <input
              type="checkbox"
              aria-label="Bật kết nối MCAI qua Tailscale"
              checked={mcai.enabled}
              disabled={!aiEnabled}
              onChange={(e) => onToggleMcai(e.target.checked)}
            />
            <span>{mcai.enabled ? "Bật" : "Tắt"}</span>
          </label>
        </div>

        <p className="ai-mcai-note">
          Chỉ đọc qua máy cục bộ và Tailscale Serve riêng (không mở Funnel,
          không điều khiển máy). Chỉ cung cấp nguồn, trạng thái, mốc bắt đầu
          phiên
          {showProject ? " và tên dự án." : "."}
        </p>

        <div className="ai-mcai-actions">
          <button
            type="button"
            className="ai-btn ai-btn-danger"
            disabled={!canDisconnect}
            onClick={onDisconnectMcai}
          >
            <Power />
            Ngắt kết nối
          </button>

          {mockControls && mcai.status === "connected" && (
            <button
              type="button"
              className="ai-btn"
              onClick={mockControls.simulateMcaiDisconnect}
            >
              <Unplug />
              Thử mất kết nối
            </button>
          )}

          {mockControls && mcai.status === "disconnected" && (
            <button
              type="button"
              className="ai-btn"
              onClick={mockControls.reconnectMcai}
            >
              <RefreshCw />
              Kết nối lại
            </button>
          )}
        </div>

        <div className="ai-mcai-feed" data-testid="mcai-payload-summary">
          {payload ? (
            <>
              <div className="ai-mcai-feed-top">
                <span className="ai-mcai-feed-label">
                  Dữ liệu chỉ đọc (Mô phỏng):
                </span>
                <div className="ai-mcai-feed-tools">
                  <button
                    type="button"
                    className="ai-link-btn"
                    aria-expanded={showJson}
                    onClick={() => setShowJson((v) => !v)}
                  >
                    <Code2 />
                    {showJson ? "Ẩn JSON" : "Xem JSON"}
                  </button>
                  {showJson && (
                    <button
                      type="button"
                      className="ai-link-btn"
                      onClick={handleCopyJson}
                    >
                      {copied ? <Check /> : <Copy />}
                      {copied ? "Đã chép" : "Chép"}
                    </button>
                  )}
                </div>
              </div>
              {showJson ? (
                <pre
                  ref={jsonRef}
                  className="ai-json-pre"
                  data-testid="mcai-json-preview"
                >
                  {jsonText}
                </pre>
              ) : (
                <span className="ai-mcai-feed-value">
                  {payload.sources
                    .map(
                      (s) =>
                        `${s.name}: ${AI_STATUS_LABELS[s.status]}${s.projectName ? ` (${s.projectName})` : ""}`,
                    )
                    .join(" · ")}
                </span>
              )}
            </>
          ) : (
            <span className="ai-mcai-feed-idle">
              Không chia sẻ dữ liệu khi tắt hoặc ngắt kết nối.
            </span>
          )}
        </div>
      </div>
    </div>
  );
}
