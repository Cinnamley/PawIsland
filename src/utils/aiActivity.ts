export type AiSourceId = "codex" | "antigravity";

export type AiActivityStatus =
  | "idle"
  | "thinking"
  | "coding"
  | "testing"
  | "disconnected";

export type McaiConnectionStatus =
  | "disabled"
  | "connecting"
  | "connected"
  | "disconnected";

export type AiDataSourceKind = "mock" | "windows-bridge";

export interface AiSourceState {
  id: AiSourceId;
  name: string;
  shortName: string;
  status: AiActivityStatus;
  sessionStartedAt: number | null;
  projectName: string | null;
  updatedAt: number;
}

export interface AiActivityEvent {
  id: string;
  sourceId: AiSourceId;
  fromStatus: AiActivityStatus | null;
  toStatus: AiActivityStatus;
  at: number;
}

export interface AiActivitySnapshot {
  sourceKind: AiDataSourceKind;
  pinnedSource: AiSourceId;
  sources: Record<AiSourceId, AiSourceState>;
  events: AiActivityEvent[];
}

export interface McaiBridgeState {
  enabled: boolean;
  status: McaiConnectionStatus;
  mode: "read-only";
  transport: "localhost-tailscale-serve";
  endpointHint: string;
  lastHeartbeatAt: number | null;
}

export interface McaiReadOnlySourcePayload {
  id: AiSourceId;
  name: string;
  status: AiActivityStatus;
  sessionStartedAt: number | null;
  projectName?: string;
}

export interface McaiReadOnlyPayload {
  schemaVersion: 1;
  mode: "read-only";
  sourceKind: AiDataSourceKind;
  pinnedSource: AiSourceId;
  generatedAt: number;
  sources: McaiReadOnlySourcePayload[];
}

export interface CompactAiPresence {
  sourceId: AiSourceId;
  shortName: string;
  name: string;
  status: AiActivityStatus;
  statusLabel: string;
  otherActive: boolean;
  followedAutomatically: boolean;
}

export interface PetEarReaction {
  leftDeg: number;
  rightDeg: number;
}

export const MAX_ACTIVITY_EVENTS = 8;

export const AI_SOURCE_ORDER: readonly AiSourceId[] = [
  "codex",
  "antigravity",
] as const;

export const AI_STATUS_ORDER: readonly AiActivityStatus[] = [
  "idle",
  "thinking",
  "coding",
  "testing",
  "disconnected",
] as const;

export const AI_STATUS_LABELS: Record<AiActivityStatus, string> = {
  idle: "Nghỉ",
  thinking: "Đang suy nghĩ",
  coding: "Đang sửa code",
  testing: "Đang kiểm thử",
  disconnected: "Mất kết nối",
};

export const MCAI_STATUS_LABELS: Record<McaiConnectionStatus, string> = {
  disabled: "Chưa bật",
  connecting: "Đang kết nối",
  connected: "Đã kết nối",
  disconnected: "Mất kết nối",
};

export function isAiStatusActive(status: AiActivityStatus): boolean {
  return status === "thinking" || status === "coding" || status === "testing";
}

export function createInitialMockSnapshot(
  now = Date.now(),
  pinnedSource: AiSourceId = "codex",
): AiActivitySnapshot {
  const codexStart = now - (12 * 60 + 18) * 1000;
  const antiStart = now - (4 * 60 + 35) * 1000;
  return {
    sourceKind: "mock",
    pinnedSource,
    sources: {
      codex: {
        id: "codex",
        name: "Codex",
        shortName: "Codex",
        status: "coding",
        sessionStartedAt: codexStart,
        projectName: "pawisland-desktop",
        updatedAt: now,
      },
      antigravity: {
        id: "antigravity",
        name: "Google Antigravity",
        shortName: "Antigravity",
        status: "thinking",
        sessionStartedAt: antiStart,
        projectName: "tailscale-presence-bridge",
        updatedAt: now,
      },
    },
    events: [
      {
        id: `init-anti-${antiStart}`,
        sourceId: "antigravity",
        fromStatus: "idle",
        toStatus: "thinking",
        at: antiStart,
      },
      {
        id: `init-codex-${codexStart}`,
        sourceId: "codex",
        fromStatus: "thinking",
        toStatus: "coding",
        at: codexStart,
      },
    ],
  };
}

export function createInitialMcaiState(): McaiBridgeState {
  return {
    enabled: false,
    status: "disabled",
    mode: "read-only",
    transport: "localhost-tailscale-serve",
    endpointHint: "127.0.0.1:47831 · Tailscale Serve (chỉ đọc)",
    lastHeartbeatAt: null,
  };
}

