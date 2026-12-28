import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import {
  initial,
  set,
  start,
  max,
  templateEx,
  useGhost,
  refreshRecords,
  records,
  missed,
} from "../src/core.js";
import { backup, restore } from "../src/backup.js";
import { replacementSets, coachPlan } from "../src/native.js";
import { importCsv, liftTrend } from "../src/history.js";

const sample = (w, r = 5, t = 0, rpe = 8) => ({
  ...set(w, r, t),
  done: true,
  rpe,
});
const exercise = (...sets) => ({ name: "Bench", sets });
const workout = (time, ...sets) => ({
  id: String(time),
  name: "A",
  start: time,
  end: time + 1,
  ex: [exercise(...sets)],
});

test("same strength fixtures as Android", () => {
  const rows = readFileSync(
    new URL("../../app/src/test/resources/strength.csv", import.meta.url),
    "utf8",
  )
    .trim()
    .split("\n");
  for (const line of rows.slice(1)) {
    const [name, formula, w, r, rpe, t, target, estimate] = line.split(",");
    assert.ok(
      Math.abs(
        max(
          {
            name,
            w: +w,
            r: +r,
            t: +t,
            rpe: rpe ? +rpe : null,
            targetReps: target ? +target : null,
          },
          formula,
        ) - Number(estimate),
      ) < 1e-6,
      line,
    );
  }
});

test("ghost, repeat, template and coach never import observed effort", () => {
  const w = workout(1, sample(90, 5, 34, 10), sample(75, 6, 4));
  const pending = set(30);
  useGhost(pending, w.ex[0].sets[0]);
  assert.equal(pending.rpe, undefined);
  assert.equal(pending.t, 0);
  const active = start(w);
  for (const ex of [
    active.ex,
    templateEx(w),
    coachPlan("Bench", [w], [w], 2.5).ex,
  ]) {
    assert.equal(ex[0].sets[0].t, 2);
    assert.equal(ex[0].sets[0].rpe, undefined);
  }
  active.ex[0].sets[0].w = 100;
  assert.equal(active.ex[0].sets[1].w, 75);
  assert.equal(w.ex[0].sets[0].rpe, 10);
});

test("failure, missed reps and comparable decline block automatic increases", () => {
  const easy = exercise(sample(100), sample(100), sample(100));
  const review = (...xs) =>
    recommendations(
      {
        history: xs.map((x, i) => workout(10 - i, ...x.sets)),
        step: 2.5,
        unit: "kg",
      },
      new Map(),
      11,
    ).get("Bench");
  assert.equal(review(easy), undefined);
  for (const s of [
    sample(100, 5, 32),
    { ...sample(100), targetReps: 6 },
    sample(100, 0),
  ]) {
    assert.equal(review(exercise(s, s, s), easy).canApply, false);
  }
  assert.equal(missed({ ...sample(100, 5, 32, 10), targetReps: 5 }), false);
  assert.equal(missed({ ...sample(100, 5, 0, 10), targetReps: 6 }), true);
  assert.equal(
    review(easy, exercise(sample(100, 6), sample(100), sample(100))).status,
    "TEMPORARY",
  );
});

import { recommendations } from "../src/progression.js";
test("replacement skips invalid and different variations", () => {
  const history = [
    workout(3, sample(90, 0), sample(100, 6, 8)),
    workout(2, sample(70)),
    workout(1, sample(40)),
  ];
  assert.equal(replacementSets(history, "Bench")[0].w, 70);
  assert.deepEqual(replacementSets(history, "Squat"), []);
});

test("lifetime badges after import, period filtering, edit, variation and deletion", () => {
  const d = initial([]);
  d.history = importCsv(
    "Date,Workout,Exercise,Set,kg,Reps,RPE,Tag mask,target_reps\n2020-01-01,A,Bench,1,120,5,10,0,5\n2025-01-01,B,Bench,1,105,5,10,32,5\n2025-01-02,C,Bench,1,110,5,10,0,5",
    [],
  ).reverse();
  refreshRecords(d);
  const latest = d.history[0].ex[0].sets[0];
  assert.equal(
    liftTrend(d.history, "Bench", "Auto", 365, Date.parse("2025-02-01")).length,
    2,
  );
  assert.ok(!latest.pr?.length);
  d.history.pop();
  refreshRecords(d);
  assert.deepEqual(latest.pr, ["e1RM", "5RM", "Volume"]);
  latest.w = 95;
  refreshRecords(d);
  assert.deepEqual(latest.pr, []);
  assert.deepEqual(
    records({ ...sample(140, 5, 8), name: "Bench" }, [
      { ...sample(100), name: "Bench" },
    ]),
    [],
  );
});

