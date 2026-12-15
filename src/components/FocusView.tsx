import { motion } from "motion/react";
import { Play, Pause, Pin, RotateCcw } from "lucide-react";
import {
  FOCUS_PRESETS,
  type FocusState,
  formatFocusCountdown,
  focusProgress,
} from "../utils/focusTimer";

interface FocusViewProps {
  focus: FocusState;
  pinnedTask?: string | null;
  onSelectPreset: (minutes: number) => void;
  onToggle: () => void;
  onReset: () => void;
}

export function FocusView({
  focus,
  pinnedTask,
  onSelectPreset,
  onToggle,
  onReset,
}: FocusViewProps) {
  const progress = focusProgress(focus);
  const ends = new Date(
    Date.now() + focus.remainingSec * 1000,
  ).toLocaleTimeString("vi-VN", { hour: "2-digit", minute: "2-digit" });

  return (
    <div className="focus-view">
      <div className="focus-top">
        <span className="focus-label">
          {focus.completed
            ? "Hoàn thành"
            : focus.running
              ? "Đang tập trung"
              : "Tập trung"}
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

      <div className="interval">
        <svg viewBox="0 0 100 100" className="dial" aria-hidden="true">
          {Array.from({ length: 60 }, (_, i) => (
            <path
              key={i}
              transform={`rotate(${i * 6} 50 50)`}
              d={i % 5 === 0 ? "M50 4v11" : "M50 4v5"}
              strokeLinecap="round"
              strokeWidth="1.9"
              stroke={
                i / 60 < progress
                  ? "var(--accent)"
                  : i % 5 === 0
                    ? "#fff9"
                    : "#fff3"
              }
            />
          ))}
          <circle cx="50" cy="50" r="3" fill="var(--accent)" />
          <path
            d="M50 50V20"
            stroke="var(--accent)"
            strokeWidth="2"
            strokeLinecap="round"
            transform={`rotate(${progress * 360} 50 50)`}
          />
        </svg>
        <div style={{ minWidth: 0 }}>
          <div className="focus-clock" data-testid="focus-countdown">
            {formatFocusCountdown(focus.remainingSec)}
          </div>
          <small>
            {focus.completed
              ? "Đến giờ nghỉ"
              : focus.running
                ? "Kết thúc lúc " + ends
                : progress
                  ? "Đã tạm dừng"
                  : "Phiên " + focus.minutes + " phút"}
          </small>
          {pinnedTask && (
            <div
              className="focus-pinned-line"
              data-testid="focus-pinned-task"
              title={pinnedTask}
            >
              <Pin aria-hidden="true" />
              <span>{pinnedTask}</span>
            </div>
          )}
        </div>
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
    </div>
  );
}