/**
 * Updates one source's status while strictly preserving `sessionStartedAt`
 * across all connected states in the same session.
 * Only disconnecting clears `sessionStartedAt`; reconnecting starts a new session.
 */
export function setSourceStatus(
  snapshot: AiActivitySnapshot,
  sourceId: AiSourceId,
  nextStatus: AiActivityStatus,
  now = Date.now(),
): AiActivitySnapshot {
  const current = snapshot.sources[sourceId];
  if (!current) return snapshot;

  let nextSessionStart = current.sessionStartedAt;
  if (nextStatus === "disconnected") {
    nextSessionStart = null;
  } else if (current.status === "disconnected" || nextSessionStart === null) {
    nextSessionStart = now;
  }

  const changed = current.status !== nextStatus;
  const nextEvents = changed
    ? [
        {
          id: `${sourceId}-${nextStatus}-${now}-${snapshot.events.length}`,
          sourceId,
          fromStatus: current.status,
          toStatus: nextStatus,
          at: now,
        },
        ...snapshot.events,
      ].slice(0, MAX_ACTIVITY_EVENTS)
    : snapshot.events;

  return {
    ...snapshot,
    sources: {
      ...snapshot.sources,
      [sourceId]: {
        ...current,
        status: nextStatus,
        sessionStartedAt: nextSessionStart,
        updatedAt: now,
      },
    },
    events: nextEvents,
  };
}

export function clearActivityEvents(
  snapshot: AiActivitySnapshot,
): AiActivitySnapshot {
  if (snapshot.events.length === 0) return snapshot;
  return {
    ...snapshot,
    events: [],
  };
}

/**
 * Pins a source to the compact bar without resetting either source's session clock.
 */
export function setPinnedSource(
  snapshot: AiActivitySnapshot,
  sourceId: AiSourceId,
): AiActivitySnapshot {
  if (snapshot.pinnedSource === sourceId) return snapshot;
  return {
    ...snapshot,
    pinnedSource: sourceId,
  };
}

export function runBothSourcesConcurrently(
  snapshot: AiActivitySnapshot,
  now = Date.now(),
): AiActivitySnapshot {
  let next = setSourceStatus(snapshot, "codex", "coding", now);
  next = setSourceStatus(next, "antigravity", "testing", now);
  return next;
}

export function simulateSingleDisconnect(
  snapshot: AiActivitySnapshot,
  target: AiSourceId,
  now = Date.now(),
): AiActivitySnapshot {
  const other: AiSourceId = target === "codex" ? "antigravity" : "codex";
  let next = setSourceStatus(snapshot, target, "disconnected", now);
  if (next.sources[other].status === "disconnected") {
    next = setSourceStatus(
      next,
      other,
      other === "codex" ? "coding" : "thinking",
      now,
    );
  }
  return next;
}

export function simulateAllDisconnected(
  snapshot: AiActivitySnapshot,
  now = Date.now(),
): AiActivitySnapshot {
  let next = setSourceStatus(snapshot, "codex", "disconnected", now);
  next = setSourceStatus(next, "antigravity", "disconnected", now);
  return next;
}

export function areBothSourcesDisconnected(
  snapshot: AiActivitySnapshot,
): boolean {
  return (
    snapshot.sources.codex.status === "disconnected" &&
    snapshot.sources.antigravity.status === "disconnected"
  );
}

/**
 * Resolves what should appear on the collapsed bar.
 * - Returns null when AI Activity is disabled OR both sources lost signal
 *   so the bar collapses cleanly to its legacy layout with zero empty space.
 * - When `autoFollow` is enabled and the pinned source is idle/disconnected
 *   while the other source is actively working, automatically displays the active source.
 * - Reports `otherActive` when both sources are actively running in parallel.
 */
export function resolveCompactPresence(
  snapshot: AiActivitySnapshot,
  aiEnabled: boolean,
  autoFollow = false,
): CompactAiPresence | null {
  if (!aiEnabled) return null;
  if (areBothSourcesDisconnected(snapshot)) return null;

  const pinned = snapshot.sources[snapshot.pinnedSource];
  const otherId: AiSourceId =
    snapshot.pinnedSource === "codex" ? "antigravity" : "codex";
  const other = snapshot.sources[otherId];

  const followedAutomatically =
    autoFollow && !isAiStatusActive(pinned.status) && isAiStatusActive(other.status);
  const chosen = followedAutomatically ? other : pinned;
  const companion = followedAutomatically ? pinned : other;

  return {
    sourceId: chosen.id,
    shortName: chosen.shortName,
    name: chosen.name,
    status: chosen.status,
    statusLabel: AI_STATUS_LABELS[chosen.status],
    otherActive:
      isAiStatusActive(chosen.status) && isAiStatusActive(companion.status),
    followedAutomatically,
  };
}

