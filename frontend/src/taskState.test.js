import test from "node:test";
import assert from "node:assert/strict";
import { mergeTask, mergeSnapshot } from "./taskState.js";
test("delayed event cannot replace a newer task", () => {
  const current = [{ id: 1, version: 3, phase: "DONE" }];
  assert.equal(
    mergeTask(current, { id: 1, version: 2, phase: "TODO" }),
    current,
  );
  assert.equal(
    mergeTask(current, { id: 1, version: 3, phase: "TODO" }),
    current,
  );
  assert.equal(
    mergeTask(current, { id: 1, version: 4, phase: "IN_PROGRESS" })[0].phase,
    "IN_PROGRESS",
  );
});
test("snapshot racing a live event preserves the newest version and new cards", () => {
  const merged = mergeSnapshot(
    [{ id: 1, version: 1 }],
    [
      { id: 1, version: 2 },
      { id: 2, version: 0 },
    ],
  );
  assert.deepEqual(merged, [
    { id: 1, version: 2 },
    { id: 2, version: 0 },
  ]);
});
