import { useState, type FormEvent } from "react";
import { motion } from "motion/react";
import {
  CloudRain,
  Flame,
  Pause,
  Pin,
  Play,
  Plus,
  Trash2,
  Volume2,
  Waves,
  Wind,
  X,
} from "lucide-react";
import {
  SOUNDSCAPE_LAYERS,
  SOUNDSCAPE_PRESETS,
  type SoundscapeLayerId,
  type SoundscapePresetId,
  type SoundscapeState,
  getSoundscapeSummary,
} from "../utils/soundscape";
import { countFocusTasks, type FocusTask } from "../utils/focusTasks";

interface SanctuaryViewProps {
  soundscape: SoundscapeState;
  tasks: FocusTask[];
  onTogglePlay: () => void;
  onSelectPreset: (presetId: SoundscapePresetId) => void;
  onChangeLayer: (layerId: SoundscapeLayerId, value: number) => void;
  onChangeMaster: (value: number) => void;
  onToggleSyncFocus: (enabled: boolean) => void;
  onAddTask: (text: string) => void;
  onToggleTask: (id: string) => void;
  onPinTask: (id: string) => void;
  onDeleteTask: (id: string) => void;
  onClearDoneTasks: () => void;
}

const LAYER_ICONS: Record<SoundscapeLayerId, typeof CloudRain> = {
  rain: CloudRain,
  fire: Flame,
  wind: Wind,
  brown: Waves,
};

