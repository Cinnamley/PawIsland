import test from "node:test";
import assert from "node:assert/strict";
import {
  MAX_ACTIVITY_EVENTS,
  buildMcaiReadOnlyPayload,
  clearActivityEvents,
  computePetEarReaction,
  createInitialMcaiState,
  createInitialMockSnapshot,
  formatSessionElapsed,
  resolveCompactPresence,
  runBothSourcesConcurrently,
  setPinnedSource,
  setSourceStatus,
  simulateAllDisconnected,
  simulateSingleDisconnect,
} from "./aiActivity";
import { createMockAiActivityProvider } from "./aiActivityProvider";
import { DEFAULT_PREFS, normalizePrefs } from "./prefs";

test("switching status within an active session or changing pinned source never resets session clocks", () => {
  const t0 = 1_700_000_000_000;
  let snap = createInitialMockSnapshot(t0, "codex");
  const codexStart = snap.sources.codex.sessionStartedAt;
  const antiStart = snap.sources.antigravity.sessionStartedAt;

  assert.ok(codexStart !== null && antiStart !== null);
  assert.notEqual(codexStart, antiStart);

  // Switch Codex status across active/idle states in same session
  snap = setSourceStatus(snap, "codex", "testing", t0 + 15_000);
  snap = setSourceStatus(snap, "codex", "thinking", t0 + 30_000);
  snap = setSourceStatus(snap, "codex", "idle", t0 + 45_000);
  snap = setSourceStatus(snap, "codex", "coding", t0 + 60_000);
  assert.equal(snap.sources.codex.sessionStartedAt, codexStart);
  assert.equal(snap.sources.antigravity.sessionStartedAt, antiStart);

  // Switch pinned source back and forth
  snap = setPinnedSource(snap, "antigravity");
  assert.equal(snap.pinnedSource, "antigravity");
  assert.equal(snap.sources.codex.sessionStartedAt, codexStart);
  assert.equal(snap.sources.antigravity.sessionStartedAt, antiStart);

  // Concurrent run preserves already-connected session timestamps
  snap = runBothSourcesConcurrently(snap, t0 + 90_000);
  assert.equal(snap.sources.codex.status, "coding");
  assert.equal(snap.sources.antigravity.status, "testing");
  assert.equal(snap.sources.codex.sessionStartedAt, codexStart);
  assert.equal(snap.sources.antigravity.sessionStartedAt, antiStart);
});

test("disconnect clears sessionStartedAt and reconnect starts a fresh session", () => {
  const t0 = 1_700_000_000_000;
  let snap = createInitialMockSnapshot(t0, "codex");
  const antiStart = snap.sources.antigravity.sessionStartedAt;

  snap = simulateSingleDisconnect(snap, "codex", t0 + 10_000);
  assert.equal(snap.sources.codex.status, "disconnected");
  assert.equal(snap.sources.codex.sessionStartedAt, null);
  assert.equal(formatSessionElapsed(snap.sources.codex.sessionStartedAt, t0 + 15_000), "--:--");
  assert.equal(snap.sources.antigravity.sessionStartedAt, antiStart);

  // Reconnect Codex -> starts fresh session at t0 + 25_000
  snap = setSourceStatus(snap, "codex", "thinking", t0 + 25_000);
  assert.equal(snap.sources.codex.sessionStartedAt, t0 + 25_000);
  assert.equal(formatSessionElapsed(snap.sources.codex.sessionStartedAt, t0 + 90_000), "01:05");
});

test("resolveCompactPresence hides completely when disabled or both sources disconnect", () => {
  const t0 = 1_700_000_000_000;
  const snap = createInitialMockSnapshot(t0, "codex");

  const active = resolveCompactPresence(snap, true);
  assert.ok(active !== null);
  assert.equal(active.sourceId, "codex");
  assert.equal(active.statusLabel, "Đang sửa code");

  // Feature disabled -> null (returns to legacy layout, zero empty gap)
  assert.equal(resolveCompactPresence(snap, false), null);

  // Pinned source disconnected while other source still online -> shows Mất kết nối
  const oneDown = simulateSingleDisconnect(snap, "codex", t0 + 5_000);
  const pinnedDown = resolveCompactPresence(oneDown, true);
  assert.ok(pinnedDown !== null);
  assert.equal(pinnedDown.sourceId, "codex");
  assert.equal(pinnedDown.statusLabel, "Mất kết nối");

  // Both sources disconnected -> null (returns to legacy layout, zero empty gap)
  const bothDown = simulateAllDisconnected(snap, t0 + 10_000);
  assert.equal(resolveCompactPresence(bothDown, true), null);
});

