import test from "node:test";
import assert from "node:assert/strict";
import { start, initial, templateEx } from "../src/core.js";
import { csv, restore, backup } from "../src/backup.js";
import { importCsv } from "../src/history.js";
const session = (id, start) => ({
  id,
  start,
  end: start + 60000,
  name: "Day",
  ex: [
    {
      name: "Bench",
      notes: "session",
      sets: [{ w: 110, r: 0, t: 32, targetReps: 5, done: true }],
    },
  ],
});
const rows = [session("a", 1712123456789), session("b", 1712123756789)];
test("failed attempt repeats target, no session note", () => {
  assert.equal(start(rows[0]).ex[0].sets[0].r, 5);
  assert.ok(!templateEx(rows[0])[0].notes);
});
test("same day CSV retains identity and time", () => {
  const parsed = importCsv(csv(rows), []);
  assert.deepEqual(
    parsed.map((w) => [w.id, w.start]),
    rows.map((w) => [w.id, w.start]),
  );
  assert.equal(importCsv(csv(rows), parsed).length, 0);
});
test("reject duplicate archive IDs", () => {
  const d = initial([]);
  d.history = [rows[0], rows[0]];
  assert.throws(() => restore(JSON.parse(backup(d))));
});
import { attempt, recommendations } from "../src/progression.js";
import { readFileSync } from "node:fs";
test("intent excludes overrides and future targets", () => {
  for (const line of readFileSync(
    new URL("../../app/src/test/resources/accepted.csv", import.meta.url),
    "utf8",
  )
    .trim()
    .split("\n")
    .slice(1)) {
    const [r, w, t, result] = line.split(",");
    const row = {
      id: "s",
      intent: {
        name: "Bench",
        row: "s",
        batch: "a",
        count: 1,
        rule: "READY",
        load: 102.5,
        step: 2.5,
        reps: 8,
        band: "5-8",
        role: 0,
        sourceTime: 1,
      },
      w: +w,
      r: +r,
      t: +t,
      targetReps: 8,
      done: true,
      rpe: 10,
    };
    const out = attempt([row], 2, "5-8");
    assert.equal(out ? (out.hit ? "hit" : "miss") : "exclude", result);
    assert.equal(attempt([row], 1, "5-8"), null);
  }
});
test("prior attributed misses temper a baseline increase", () => {
  const d = initial([]),
    day = 86400000;
  for (let i = 1; i <= 6; i++) {
    const s = {
      w: 100,
      r: i <= 3 ? 4 : 8,
      t: 0,
      done: true,
      targetReps: 5,
      id: String(i),
    };
    d.history.unshift({
      name: "A",
      start: i * day,
      end: i * day + 1,
      ex: [{ name: "Bench", notes: "5-8", sets: [s] }],
    });
  }
  const at = (n) => recommendations(d, new Map(), n * day + 1).get("Bench");
  assert.equal(at(6).status, "READY");
  for (const w of d.history.slice(3)) {
    const s = w.ex[0].sets[0];
    s.intent = {
      name: "Bench",
      row: s.id,
      batch: s.id,
      count: 1,
      rule: "READY",
      load: 100,
      step: 2.5,
      reps: 5,
      band: "5-8",
      role: 0,
      sourceTime: w.start - 1,
    };
  }
  assert.notEqual(at(6).status, "READY");
  assert.match(at(6).reason, /0 of 3/);
  d.history[3].ex[0].originalExercise = "Other";
  assert.equal(at(6).status, "READY");
  assert.equal(at(1), undefined);
});
import { searchCatalog, nextInGroup, roundRest } from "../src/session.js";
import { refreshRecords, copy } from "../src/core.js";
test("aliases and unequal alternating sets", () => {
  const rows = [
    "Romanian Deadlift",
    "Overhead Press",
    "Lat Pulldown",
    "Bench Press - Medium Grip",
    "Custom",
  ].map((name) => ({ name }));
  rows[4].aliases = "my rig";
  for (const [i, q] of [
    "rdl",
    "OHP",
    "lat pull down",
    "medium grip",
    "my rig",
  ].entries())
    assert.equal(searchCatalog(rows, q, "All")[0], rows[i]);
  const ex = ["A", "B"].map((name) => ({
    name,
    link: "ab",
    sets: [{ t: 0 }, { t: 0 }, { t: 0 }],
  }));
  const sequence = [];
  for (let n = 0; n < 6; n++) {
    const { s, name, index } = nextInGroup(ex, "ab");
    sequence.push(name + (index + 1));
    s.done = true;
    assert.equal(roundRest(ex, ex[n % 2], s), n % 2 === 1);
  }
  assert.equal(sequence.join(" "), "A1 B1 A2 B2 A3 B3");
  ex[1].sets.pop();
  ex[0].sets[2].done = false;
  assert.equal(nextInGroup(ex, "ab").name, "A");
  assert.ok(roundRest(ex, ex[0], ex[0].sets[2]));
});
test("active overlay matches replay across revisions", () => {
  const d = initial([]);
  d.active = start(rows[0]);
  d.active.ex[0].sets[0].done = true;
  for (const r of [3, 6, 0, 8]) {
    d.history = r ? [session("history", 123)] : [];
    if (r) Object.assign(d.history[0].ex[0].sets[0], { w: 100, r, t: 0 });
    const index = new Map();
    refreshRecords({ ...d, active: null }, index);
    for (const done of [true, false, true]) {
      d.active.ex[0].sets[0].done = done;
      const oracle = copy(d);
      refreshRecords(oracle);
      refreshRecords({ ...d, history: [] }, structuredClone(index));
      assert.deepEqual(copy(d.active), oracle.active);
    }
  }
});
test("web imported timed exposures and future results cannot increase rep load", () => {
  const d = initial([]);
  for (let i = 1; i <= 3; i++) {
    const w = session(String(i), i * 86400000);
    w.ex[0].notes = "5-8";
    Object.assign(w.ex[0].sets[0], { w: 100, r: 8, t: 0, durationSeconds: 60 });
    d.history.push(w);
  }
  const data = restore(JSON.parse(backup(d)));
  assert.equal(data.history[0].ex[0].sets[0].duration, 60);
  assert.equal(recommendations(data, new Map(), 4 * 86400000).size, 0);
  for (const w of data.history) {
    delete w.ex[0].sets[0].durationSeconds;
    delete w.ex[0].sets[0].duration;
  }
  assert.equal(
    recommendations(data, new Map(), 4 * 86400000).get("Bench").status,
    "READY",
  );
  assert.equal(
    recommendations(data, new Map(), 3 * 86400000).get("Bench").status ===
      "READY",
    false,
  );
});
test("split Android substitution keeps the entire source slot after a web backup", () => {
  const d = restore({
    schema: 15,
    workout_templates: [{ id: 2, title: "Push" }],
    template_exercises: [
      {
        templateId: 2,
        exerciseName: "Bench",
        notes: "cue",
        setPlanSpec: "5:100:t;8:80:b",
      },
    ],
    workouts: [
      { id: 1, sourceTemplateId: 2, name: "Push", startedAtEpochMs: 10 },
    ],
    exercise_sets: [
      {
        id: 10,
        workoutId: 1,
        exerciseOrder: 0,
        exerciseName: "Bench",
        isCompleted: 1,
        notes: "today",
        weightKg: 95,
        reps: 4,
      },
      {
        id: 11,
        workoutId: 1,
        exerciseOrder: 1,
        exerciseName: "Press",
        originalExercise: "Bench",
        weightKg: 30,
        reps: 8,
      },
    ],
  });
  const w = restore(JSON.parse(backup(d))).active;
  assert.equal(w.ex[1].originalExercise, "Bench");
  assert.equal(w.ex[0].notes, "today");
  assert.deepEqual(
    templateEx(w).map((x) => [x.name, x.notes, x.sets.map((s) => s.w)]),
    [["Bench", "cue", [100, 80]]],
  );
});
test("Android skipped rows survive for resume only and are validated", () => {
  const d = restore({
    schema: 15,
    workout_templates: [],
    template_exercises: [],
    workouts: [
      { id: 1, name: "A", startedAtEpochMs: 10, finishedAtEpochMs: 20 },
    ],
    exercise_sets: [1, 2].map((id) => ({
      id,
      workoutId: 1,
      exerciseName: "Row",
      exerciseOrder: 0,
      setNumber: id,
      weightKg: 50,
      reps: 5,
      isCompleted: id === 1,
    })),
  });
  const w = d.history[0];
  assert.equal(w.ex[0].sets.length, 1);
  assert.equal(w.resumeRows[0].sets.length, 2);
  w.resumeRows[0].sets[1].w = -1;
  assert.throws(() => restore(JSON.parse(backup(d))));
});
