import {
  type AiActivitySnapshot,
  type AiActivityStatus,
  type AiSourceId,
  type McaiBridgeState,
  clearActivityEvents,
  createInitialMcaiState,
  createInitialMockSnapshot,
  runBothSourcesConcurrently,
  setPinnedSource,
  setSourceStatus,
  simulateAllDisconnected,
  simulateSingleDisconnect,
} from "./aiActivity";

export interface MockAiActivityControls {
  setSourceStatus: (sourceId: AiSourceId, status: AiActivityStatus) => void;
  runConcurrent: () => void;
  disconnectOne: (sourceId?: AiSourceId) => void;
  disconnectAll: () => void;
  resetDemo: () => void;
  simulateMcaiDisconnect: () => void;
  reconnectMcai: () => void;
}

export interface AiActivityProvider {
  readonly kind: "mock" | "windows-bridge";
  getSnapshot: () => AiActivitySnapshot;
  subscribe: (listener: (snapshot: AiActivitySnapshot) => void) => () => void;
  setPinnedSource: (sourceId: AiSourceId) => void;
  clearEvents: () => void;
  getMcaiState: () => McaiBridgeState;
  subscribeMcai: (listener: (state: McaiBridgeState) => void) => () => void;
  setMcaiEnabled: (enabled: boolean) => void;
  disconnectMcai: () => void;
  readonly mockControls?: MockAiActivityControls;
  dispose: () => void;
}

/**
 * Preview-only simulated data provider.
 * - Uses deterministic mock presence data for Codex and Google Antigravity.
 * - Does not read raw browser logs, does not require Discord, uses no Discord tokens,
 *   opens no ports, and makes no network or Tailscale modifications.
 */
export function createMockAiActivityProvider(
  initialPinned: AiSourceId = "codex",
): AiActivityProvider {
  let snapshot = createInitialMockSnapshot(Date.now(), initialPinned);
  let mcai = createInitialMcaiState();

  const snapshotListeners = new Set<(next: AiActivitySnapshot) => void>();
  const mcaiListeners = new Set<(next: McaiBridgeState) => void>();
  let connectTimer: ReturnType<typeof setTimeout> | null = null;

  const clearConnectTimer = () => {
    if (connectTimer !== null) {
      clearTimeout(connectTimer);
      connectTimer = null;
    }
  };

  const emitSnapshot = (next: AiActivitySnapshot) => {
    snapshot = next;
    for (const listener of snapshotListeners) {
      listener(snapshot);
    }
  };

  const emitMcai = (next: McaiBridgeState) => {
    mcai = next;
    for (const listener of mcaiListeners) {
      listener(mcai);
    }
  };

  const startSimulatedConnect = () => {
    clearConnectTimer();
    emitMcai({
      ...mcai,
      enabled: true,
      status: "connecting",
      lastHeartbeatAt: null,
    });
    connectTimer = setTimeout(() => {
      connectTimer = null;
      emitMcai({
        ...mcai,
        enabled: true,
        status: "connected",
        lastHeartbeatAt: Date.now(),
      });
    }, 650);
  };

  const disconnectMcai = () => {
    clearConnectTimer();
    emitMcai({
      ...createInitialMcaiState(),
      enabled: false,
      status: "disabled",
      lastHeartbeatAt: null,
    });
  };

  return {
    kind: "mock",
    getSnapshot: () => snapshot,
    subscribe: (listener) => {
      snapshotListeners.add(listener);
      return () => {
        snapshotListeners.delete(listener);
      };
    },
    setPinnedSource: (sourceId) => {
      const next = setPinnedSource(snapshot, sourceId);
      if (next !== snapshot) emitSnapshot(next);
    },
    clearEvents: () => {
      const next = clearActivityEvents(snapshot);
      if (next !== snapshot) emitSnapshot(next);
    },
    getMcaiState: () => mcai,
    subscribeMcai: (listener) => {
      mcaiListeners.add(listener);
      return () => {
        mcaiListeners.delete(listener);
      };
    },
    setMcaiEnabled: (enabled) => {
      if (!enabled) {
        disconnectMcai();
        return;
      }
      startSimulatedConnect();
    },
    disconnectMcai,
    mockControls: {
      setSourceStatus: (sourceId, status) => {
        emitSnapshot(setSourceStatus(snapshot, sourceId, status, Date.now()));
      },
      runConcurrent: () => {
        emitSnapshot(runBothSourcesConcurrently(snapshot, Date.now()));
      },
      disconnectOne: (sourceId) => {
        const target = sourceId ?? snapshot.pinnedSource;
        emitSnapshot(simulateSingleDisconnect(snapshot, target, Date.now()));
      },
      disconnectAll: () => {
        emitSnapshot(simulateAllDisconnected(snapshot, Date.now()));
      },
      resetDemo: () => {
        emitSnapshot(
          createInitialMockSnapshot(Date.now(), snapshot.pinnedSource),
        );
      },
      simulateMcaiDisconnect: () => {
        clearConnectTimer();
        if (!mcai.enabled) return;
        emitMcai({
          ...mcai,
          enabled: true,
          status: "disconnected",
          lastHeartbeatAt: mcai.lastHeartbeatAt,
        });
      },
      reconnectMcai: () => {
        if (!mcai.enabled) return;
        startSimulatedConnect();
      },
    },
    dispose: () => {
      clearConnectTimer();
      snapshotListeners.clear();
      mcaiListeners.clear();
    },
  };
}