test("buildMcaiReadOnlyPayload enforces default-off, disconnect stop, and strict field allowlist", () => {
  const t0 = 1_700_000_000_000;
  const snap = createInitialMockSnapshot(t0, "codex");
  const initialMcai = createInitialMcaiState();

  // Default OFF -> serves nothing
  assert.equal(initialMcai.enabled, false);
  assert.equal(initialMcai.status, "disabled");
  assert.equal(
    buildMcaiReadOnlyPayload(snap, {
      aiEnabled: true,
      showProject: false,
      mcai: initialMcai,
      now: t0,
    }),
    null,
  );

  // Connecting or Disconnected -> serves nothing
  assert.equal(
    buildMcaiReadOnlyPayload(snap, {
      aiEnabled: true,
      showProject: true,
      mcai: { ...initialMcai, enabled: true, status: "connecting" },
      now: t0,
    }),
    null,
  );
  assert.equal(
    buildMcaiReadOnlyPayload(snap, {
      aiEnabled: true,
      showProject: true,
      mcai: { ...initialMcai, enabled: true, status: "disconnected" },
      now: t0,
    }),
    null,
  );

  // Connected with showProject OFF -> projectName strictly omitted
  const connected = { ...initialMcai, enabled: true, status: "connected" as const };
  const withoutProject = buildMcaiReadOnlyPayload(snap, {
    aiEnabled: true,
    showProject: false,
    mcai: connected,
    now: t0,
  });
  assert.ok(withoutProject !== null);
  assert.equal(withoutProject.mode, "read-only");
  assert.equal(withoutProject.sources.length, 2);
  for (const s of withoutProject.sources) {
    assert.deepEqual(Object.keys(s).sort(), [
      "id",
      "name",
      "sessionStartedAt",
      "status",
    ]);
  }

  // Connected with showProject ON -> includes projectName only
  const withProject = buildMcaiReadOnlyPayload(snap, {
    aiEnabled: true,
    showProject: true,
    mcai: connected,
    now: t0,
  });
  assert.ok(withProject !== null);
  assert.equal(withProject.sources[0].projectName, "pawisland-desktop");
  assert.equal(withProject.sources[1].projectName, "tailscale-presence-bridge");

  // AI Activity master switch OFF -> serves nothing even if MCAI was connected
  assert.equal(
    buildMcaiReadOnlyPayload(snap, {
      aiEnabled: false,
      showProject: true,
      mcai: connected,
      now: t0,
    }),
    null,
  );
});

test("computePetEarReaction respects reduced motion strictly and differentiates statuses", () => {
  assert.deepEqual(computePetEarReaction("coding", 1.5, true, false), {
    leftDeg: 0,
    rightDeg: 0,
  });
  assert.deepEqual(computePetEarReaction(null, 1.5, false, false), {
    leftDeg: 0,
    rightDeg: 0,
  });

  const thinking = computePetEarReaction("thinking", 0, false, false);
  const disconnected = computePetEarReaction("disconnected", 0, false, false);
  assert.ok(thinking.leftDeg > 0);
  assert.ok(disconnected.leftDeg < 0);
  assert.ok(disconnected.rightDeg > 0);
});

test("mock provider manages MCAI disconnect and prefs default showProject to false", () => {
  assert.equal(DEFAULT_PREFS.aiShowProject, false);
  assert.equal(normalizePrefs({}).aiShowProject, false);
  assert.equal(normalizePrefs({ aiShowProject: true }).aiShowProject, true);

  const provider = createMockAiActivityProvider("codex");
  assert.equal(provider.getMcaiState().status, "disabled");
  provider.setMcaiEnabled(true);
  assert.equal(provider.getMcaiState().status, "connecting");
  provider.disconnectMcai();
  assert.equal(provider.getMcaiState().enabled, false);
  assert.equal(provider.getMcaiState().status, "disabled");
  provider.dispose();
});

test("resolveCompactPresence reports otherActive for parallel work and supports autoFollow", () => {
  const t0 = 1_700_000_000_000;
  let snap = createInitialMockSnapshot(t0, "codex");

  // Both Codex (coding) and Antigravity (thinking) are active
  const bothActive = resolveCompactPresence(snap, true, false);
  assert.ok(bothActive !== null);
  assert.equal(bothActive.sourceId, "codex");
  assert.equal(bothActive.otherActive, true);
  assert.equal(bothActive.followedAutomatically, false);

  // When pinned Codex goes idle, autoFollow=false stays on Codex, autoFollow=true follows Antigravity
  snap = setSourceStatus(snap, "codex", "idle", t0 + 5_000);
  const manual = resolveCompactPresence(snap, true, false);
  assert.ok(manual !== null);
  assert.equal(manual.sourceId, "codex");
  assert.equal(manual.otherActive, false);

  const auto = resolveCompactPresence(snap, true, true);
  assert.ok(auto !== null);
  assert.equal(auto.sourceId, "antigravity");
  assert.equal(auto.statusLabel, "Đang suy nghĩ");
  assert.equal(auto.followedAutomatically, true);
  assert.equal(auto.otherActive, false);
});

test("session transition log records changes, caps length, and clears cleanly", () => {
  const t0 = 1_700_000_000_000;
  let snap = createInitialMockSnapshot(t0, "codex");
  const baseCount = snap.events.length;

  // No-op status change adds no duplicate event
  snap = setSourceStatus(snap, "codex", "coding", t0 + 1_000);
  assert.equal(snap.events.length, baseCount);

  // Repeated transitions cap strictly at MAX_ACTIVITY_EVENTS
  const cycle = ["thinking", "testing", "idle", "coding"] as const;
  for (let i = 0; i < 12; i++) {
    snap = setSourceStatus(snap, "codex", cycle[i % cycle.length], t0 + (i + 2) * 1_000);
  }
  assert.equal(snap.events.length, MAX_ACTIVITY_EVENTS);
  assert.equal(snap.events[0].sourceId, "codex");
  assert.equal(snap.events[0].toStatus, "coding");

  const cleared = clearActivityEvents(snap);
  assert.equal(cleared.events.length, 0);
});
