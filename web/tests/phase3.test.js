import test from "node:test";
import assert from "node:assert/strict";
import { initial, references, useGhost, set, prescribe } from "../src/core.js";
import { summary } from "../src/goals.js";

const today = "2026-12-28";
function profile() {
  const d = initial([]);
  d.pinned = [
    "Barbell Bench Press - Medium Grip",
    "Barbell Squat",
    "Barbell Deadlift",
  ];
  d.logs = [
    { day: "2026-11-28", w: 92.8 },
    { day: today, w: 91 },
    { day: "2027-01-01", w: 100 },
  ];
  d.sex = "Male";
  d.android = {
    personal: {
      lift_goals: { "1.kg.0": "120", "1.kg.1": "180", "1.kg.2": "220" },
    },
  };
  const best = {
    "bench press": { w: 90 },
    squat: { w: 140 },
    deadlift: { w: 150 },
  };
  const current = { "bench press": 100, squat: 155, deadlift: 165 };
  return { d, stats: { best, current } };
}
test("combined uses demonstrated loads and complete goals only", () => {
  const { d, stats } = profile();
  const s = summary(d, stats, today);
  assert.equal(s.total, 380);
  assert.equal(s.target, 520);
  assert.ok(Math.abs(s.delta + 1.8) < 1e-6);
  assert.ok(s.dots > 0);
  delete d.android.personal.lift_goals["1.kg.1"];
  assert.equal(summary(d, stats, today).target, null);
  stats.current.squat = 0;
  assert.equal(summary(d, stats, today).dots, null);
  assert.equal(summary(d, stats, today).total, 380);
  d.pinned[1] = "Custom row";
  assert.equal(summary(d, stats, today).total, null);
});
test("weight and DOTS stay unknown with invalid or incomplete measurements", () => {
  const { d, stats } = profile();
  d.logs = [
    { day: today, w: 0 },
    { day: today, w: NaN },
  ];
  let s = summary(d, stats, today);
  assert.equal(s.w, undefined);
  assert.equal(s.dots, null);
  assert.equal(s.delta, null);
  d.logs = [{ day: today, w: 80 }];
  d.sex = null;
  s = summary(d, stats, today);
  assert.equal(s.delta, null);
  assert.equal(s.dots, null);
});
test("references keep roles and positions separate and protect effort and edits", () => {
  const exercise = {
    name: "Squat",
    sets: [0, 1, 0, 4, 8, 16, 68, 0].map((t) => prescribe(set(10, 5, t))),
  };
  const prior = {
    name: "Squat",
    sets: [1, 0, 68, 4, 0, 8, 0].map((t, i) => ({
      ...set((i + 1) * 10, i === 6 ? 0 : 8, t),
      done: true,
      rpe: 10,
    })),
  };
  const refs = references(
    [{ ex: [{ ...prior, name: "Front Squat" }, prior] }],
    exercise,
  );
  assert.deepEqual(
    refs.map((s) => s?.w),
    [20, 10, 50, 40, 60, undefined, 30, undefined],
  );
  const row = exercise.sets[0];
  Object.assign(row, { rpe: 9, t: 32 });
  useGhost(row, refs[0]);
  assert.deepEqual([row.w, row.r, row.rpe, row.t], [20, 8, 9, 32]);
  for (const flag of ["manualTarget", "done"]) {
    const edited = { ...set(85), [flag]: true };
    useGhost(edited, refs[0]);
    assert.equal(edited.w, 85);
  }
});
