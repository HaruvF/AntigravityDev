import test from "node:test";
import assert from "node:assert/strict";
import {
  initial,
  plan,
  set,
  start,
  profile,
  records,
  volume,
  templateEx,
} from "../src/core.js";
import { restore } from "../src/backup.js";
import { healthReader } from "../src/health.js";
test("warmup and backoff weights", () => {
  assert.deepEqual(
    plan(100, 5, 20, 2.5, true, true).map((s) => s.w),
    [20, 40, 60, 80, 92.5, 100, 85, 85],
  );
  assert.deepEqual(plan(100, 5, 20, 2.5, true, false).slice(-3), [
    set(100),
    set(100),
    set(100),
  ]);
});
test("warmups excluded, highest actual weight separate from estimate", () => {
  const w = start({
    name: "A",
    ex: [{ name: "Squat", sets: [set(150, 1, 1), set(120, 1), set(100, 10)] }],
  });
  w.ex[0].sets.forEach((s) => (s.done = true));
  assert.equal(volume(w), 1120);
  assert.equal(profile([w], "Epley").best.squat.w, 120);
  assert.deepEqual(
    records({ ...set(110), name: "Squat" }, [{ ...set(100), name: "Squat" }]),
    ["e1RM", "5RM", "Volume"],
  );
});
test("template stays independent through swaps and backup", () => {
  const d = initial([
    { name: "A", id: "1", ex: [{ name: "Squat", sets: [set(100)] }] },
  ]);
  d.active = start(d.plans[0]);
  d.active.ex[0] = { name: "Lunge", sets: [set(20)], original: d.active.ex[0] };
  assert.equal(
    templateEx(restore(JSON.parse(JSON.stringify(d))).active)[0].name,
    "Squat",
  );
  assert.throws(() => restore({ version: 1 }));
});
test("Android import", () => {
  const d = restore({
    schema: 12,
    workout_templates: [{ id: 2, title: "Test" }],
    template_exercises: [
      { templateId: 2, exerciseName: "Bench", setPlanSpec: "8:20:w;5:100:t" },
    ],
    workouts: [
      { name: "Test", id: 1, startedAtEpochMs: 10, finishedAtEpochMs: 20 },
    ],
    exercise_sets: [
      {
        workoutId: 1,
        exerciseName: "Bench",
        weightKg: 80,
        reps: 5,
        isCompleted: 1,
      },
    ],
  });
  assert.equal(volume(d.history[0]), 400);
  assert.equal(d.plans[0].ex[0].sets[1].t, 2);
});
test("Apple Health streamed input and overlapping step sources", () => {
  const parser = healthReader();
  for (const [source, n] of [
    ["Phone", 12],
    ["Watch", 15],
    ["Phone", 5],
  ])
    for (const c of '<Record type="HKQuantityTypeIdentifierStepCount" sourceName="' +
      source +
      '" value="' +
      n +
      '" startDate="2026-01-01"/>')
      parser.push(c);
  assert.equal(parser.result()[0].steps, 17);
});
