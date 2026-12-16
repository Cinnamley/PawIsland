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

      <p className="ai-mcai-note">Chưa có kết nối MCAI. Trạng thái chỉ hiển thị khi nhận được dữ liệu từ nguồn AI.</p>
    </div>
  );
}