export function formatEventClock(epochMs: number): string {
  if (!Number.isFinite(epochMs)) return "--:--";
  return new Date(epochMs).toLocaleTimeString("vi-VN", {
    hour: "2-digit",
    minute: "2-digit",
  });
}

/**
 * Formats elapsed session time in tabular mm:ss or h:mm:ss.
 * Returns "--:--" when disconnected / no active session.
 */
export function formatSessionElapsed(
  sessionStartedAt: number | null,
  now = Date.now(),
): string {
  if (sessionStartedAt === null || !Number.isFinite(sessionStartedAt)) {
    return "--:--";
  }
  const totalSec = Math.max(0, Math.floor((now - sessionStartedAt) / 1000));
  const hrs = Math.floor(totalSec / 3600);
  const mins = Math.floor((totalSec % 3600) / 60);
  const secs = totalSec % 60;
  if (hrs > 0) {
    return `${hrs}:${mins.toString().padStart(2, "0")}:${secs.toString().padStart(2, "0")}`;
  }
  return `${mins.toString().padStart(2, "0")}:${secs.toString().padStart(2, "0")}`;
}

/**
 * Builds the strict read-only payload exposed to MCAI over Tailscale Serve.
 * - Returns null when AI Activity is off, MCAI is off, or MCAI is not connected.
 * - Exposes ONLY source id/name, status, sessionStartedAt, and optional projectName (only when opted in).
 * - Never includes prompts, chat logs, file names, paths, tokens, or quota.
 */
export function buildMcaiReadOnlyPayload(
  snapshot: AiActivitySnapshot,
  options: {
    aiEnabled: boolean;
    showProject: boolean;
    mcai: McaiBridgeState;
    now?: number;
  },
): McaiReadOnlyPayload | null {
  if (
    !options.aiEnabled ||
    !options.mcai.enabled ||
    options.mcai.status !== "connected"
  ) {
    return null;
  }

  const sources: McaiReadOnlySourcePayload[] = AI_SOURCE_ORDER.map((id) => {
    const src = snapshot.sources[id];
    const base: McaiReadOnlySourcePayload = {
      id: src.id,
      name: src.name,
      status: src.status,
      sessionStartedAt: src.sessionStartedAt,
    };
    if (options.showProject && src.projectName) {
      base.projectName = src.projectName;
    }
    return base;
  });

  return {
    schemaVersion: 1,
    mode: "read-only",
    sourceKind: snapshot.sourceKind,
    pinnedSource: snapshot.pinnedSource,
    generatedAt: options.now ?? Date.now(),
    sources,
  };
}

/**
 * Computes gentle furry ear angle offsets (degrees) for the shark-hoodie mascot.
 * Respects reduced-motion strictly (returns zero offsets when reducedMotion is true)
 * and never adds typing hand gestures.
 */
export function computePetEarReaction(
  status: AiActivityStatus | null,
  elapsedSec: number,
  reducedMotion: boolean,
  calm: boolean,
): PetEarReaction {
  if (!status || reducedMotion) {
    return { leftDeg: 0, rightDeg: 0 };
  }

  const scale = calm ? 0.62 : 1.0;

  switch (status) {
    case "idle":
      return {
        leftDeg: -1.6 * scale,
        rightDeg: 1.6 * scale,
      };
    case "thinking":
      return {
        leftDeg: (5.2 + Math.sin(elapsedSec * 1.4) * 1.4) * scale,
        rightDeg: (-2.0 + Math.cos(elapsedSec * 1.1) * 1.0) * scale,
      };
    case "coding":
      return {
        leftDeg: (3.8 + Math.sin(elapsedSec * 2.2) * 1.6) * scale,
        rightDeg: (-3.8 - Math.sin(elapsedSec * 2.2 + 0.5) * 1.6) * scale,
      };
    case "testing":
      return {
        leftDeg: (5.0 + Math.sin(elapsedSec * 3.0) * 2.4) * scale,
        rightDeg: (-5.0 + Math.cos(elapsedSec * 3.0) * 2.4) * scale,
      };
    case "disconnected":
      return {
        leftDeg: -7.2 * scale,
        rightDeg: 7.2 * scale,
      };
  }
}
