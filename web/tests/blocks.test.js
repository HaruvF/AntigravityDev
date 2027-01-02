import test from "node:test";
import assert from "node:assert/strict";
import * as B from "../src/blocks.js";
import { csvBlock, readBlock, validateSource } from "../src/blockFiles.js";
import { initial, copy } from "../src/core.js";
import { backup, restore } from "../src/backup.js";
import { estimateBodyFat, energy } from "../src/native.js";
const today = "2026-12-29";
const maxes = Object.fromEntries(
  ["squat", "bench", "deadlift"].map((k, i) => [
    k,
    { value: [140, 100, 150][i], step: 2.5, unit: "kg", source: "manual" },
  ]),
);
function setup(source = B.program("powerbuilding"), mode) {
  const d = initial([]),
    b = B.createBlock(
      d,
      source,
      today,
      source.mode === "bodybuilding" ? {} : maxes,
      mode,
    );
  d.blocks = [b];
  return { d, b, s: b.plan.slots[0] };
}
test("native program coverage, rest and peak days", () => {
  for (const [m, days, workouts, library] of [
    ["powerlifting", 35, 21, 4],
    ["powerbuilding", 40, 30, 6],
    ["bodybuilding", 42, 32, 6],
  ]) {
    const { d, b } = setup(B.program(m));
    assert.equal(B.library(m).length, library);
    assert.equal(b.plan.slots.length, days);
    assert.equal(
      b.plan.slots.filter((s) => !B.restRow(B.rows(b, s)[0])).length,
      workouts,
    );
    const raw = backup(d);
    for (const s of b.plan.slots) {
      const p = B.resolve(d, b, s);
      assert.equal(
        p.ex.flatMap((x) => x.sets).filter((v) => !(v.t & 1)).length,
        B.rows(b, s).reduce((n, r) => n + r.sets, 0),
      );
      for (const x of p.ex)
        if (
          Object.values(B.lifts).includes(x.name) &&
          x.sets.some((v) => v.w > d.bar)
        )
          assert.ok(x.sets[0].t & 1);
    }
    assert.equal(backup(d), raw);
    assert.equal(restore(JSON.parse(raw)).blocks[0].id, b.id);
  }
});
test("preview load, warmups, rest override and goal attempt", () => {
  const { d, b, s } = setup();
  const x = B.resolve(d, b, s).ex[0],
    top = x.sets.find((v) => v.t === 2),
    back = x.sets.at(-1);
  assert.equal(top.w, 107.5);
  assert.equal(back.w, 97.5);
  assert.equal(B.effectiveRest(d, x, top), 300);
  assert.equal(B.effectiveRest(d, x, back), 120);
  assert.equal(B.effectiveRest(d, x, top, 70), 70);
  const test = B.resolve(d, b, b.plan.slots[36]).ex[0];
  assert.deepEqual(
    test.sets.map((v) => v.w),
    [20, 40, 60, 80, 100, 120, 130, 145],
  );
  for (const v of test.sets) {
    v.done = true;
    v.rpe = 7;
  }
  assert.equal(B.attemptAdvice(d, test).target, 150);
  test.sets.at(-1).rpe = 10;
  assert.equal(B.attemptAdvice(d, test).target, undefined);
});
const bench = () => ({
  mode: "powerlifting",
  days: 5,
  rotationDays: 7,
  custom: true,
  rows: Array.from({ length: 5 }, (_, i) => ({
    day: i + 1,
    stage: 1,
    session: "Bench",
    order: "1",
    role: "volume",
    sets: 3,
    reps: "5",
    key: B.lifts.bench,
    exercise: B.lifts.bench,
    base: "bench",
    percent: 80,
    rir: "2",
    rest: "2 min",
  })),
});
function perform(d, b, i, w, rpe) {
  const session = B.resolve(d, b, b.plan.slots[i]);
  session.start = i * 86400000;
  session.end = session.start + 125000;
  for (const s of session.ex[0].sets) {
    s.done = true;
    if (!(s.t & 1)) {
      s.w = w;
      s.rpe = rpe;
    }
  }
  d.history.unshift(session);
  return B.review(d, b, session, today);
}
test("one rated exposure, precise inferred reference, protected dates and undo", () => {
  const { d, b, s } = setup(bench(), "Automatic");
  d.schedule[b.plan.slots[2].date] = "rest";
  b.plan.slots[3].locked = true;
  const [a] = perform(d, b, 0, 85, 8);
  assert.ok(a.applied);
  assert.equal(b.plan.maxes.bench.value, 106.25);
  assert.deepEqual(
    b.plan.slots.map((v) => v.weights[1]),
    [80, 85, 80, 80, 85],
  );
  assert.equal(d.history[0].ex[0].sets.at(-1).rx.originalKg, 80);
  assert.equal(B.agenda(d, s.date).pending, false);
  assert.equal(B.agenda(d, b.plan.slots[2].date).rest, true);
  B.undo(d, b, today);
  assert.equal(b.plan.maxes.bench.value, 100);
  assert.equal(d.history[0].ex[0].sets.at(-1).w, 85);
});
test("unrated, hard, fixed, assisted and repeated misses", () => {
  for (const [mode, effort, count] of [
    ["Fixed", 7, 0],
    ["Automatic", null, 0],
    ["Automatic", 10, 0],
    ["Assisted", 8, 1],
  ]) {
    const { d, b } = setup(bench(), mode);
    assert.equal(perform(d, b, 0, 85, effort).length, count);
    assert.equal(b.plan.maxes.bench.value, 100);
  }
  const { d, b } = setup(bench(), "Automatic");
  assert.equal(perform(d, b, 0, 75, 9).length, 0);
  const [a] = perform(d, b, 1, 75, 9);
  assert.equal(a.after, 97.5);
  assert.equal(a.applied, false);
});
test("scoped live replacements calibrate only selected future dates", () => {
  const { d, b, s } = setup(bench());
  d.active = B.resolve(d, b, s);
  B.replace(
    d,
    b,
    s,
    B.lifts.bench,
    { name: "Alternate Press", equipment: "machine" },
    [b.plan.slots[1].token],
    [],
    true,
    today,
  );
  const w = {
    ...d.active,
    start: 0,
    end: 1,
    ex: [
      {
        name: "Alternate Press",
        originalExercise: B.lifts.bench,
        sets: [{ w: 50, r: 5, t: 0, done: true }],
      },
    ],
  };
  d.active = null;
  d.history = [w];
  B.review(d, b, w, today);
  assert.equal(b.plan.slots[1].weights[1], 40);
  assert.equal(b.plan.slots[2].weights[1], 80);
  B.reset(d, b, today);
  assert.equal(b.plan.slots[1].weights[1], 80);
});
test("calendar movement, manual conflicts and block CSV", () => {
  const { d, b, s } = setup();
  assert.throws(() => B.move(d, b, s, b.plan.slots[1].date, "move"));
  B.move(d, b, s, B.plus(today, 1), "insert");
  assert.equal(B.agenda(d, today).rest, true);
  assert.equal(b.plan.slots[1].token, s.token);
  const source = readBlock(
    new TextEncoder().encode(csvBlock(b, true)),
    "powerbuilding",
    [],
  );
  assert.equal(source.rows.length, b.source.rows.length);
  assert.throws(() => validateSource({ ...source, days: 2 }));
  const from = B.plus(today, -7);
  d.schedule[from] = "routine";
  assert.throws(() => B.copyCalendar(d, from, today, 7));
});
test("Android 16 block backup including active assignment and target", () => {
  const { d, b, s } = setup(),
    p = B.resolve(d, b, s),
    v = p.ex[0].sets[0];
  const data = restore({
    schema: 16,
    training_blocks: [
      { id: b.id, status: b.status, payload: JSON.stringify(b) },
    ],
    workouts: [{ name: p.name, id: 1, startedAtEpochMs: 1, exchangeId: p.id }],
    exercise_sets: [
      {
        workoutId: 1,
        id: 1,
        exerciseName: p.ex[0].name,
        weightKg: v.w,
        reps: v.r,
        tags: v.t,
        blockTarget: JSON.stringify(v.rx),
      },
    ],
    workout_templates: [],
  });
  assert.equal(data.active.blockId, b.id);
  assert.equal(data.active.ex[0].sets[0].rx.seconds, 90);
  assert.ok(B.agenda(data, today).live);
  const bad = JSON.parse(backup(d));
  bad.blocks.push(copy(b));
  assert.throws(() => restore(bad));
});
test("body estimate and custom nutrition target", () => {
  const l = { w: 90, height: 180, waist: 92, neck: 41, day: today };
  assert.equal(estimateBodyFat(l, "Female"), undefined);
  const e = estimateBodyFat(l, "Male");
  assert.equal(e.bf, Math.round((e.army + e.navy) * 5) / 10);
  const b = energy(
    { ...initial([]), customDelta: -150, logs: [{ ...l, bf: e.bf }] },
    today,
  );
  assert.equal(b.target, b.maintenance - 150);
});
test("Android active block defaults and online exercise identity protection", async () => {
  const { b } = setup();
  delete b.status;
  delete b.adaptive;
  const d = restore({
    schema: 16,
    workouts: [],
    workout_templates: [],
    exercise_sets: [],
    training_blocks: [
      { status: "active", id: b.id, payload: JSON.stringify(b) },
    ],
  });
  assert.equal(B.running(d).adaptive, "Assisted");
  const { onlineCatalog } = await import("../src/native.js");
  const list = onlineCatalog(
    [
      { name: " bench " },
      { name: "Row", primaryMuscles: ["lats"] },
      { name: "Row" },
    ],
    [{ name: "Bench" }],
  );
  assert.equal(list.length, 1);
  assert.equal(list[0].group, "BACK");
});
import { coachReply } from "../src/coach.js";
test("offline follow-ups use the last lift and never create workouts", () => {
  const d = initial([]),
    name = B.lifts.bench;
  d.history = [
    {
      start: 0,
      ex: [{ name, sets: [{ w: 100, r: 1, t: 2, done: true, rpe: 10 }] }],
    },
  ];
  const ask = (q) =>
    coachReply(
      q,
      d,
      today,
      { w: 80 },
      new Map([[name, { name, group: "CHEST" }]]),
      new Map(),
      String,
    );
  const q = "How can I improve my bench?";
  d.chat = [{ q, ...ask(q) }];
  assert.ok(d.chat[0].quick.includes("1RM"));
  assert.match(ask("1RM").advice[0], /100/);
  assert.equal(ask("Build a bench peaking workout").p.ex[0].sets[0].w, 90);
  assert.equal(ask("Check my protein").advice[1], "Protein · 160 g per day");
  assert.ok(!d.active);
});
test("existing Powerbuilding bench targets follow each performed triple, with consent and undo", () => {
  const { d, b } = setup(B.program("powerbuilding"), "Automatic");
  const sets = (i) =>
    B.resolve(d, b, b.plan.slots[i])
      .ex.find((v) => v.name === B.lifts.bench)
      .sets.filter((s) => !(s.t & 1));
  function log(i, weights, reps) {
    const w = {
      name: "Heavy",
      id: B.link(b, b.plan.slots[i]),
      start: i,
      end: i + 1,
      ex: [
        {
          name: B.lifts.bench,
          sets: sets(i).map((s, k) => ({
            ...s,
            w: weights[k],
            r: reps[k],
            done: true,
          })),
        },
      ],
    };
    d.history.unshift(w);
    return w;
  }
  const w = log(1, [80, 90, 92.5], [5, 3, 4]);
  assert.deepEqual(
    sets(9).map((v) => v.w),
    [92.5, 92.5, 92.5],
  );
  b.adaptive = "Fixed";
  assert.equal(sets(9)[0].w, 82.5);
  b.adaptive = "Assisted";
  assert.equal(sets(9)[0].rx.suggestion, 92.5);
  b.adaptive = "Automatic";
  const [change] = B.review(d, b, w, today);
  assert.ok(change.applied);
  const snapshot = restore(JSON.parse(backup(d)));
  assert.equal(snapshot.blocks[0].adjustments[0].heavy.loads[0], 92.5);
  log(9, [92.5, 90, 90], [3, 3, 3]);
  assert.deepEqual(
    sets(17).map((v) => v.w),
    [92.5, 90, 90],
  );
  assert.equal(sets(5)[0].w, b.plan.slots[5].weights[sets(5)[0].rx.order]);
});
test("live replacement retains training instructions and drops source effort", async () => {
  const { replacePending } = await import("../src/session.js");
  const { d, b, s } = setup();
  const x = B.resolve(d, b, s).ex[0],
    item = { name: "Hack Squat", sets: [{ w: 60, r: 10, t: 2 }] };
  assert.ok(replacePending({ ex: [x] }, x, item, true));
  assert.equal(item.sets[0].rx.targetRir, "3-4");
  assert.equal(item.sets[0].r, 3);
  assert.equal(item.sets[0].w, 60);
  assert.ok(!item.sets[0].rx.text.includes("Brace"));
  assert.equal(item.sets[0].rx.seconds, 300);
  assert.equal(item.sets[0].rpe, undefined);
});
