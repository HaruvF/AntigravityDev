import test from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import { initial, equippedTitle, trophies } from "../src/core.js";
import { backup, restore } from "../src/backup.js";
import { period, totals, day, iso } from "../src/analytics.js";
import { compare, preservation } from "../src/compare.js";
import { change, at, shift, closed, planned } from "../src/rotation.js";
const date = new Date(2027, 0, 2, 12),
  today = day(date),
  start = today - 3,
  k = (i) => iso(start + i);
const cycle = {
  from: k(0),
  days: ["1", "2", null],
  pos: 0,
  repeat: true,
  paused: false,
  holds: [],
};
const rotation = { rules: [cycle], skip: [], preference: "Skip" };
test("artwork, earned title, photo and rotation archive", () => {
  for (const theme of ["pastel-pop", "forge", "cyberpunk", "abyssal-metal"])
    for (const id of ["wk_streak_12", "cnt_250", "vol_1m"]) {
      assert.equal(trophies.find((t) => t[4] === id)[2], "Platinum");
      assert.ok(
        fs.statSync(
          "../app/src/main/assets/achievements/" + theme + "/" + id + ".png",
        ).size > 10000,
      );
    }
  const d = {
    ...initial([]),
    rotation,
    name: "Test",
    titleId: "cnt_250",
    photo: "data:image/jpeg;base64,AAAA",
  };
  assert.equal(equippedTitle(d), undefined);
  d.unlocks[trophies.find((t) => t[4] === d.titleId)[0]] = 123;
  const r = restore(JSON.parse(backup(d)));
  assert.equal(equippedTitle(r), "RPE 11 Veteran");
  assert.equal(r.name, d.name);
  assert.equal(r.photo, d.photo);
  assert.deepEqual(r.rotation, rotation);
  assert.throws(() =>
    restore({
      ...r,
      rotation: { ...r.rotation, rules: [{ ...cycle, pos: 9 }] },
    }),
  );
});
test("manual wins, rests, shifts, pauses, future changes and closed cycles", () => {
  assert.equal(at(rotation, k(3)), "1");
  assert.equal(at(rotation, k(2)), null);
  assert.equal(closed(rotation, k(3)).factor * 6, 14);
  const delayed = shift(rotation, k(1));
  assert.equal(at(delayed, k(2)), "2");
  assert.equal(closed(delayed, k(3)), undefined);
  assert.equal(closed(delayed, k(4)).factor, 1.75);
  const d = { plans: [{ id: "2" }], rotation, schedule: { [k(0)]: "2" } };
  assert.equal(planned(d, k(0)).id, "2");
  assert.equal(planned(d, k(3)), undefined);
  const paused = change(rotation, { ...cycle, from: k(3), paused: true });
  assert.equal(at(paused, k(3)), undefined);
  assert.equal(at(paused, k(1)), "2");
  const resumed = change(paused, {
    ...cycle,
    from: k(5),
    days: [...cycle.days, ...cycle.days, ...cycle.days],
    pos: 1,
  });
  assert.equal(at(resumed, k(14)), "2");
  assert.equal(at({ ...resumed, skip: [k(14)] }, k(14)), undefined);
});
function workout(ago, name = "Bench Press") {
  const start = +new Date(2027, 0, 2 - ago, 12);
  return {
    start,
    end: start + 1000,
    ex: [
      {
        name,
        sets: [0, 32, 1, 32].map((t, i) => ({
          done: true,
          w: 120,
          r: i === 3 ? 0 : 5,
          t,
        })),
      },
    ],
  };
}
test("local calendar windows, raw roles and fractional sets", () => {
  const h = [workout(6), workout(6), workout(7)],
    get = (k) => totals(h, new Map(), period(k, today), +date).TRICEPS;
  const m = get("7D");
  assert.equal(m.total, 3.2);
  assert.equal(m.warm, 2);
  assert.equal(m.failures, 2);
  assert.equal(m.miss, 2);
  assert.equal(m.sessions.size, 2);
  assert.equal(m.days.size, 1);
  assert.ok(Math.abs(get("28D AVG").total - 1.2) < 1e-6);
  assert.equal(get("WEEK"), undefined);
  h.splice(0, 2);
  assert.equal(get("7D"), undefined);
  const custom = totals(
    [workout(2, "Custom")],
    new Map([["Custom", { primary: "triceps" }]]),
    period("7D", today),
    +date,
  );
  assert.equal(custom.TRICEPS.direct, 2);
});
test("strength maintenance uses robust body logs and same exercise", () => {
  const d = {
    history: [workout(1), workout(8)],
    logs: [1, 2, 3, 8, 9, 10].map((i) => ({
      day: iso(today - i),
      w: i < 7 ? 90 : 96,
    })),
  };
  const get = (n) =>
    compare(d, new Map(), today + 1 - n - 7, today + 1 - n, +date);
  assert.equal(preservation(get(7), get(0)), "Bench Press");
  assert.equal(get(0).m.get("Bench Press · relative"), 120 / 90);
  d.history[0].ex[0].name = "Close grip bench";
  assert.equal(preservation(get(7), get(0)), undefined);
  d.logs = [];
  assert.equal(get(0).body, undefined);
});

test("original Android archive retains earned dates and converts template references", () => {
  const cycleData = JSON.stringify({
    rules: [{ ...cycle, days: [4, 4, 0] }],
    preference: "Skip",
    skip: [k(2)],
  });
  const d = restore({
    schema: 14,
    archiveVersion: 2,
    workouts: [],
    exercise_sets: [],
    workout_templates: [{ id: 4, title: "Legs" }],
    template_exercises: [],
    equipment: [],
    scheduled_workouts: [],
    exercise_catalog: [],
    body_measurements: [],
    weight_logs: [],
    personal: {
      preferences: {
        athlete_name: "Original",
        earned_trophies_v1: ["cnt_250:345"],
      },
      training_views: {
        rotation: cycleData,
        title: "cnt_250",
        period: "ROTATION",
        "target.CHEST": "10",
      },
    },
  });
  assert.equal(d.name, "Original");
  assert.equal(d.muscleTargets.CHEST, 10);
  assert.equal(d.period, "ROTATION");
  assert.equal(planned(d, k(0)).name, "Legs");
  assert.equal(d.unlocks[trophies.find((t) => t[4] === "cnt_250")[0]], 345);
  assert.equal(equippedTitle(d), "RPE 11 Veteran");
});
test("date ordinals survive both directions of daylight saving", () => {
  for (const [m, d] of [
    [2, 14],
    [10, 7],
  ]) {
    const base = day(new Date(2027, m, d, 12));
    assert.equal(day(new Date(2027, m, d + 1, 12)) - base, 1);
    assert.equal(day(new Date(2027, m, d - 1, 12)) - base, -1);
  }
});
test("combined scores never take a future weigh-in", () => {
  const w = workout(4);
  w.ex.push(
    ...workout(4, "Barbell Squat").ex,
    ...workout(4, "Barbell Deadlift").ex,
  );
  const d = { history: [w], logs: [{ day: iso(today), w: 80 }], sex: "Male" };
  const metrics = () => [
    ...compare(d, new Map(), today - 6, today + 1, +date).m.keys(),
  ];
  assert.ok(metrics().some((k) => k.startsWith("Estimated total")));
  assert.ok(!metrics().some((k) => k.startsWith("DOTS")));
  d.logs.push({ day: iso(today - 5), w: 90 });
  assert.ok(metrics().some((k) => k.startsWith("DOTS")));
});
