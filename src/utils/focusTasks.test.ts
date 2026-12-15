import test from "node:test";
import assert from "node:assert/strict";
import {
  addFocusTask,
  clearCompletedFocusTasks,
  countFocusTasks,
  createStarterFocusTasks,
  deleteFocusTask,
  getPinnedFocusTask,
  normalizeFocusTasks,
  pinFocusTask,
  toggleFocusTask,
} from "./focusTasks";

test("adding, pinning, completing, and clearing focus tasks enforces single active pin", () => {
  let tasks = createStarterFocusTasks(1_000_000);
  assert.equal(getPinnedFocusTask(tasks)?.id, "task-1");

  // Empty/whitespace task is rejected
  const rejected = addFocusTask(tasks, "   ");
  assert.equal(rejected.added, false);
  assert.equal(rejected.tasks.length, tasks.length);

  // Valid task is prepended without stealing an existing pin
  const added = addFocusTask(tasks, "  Viết bài kiểm thử  ", 1_001_000);
  assert.equal(added.added, true);
  tasks = added.tasks;
  assert.equal(tasks[0].text, "Viết bài kiểm thử");
  assert.equal(tasks[0].pinned, false);
  assert.equal(getPinnedFocusTask(tasks)?.id, "task-1");

  // Pinning the new task moves the pin cleanly
  tasks = pinFocusTask(tasks, tasks[0].id);
  assert.equal(getPinnedFocusTask(tasks)?.id, tasks[0].id);
  assert.equal(tasks.filter((t) => t.pinned).length, 1);

  // Completing a pinned task unpins it and reports completedNow
  const toggled = toggleFocusTask(tasks, tasks[0].id);
  assert.equal(toggled.completedNow, true);
  tasks = toggled.tasks;
  assert.equal(getPinnedFocusTask(tasks), null);
  assert.deepEqual(countFocusTasks(tasks), { done: 1, total: 3 });

  // Clearing completed tasks removes only finished items
  tasks = clearCompletedFocusTasks(tasks);
  assert.deepEqual(countFocusTasks(tasks), { done: 0, total: 2 });

  // Deleting removes exact item
  tasks = deleteFocusTask(tasks, "task-2");
  assert.equal(tasks.length, 1);
  assert.equal(tasks[0].id, "task-1");
});

test("normalizeFocusTasks drops blanks and enforces at most one non-done pinned task", () => {
  const normalized = normalizeFocusTasks([
    { id: "a", text: "   ", done: false, pinned: true },
    { id: "b", text: "Done pinned", done: true, pinned: true },
    { id: "c", text: "First active", done: false, pinned: true },
    { id: "d", text: "Second active", done: false, pinned: true },
  ]);
  assert.equal(normalized.length, 3);
  assert.equal(normalized[0].pinned, false);
  assert.equal(normalized[1].pinned, true);
  assert.equal(normalized[2].pinned, false);
});
