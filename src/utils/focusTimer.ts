export const FOCUS_PRESETS = [15, 25, 45] as const;

export interface FocusState {
  minutes: number;
  durationSec: number;
  remainingSec: number;
  running: boolean;
  completed: boolean;
}

export function createFocusState(minutes = 25): FocusState {
  const safeMinutes = Math.max(1, Math.min(120, Math.round(minutes)));
  const durationSec = safeMinutes * 60;
  return {
    minutes: safeMinutes,
    durationSec,
    remainingSec: durationSec,
    running: false,
    completed: false,
  };
}

export function selectFocusPreset(minutes: number): FocusState {
  return createFocusState(minutes);
}

export function toggleFocus(state: FocusState): FocusState {
  if (state.completed || state.remainingSec <= 0) {
    return {
      ...createFocusState(state.minutes),
      running: true,
    };
  }
  return {
    ...state,
    running: !state.running,
  };
}

export function resetFocus(state: FocusState): FocusState {
  return createFocusState(state.minutes);
}

export function tickFocus(
  state: FocusState,
  deltaSec = 1,
): { state: FocusState; justCompleted: boolean } {
  if (!state.running || deltaSec <= 0) {
    return { state, justCompleted: false };
  }
  const nextRemaining = Math.max(0, state.remainingSec - deltaSec);
  if (nextRemaining === 0) {
    return {
      state: {
        ...state,
        remainingSec: 0,
        running: false,
        completed: true,
      },
      justCompleted: true,
    };
  }
  return {
    state: {
      ...state,
      remainingSec: nextRemaining,
    },
    justCompleted: false,
  };
}

export function formatFocusCountdown(remainingSec: number): string {
  const clamped = Math.max(0, Math.ceil(remainingSec));
  const mins = Math.floor(clamped / 60);
  const secs = clamped % 60;
  return `${mins.toString().padStart(2, "0")}:${secs.toString().padStart(2, "0")}`;
}

export function focusProgress(state: FocusState): number {
  if (state.durationSec <= 0) return 0;
  return Math.max(
    0,
    Math.min(1, (state.durationSec - state.remainingSec) / state.durationSec),
  );
}