export function SanctuaryView({
  soundscape,
  tasks,
  onTogglePlay,
  onSelectPreset,
  onChangeLayer,
  onChangeMaster,
  onToggleSyncFocus,
  onAddTask,
  onToggleTask,
  onPinTask,
  onDeleteTask,
  onClearDoneTasks,
}: SanctuaryViewProps) {
  const [tab, setTab] = useState<"ambient" | "tasks">("ambient");
  const [draft, setDraft] = useState("");
  const summary = getSoundscapeSummary(soundscape);
  const { done, total } = countFocusTasks(tasks);

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    const trimmed = draft.trim();
    if (!trimmed) return;
    onAddTask(trimmed);
    setDraft("");
  };

  return (
    <div className="sanctuary-view" data-testid="sanctuary-view">
      <div className="sanctuary-head">
        <div className="sanctuary-title-wrap">
          <span className="sanctuary-title">Không gian</span>
          <span className="sanctuary-sep" aria-hidden="true">
            ·
          </span>
          <span className="sanctuary-sub" data-testid="sanctuary-summary">
            {tab === "ambient" ? summary : `${done}/${total} xong`}
          </span>
        </div>

        <div
          className="segment sanctuary-tabs"
          role="tablist"
          aria-label="Mục Không gian"
        >
          {(
            [
              { id: "ambient", label: "Âm thanh" },
              { id: "tasks", label: "Việc làm" },
            ] as const
          ).map((item) => {
            const active = tab === item.id;
            return (
              <button
                key={item.id}
                type="button"
                role="tab"
                aria-selected={active}
                className={active ? "active" : ""}
                onClick={() => setTab(item.id)}
              >
                {active && (
                  <motion.span
                    layoutId="sanctuary-tab-bg"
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

      {tab === "ambient" ? (
        <div className="sanctuary-ambient" data-testid="sanctuary-ambient-panel">
          <div className="sanctuary-master-row">
            <button
              type="button"
              className={
                "sanctuary-play-btn" + (soundscape.playing ? " active" : "")
              }
              aria-pressed={soundscape.playing}
              onClick={onTogglePlay}
            >
              {soundscape.playing ? <Pause /> : <Play />}
              <span>{soundscape.playing ? "Đang phát" : "Bật nền"}</span>
            </button>

            <label className="sanctuary-master-slider">
              <Volume2 aria-hidden="true" />
              <input
                type="range"
                aria-label="Âm lượng tổng âm thanh nền"
                min={0}
                max={100}
                value={soundscape.master}
                style={{ "--val": `${soundscape.master}%` } as React.CSSProperties}
                onChange={(e) => onChangeMaster(Number(e.target.value))}
              />
              <span className="num">{soundscape.master}%</span>
            </label>
          </div>

          <div
            className="sanctuary-presets"
            role="group"
            aria-label="Cảnh âm thanh có sẵn"
          >
            {SOUNDSCAPE_PRESETS.map((preset) => {
              const active = soundscape.preset === preset.id;
              return (
                <button
                  key={preset.id}
                  type="button"
                  className={
                    "sanctuary-preset-btn" + (active ? " active" : "")
                  }
                  aria-pressed={active}
                  onClick={() => onSelectPreset(preset.id)}
                >
                  {preset.label}
                </button>
              );
            })}
          </div>

          <div className="sanctuary-layers">
            {SOUNDSCAPE_LAYERS.map((layer) => {
              const Icon = LAYER_ICONS[layer.id];
              const value = soundscape.layers[layer.id];
              return (
                <label
                  key={layer.id}
                  className={
                    "sanctuary-layer-row" + (value > 0 ? " lit" : "")
                  }
                  title={layer.caption}
                >
                  <span className="sanctuary-layer-name">
                    <Icon aria-hidden="true" />
                    <span>{layer.label}</span>
                  </span>
                  <input
                    type="range"
                    aria-label={`Âm lượng ${layer.label}`}
                    min={0}
                    max={100}
                    value={value}
                    style={{ "--val": `${value}%` } as React.CSSProperties}
                    onChange={(e) =>
                      onChangeLayer(layer.id, Number(e.target.value))
                    }
                  />
                  <span className="num">{value}%</span>
                </label>
              );
            })}
          </div>

          <div className="sanctuary-foot">
            <label className="check-row sanctuary-sync-check">
              <input
                type="checkbox"
                checked={soundscape.syncWithFocus}
                onChange={(e) => onToggleSyncFocus(e.target.checked)}
              />
              <span>Tự bật nền khi chạy Tập trung</span>
            </label>
          </div>
        </div>
      ) : (
        <div className="sanctuary-tasks" data-testid="sanctuary-tasks-panel">
          <form className="sanctuary-task-form" onSubmit={handleSubmit}>
            <input
              type="text"
              className="sanctuary-task-input"
              aria-label="Thêm việc cần làm"
              placeholder="Thêm việc cho phiên này..."
              maxLength={84}
              value={draft}
              onChange={(e) => setDraft(e.target.value)}
            />
            <button
              type="submit"
              className="sanctuary-add-btn"
              disabled={!draft.trim()}
              aria-label="Lưu việc cần làm"
            >
              <Plus />
              Thêm
            </button>
          </form>

          <div className="sanctuary-task-list">
            {tasks.length === 0 ? (
              <p className="sanctuary-task-empty">
                Chưa có việc nào. Thêm 1 mục ngắn để ghim vào phiên Tập trung.
              </p>
            ) : (
              tasks.map((task) => (
                <div
                  key={task.id}
                  className={
                    "sanctuary-task-row" +
                    (task.done ? " done" : "") +
                    (task.pinned ? " pinned" : "")
                  }
                  data-testid="focus-task-row"
                  data-pinned={task.pinned ? "true" : "false"}
                >
                  <label className="sanctuary-task-check">
                    <input
                      type="checkbox"
                      checked={task.done}
                      aria-label={`Đánh dấu hoàn thành "${task.text}"`}
                      onChange={() => onToggleTask(task.id)}
                    />
                    <span className="sanctuary-task-text">{task.text}</span>
                  </label>

                  <div className="sanctuary-task-actions">
                    {!task.done && (
                      <button
                        type="button"
                        className={
                          "sanctuary-icon-btn" + (task.pinned ? " active" : "")
                        }
                        aria-pressed={task.pinned}
                        aria-label={
                          task.pinned
                            ? `Bỏ ghim "${task.text}"`
                            : `Ghim "${task.text}" vào Tập trung`
                        }
                        title={
                          task.pinned
                            ? "Đang ghim trong Tập trung"
                            : "Ghim vào Tập trung"
                        }
                        onClick={() => onPinTask(task.id)}
                      >
                        <Pin />
                      </button>
                    )}
                    <button
                      type="button"
                      className="sanctuary-icon-btn"
                      aria-label={`Xoá "${task.text}"`}
                      title="Xoá"
                      onClick={() => onDeleteTask(task.id)}
                    >
                      <X />
                    </button>
                  </div>
                </div>
              ))
            )}
          </div>

          <div className="sanctuary-foot">
            <span className="sanctuary-foot-hint">
              Việc ghim hiện trong Tập trung
            </span>
            <button
              type="button"
              className="sanctuary-clear-btn"
              disabled={done === 0}
              onClick={onClearDoneTasks}
            >
              <Trash2 />
              Dọn đã xong
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