test("CSV reserve converts once and explicit RPE wins", () => {
  const [w] = importCsv(
    "Date,Workout,Exercise,Set,kg,Reps,RPE,RIR\n2025-01-01,A,Bench,1,100,5,,1.5\n2025-01-01,A,Bench,2,100,5,9,2",
    [],
  );
  assert.deepEqual(
    w.ex[0].sets.map((s) => s.rpe),
    [8.5, 9],
  );
});

test("extreme typos cannot earn records or pollute the baseline", () => {
  const d = initial([]);
  d.history = [110, 250, 100].map((kg, i) => workout(3 - i, sample(kg)));
  refreshRecords(d);
  assert.ok(!d.history[1].ex[0].sets[0].pr?.length);
  assert.ok(d.history[0].ex[0].sets[0].pr.length);
});

test("failed zero-rep CSV attempts remain in history without a record", () => {
  const [work] = importCsv(
    "Date,Workout,Exercise,Set,kg,Reps,RPE,Tag mask\n2025-01-01,A,Bench,1,150,0,10,32",
    [],
  );
  const s = work.ex[0].sets[0];
  assert.equal(s.r, 0);
  assert.ok(missed(s));
  assert.equal(max({ ...s, name: "Bench" }), 0);
});

test("versioned backup restores portable state, old backups and Android metadata", () => {
  const d = initial([{ id: "a", name: "A", ex: [exercise(set(80))] }]);
  d.active = start(d.plans[0]);
  d.active.pause = 15;
  d.history = [workout(1, sample(80))];
  d.folders = ["Empty"];
  d.logs = [{ day: "2025-01-01", w: 82 }];
  d.schedule = { "2025-01-01": "a" };
  d.custom = [{ name: "Lift", group: "LEGS", equipment: "bar" }];
  d.notify = true;
  const snapshot = JSON.parse(backup(d));
  assert.ok(!("notify" in snapshot));
  assert.deepEqual(restore(snapshot), {
    ...JSON.parse(JSON.stringify(d)),
    notify: false,
    archiveVersion: 2,
  });
  assert.equal(restore({ ...d }).active.pause, 15);
  assert.throws(() => restore({ ...snapshot, archiveVersion: 999 }));
  assert.throws(() => restore({ ...snapshot, plans: null }));
  const personal = {
    preferences: { template_folders: "A|Empty", athlete_name: "Test" },
    lift_goals: { "12.kg.0": "120" },
  };
  assert.throws(() =>
    restore({
      schema: 12,
      workouts: [],
      exercise_sets: [{ workoutId: 1 }],
      workout_templates: [],
    }),
  );
  const converted = restore({
    schema: 13,
    archiveVersion: 2,
    personal,
    workouts: [],
    exercise_sets: [],
    exercise_catalog: [],
    workout_templates: [],
    template_exercises: [],
    equipment: [],
    scheduled_workouts: [],
    weight_logs: [],
    body_measurements: [],
  });
  assert.deepEqual(converted.folders, ["A", "Empty"]);
  assert.deepEqual(
    restore(JSON.parse(backup(converted))).android.personal,
    personal,
  );
});

import { readGoals, saveGoals } from "../src/goals.js";
test("portable goals retain custom names, elapsed periods and precise loads", () => {
  const d = initial([]);
  d.pinned = ["Bench", "Squat", "Deadlift"];
  const yearly = readGoals(d, 12);
  assert.equal(yearly.slots[0].target, 0);
  yearly.slots[0] = { name: "Retired custom", input: 42.55, target: 0 };
  saveGoals(d, yearly, new Date(2024, 1, 29));
  const monthly = readGoals(d, 1);
  monthly.slots[0].input = 140;
  saveGoals(d, monthly, new Date(2025, 0, 31));
  const copy = restore(JSON.parse(backup(d)));
  assert.equal(readGoals(copy).due, "2025-02-28");
  assert.equal(readGoals(copy, 12).slots[0].name, "Retired custom");
  assert.equal(readGoals(copy, 12).slots[0].target, 42.55);
});
