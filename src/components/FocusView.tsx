import { motion } from "motion/react";
import { Play, Pause, RotateCcw } from "lucide-react";
import {
  FOCUS_PRESETS,
  type FocusState,
  formatFocusCountdown,
  focusProgress,
} from "../utils/focusTimer";

interface FocusViewProps {
  focus: FocusState;
  onSelectPreset: (minutes: number) => void;
  onToggle: () => void;
  onReset: () => void;
}

export function FocusView({
  focus,
  onSelectPreset,
  onToggle,
  onReset,
}: FocusViewProps) {
  const progress = focusProgress(focus);

  return (
    <div className="focus-view">
      <div className="focus-top">
        <span className="focus-label">
          {focus.completed ? "Xong phiên tập trung" : "Tập trung yên tĩnh"}
        </span>
        <div className="presets" role="group" aria-label="Thời lượng tập trung">
          {FOCUS_PRESETS.map((m) => {
            const active = focus.minutes === m;
            return (
              <button
                key={m}
                type="button"
                className={active ? "active" : ""}
                aria-pressed={active}
                onClick={() => onSelectPreset(m)}
              >
                {active && (
                  <motion.span
                    layoutId="focus-preset-bg"
                    className="seg-indicator"
                    transition={{ type: "spring", stiffness: 460, damping: 34 }}
                  />
                )}
                <span className="seg-text">{m}p</span>
              </button>
            );
          })}
        </div>
      </div>

      <div className="focus-clock" data-testid="focus-countdown">
        {formatFocusCountdown(focus.remainingSec)}
      </div>

      <div className="progress-bar" aria-hidden="true">
        <span className="progress-track">
          <span
            className="progress-fill"
            style={{ width: `${progress * 100}%` }}
          />
        </span>
      </div>

      <div className="focus-actions">
        <button type="button" className="focus-primary" onClick={onToggle}>
          {focus.running ? <Pause /> : <Play />}
          {focus.completed
            ? "Phiên mới"
            : focus.running
              ? "Tạm dừng"
              : "Bắt đầu"}
        </button>
        <button
          type="button"
          className="focus-reset"
          aria-label="Đặt lại phiên tập trung"
          title="Đặt lại"
          onClick={onReset}
        >
          <RotateCcw />
        </button>
      </div>

      <aside className="focus-note">
        <span>Hết giờ bé chỉ vẫy tai nhẹ, không chuông</span>
      </aside>
    </div>
  );
}