/**
 * Future Windows local-bridge adapter contract (non-active preview placeholder).
 * When wired in a future Windows Tauri build, this adapter will subscribe to
 * Tauri IPC events from a local loopback-only (127.0.0.1) presence service
 * exposed strictly via Tailscale Serve (never Tailscale Funnel, read-only).
 */
export interface WindowsBridgeConfig {
  loopbackHost: "127.0.0.1";
  readOnly: true;
  tailscaleMode: "serve-private";
}

export const FUTURE_WINDOWS_BRIDGE_CONTRACT: WindowsBridgeConfig = {
  loopbackHost: "127.0.0.1",
  readOnly: true,
  tailscaleMode: "serve-private",
};

export function createAiActivityProvider(
  initialPinned: AiSourceId = "codex",
): AiActivityProvider {
  const offline = (id: AiSourceId, name: string, shortName: string) => ({
    id, name, shortName, status: "disconnected" as const,
    sessionStartedAt: null, projectName: null, updatedAt: 0,
  });
  let snapshot: AiActivitySnapshot = {
    sourceKind: "windows-bridge", pinnedSource: initialPinned, events: [],
    sources: {
      codex: offline("codex", "Codex", "Codex"),
      antigravity: offline("antigravity", "Google Antigravity", "Antigravity"),
    },
  };
  const listeners = new Set<(value: AiActivitySnapshot) => void>();
  const publish = (next: AiActivitySnapshot) => {
    snapshot = next;
    listeners.forEach(fn => fn(snapshot));
  };
  const timers = new Map<AiSourceId, number>();
  const receive = (event: Event) => {
    const data = (event as CustomEvent).detail;
    if (!data || !["codex", "antigravity"].includes(data.sourceId) ||
        !["idle","thinking","coding","testing","disconnected"].includes(data.status)) return;
    const id: AiSourceId = data.sourceId;
    const next = setSourceStatus(snapshot, id, data.status);
    const project = typeof data.projectName === "string" ? data.projectName.trim().slice(0, 96) : "";
    next.sources[id].projectName = data.status === "disconnected" ? null : project || null;
    publish(next);
    window.clearTimeout(timers.get(id));
    if (data.status !== "disconnected") timers.set(id, window.setTimeout(() => {
      const expired = setSourceStatus(snapshot, id, "disconnected");
      expired.sources[id].projectName = null;
      publish(expired);
    }, 60000));
  };
  return {
    kind: "windows-bridge",
    getSnapshot: () => snapshot,
    subscribe(fn) {
      listeners.add(fn);
      window.addEventListener("paw:ai-activity", receive);
      return () => {
        listeners.delete(fn);
        if (!listeners.size) window.removeEventListener("paw:ai-activity", receive);
      };
    },
    setPinnedSource: id => publish(setPinnedSource(snapshot, id)),
    clearEvents: () => publish(clearActivityEvents(snapshot)),
    getMcaiState: createInitialMcaiState,
    subscribeMcai: () => () => {},
    setMcaiEnabled: () => {},
    disconnectMcai: () => {},
    dispose() {
      window.removeEventListener("paw:ai-activity", receive);
      timers.forEach(timer => window.clearTimeout(timer));
      timers.clear();
      listeners.clear();
      snapshot = { ...snapshot, events: [], sources: {
        codex: offline("codex", "Codex", "Codex"),
        antigravity: offline("antigravity", "Google Antigravity", "Antigravity"),
      }};
    },
  };
}
