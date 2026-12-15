export interface FocusTask {
  id: string;
  text: string;
  done: boolean;
  pinned: boolean;
  createdAt: number;
}

export const FOCUS_TASKS_STORAGE_KEY = "pawisland-focus-tasks-v1";
export const MAX_FOCUS_TASKS = 24;
export const MAX_TASK_LENGTH = 84;

export function createStarterFocusTasks(now = Date.now()): FocusTask[] {
  return [
    {
      id: "task-1",
      text: "Kiểm tra tiến độ Codex & Antigravity",
      done: false,
      pinned: true,
      createdAt: now - 120_000,
    },
    {
      id: "task-2",
      text: "Hoàn thiện 1 phiên tập trung 25 phút",
      done: false,
      pinned: false,
      createdAt: now - 60_000,
    },
  ];
}

export function normalizeFocusTasks(raw: unknown): FocusTask[] {
  if (!Array.isArray(raw)) return createStarterFocusTasks();
  let seenPinned = false;
  const cleaned: FocusTask[] = [];
  for (const item of raw) {
    if (!item || typeof item !== "object") continue;
    const obj = item as Record<string, unknown>;
    const text =
      typeof obj.text === "string"
        ? obj.text.trim().slice(0, MAX_TASK_LENGTH)
        : "";
    if (!text) continue;
    const done = obj.done === true;
    const wantPin = obj.pinned === true && !done && !seenPinned;
    if (wantPin) seenPinned = true;
    cleaned.push({
      id:
        typeof obj.id === "string" && obj.id.trim()
          ? obj.id.trim()
          : `task-${cleaned.length + 1}`,
      text,
      done,
      pinned: wantPin,
      createdAt:
        typeof obj.createdAt === "number" && Number.isFinite(obj.createdAt)
          ? obj.createdAt
          : Date.now(),
    });
    if (cleaned.length >= MAX_FOCUS_TASKS) break;
  }
  return cleaned;
}

export function readFocusTasks(): FocusTask[] {
  try {
    const raw = localStorage.getItem(FOCUS_TASKS_STORAGE_KEY);
    if (!raw) return createStarterFocusTasks();
    return normalizeFocusTasks(JSON.parse(raw));
  } catch {
    return createStarterFocusTasks();
  }
}

export function writeFocusTasks(tasks: FocusTask[]): void {
  try {
    localStorage.setItem(FOCUS_TASKS_STORAGE_KEY, JSON.stringify(tasks));
  } catch {
    // Ignore storage quota errors
  }
}

export function addFocusTask(
  tasks: FocusTask[],
  rawText: string,
  now = Date.now(),
): { tasks: FocusTask[]; added: boolean } {
  const text = rawText.trim().slice(0, MAX_TASK_LENGTH);
  if (!text) return { tasks, added: false };
  const hasPinned = tasks.some((t) => t.pinned && !t.done);
  const next: FocusTask = {
    id: `task-${now}-${Math.floor(Math.random() * 1000)}`,
    text,
    done: false,
    pinned: !hasPinned,
    createdAt: now,
  };
  return {
    tasks: [next, ...tasks].slice(0, MAX_FOCUS_TASKS),
    added: true,
  };
}

export function toggleFocusTask(
  tasks: FocusTask[],
  id: string,
): { tasks: FocusTask[]; completedNow: boolean } {
  let completedNow = false;
  const next = tasks.map((task) => {
    if (task.id !== id) return task;
    const nextDone = !task.done;
    if (nextDone) completedNow = true;
    return {
      ...task,
      done: nextDone,
      pinned: nextDone ? false : task.pinned,
    };
  });
  return { tasks: next, completedNow };
}

export function pinFocusTask(tasks: FocusTask[], id: string): FocusTask[] {
  const target = tasks.find((t) => t.id === id);
  if (!target || target.done) return tasks;
  const unpinning = target.pinned;
  return tasks.map((task) => ({
    ...task,
    pinned: unpinning ? false : task.id === id,
  }));
}

export function deleteFocusTask(tasks: FocusTask[], id: string): FocusTask[] {
  return tasks.filter((t) => t.id !== id);
}

export function clearCompletedFocusTasks(tasks: FocusTask[]): FocusTask[] {
  return tasks.filter((t) => !t.done);
}

export function getPinnedFocusTask(tasks: FocusTask[]): FocusTask | null {
  return tasks.find((t) => t.pinned && !t.done) ?? null;
}

export function countFocusTasks(tasks: FocusTask[]): {
  done: number;
  total: number;
} {
  let done = 0;
  for (const t of tasks) {
    if (t.done) done++;
  }
  return { done, total: tasks.length };
}
