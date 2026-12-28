import test from "node:test";
import assert from "node:assert/strict";
import { set, plan } from "../src/core.js";
import {
  source,
  fill,
  applyCount,
  replacements,
  effort,
} from "../src/session.js";
const done = (w, rpe = 10, r = 5) => ({ ...set(w, r), done: true, rpe });
test("apply two matching sets does not flatten remaining sets", () => {
  const x = {
    sets: [set(20, 8, 1), done(60), set(70), set(80), set(55, 6, 4)],
  };
  applyCount(x, set(60), 2);
  applyCount(x, set(60), 2);
  assert.deepEqual(
    x.sets.map((s) => s.w),
    [20, 60, 60, 80, 55],
  );
  assert.equal(x.sets[1].rpe, 10);
  const y = { sets: [done(60)] };
  applyCount(y, set(60), 2);
  assert.deepEqual(y.sets, [done(60), { ...set(60), targetReps: 5 }]);
});
test("one slot creates two backoffs, heaviest only, no repeats", () => {
  for (const drop of [20, 25]) {
    const x = { sets: [done(60), done(100), set(90)] };
    fill(x, x.sets[0], drop, 2.5);
    assert.equal(x.sets.length, 3);
    fill(x, source(x), drop, 2.5);
    assert.deepEqual(
      x.sets.slice(2).map((s) => [s.w, s.t]),
      [
        [100 - drop, 4],
        [100 - drop, 4],
      ],
    );
    assert.equal(source(x), undefined);
    fill(x, x.sets[1], drop, 2.5);
    assert.equal(x.sets.length, 4);
    assert.equal(plan(100, 5, 20, 2.5, true, true, drop).at(-1).w, 100 - drop);
  }
});
test("effort excludes warmups, needs evidence of stagnation and breaks at unrated sessions", () => {
  const work = (end, w = 60, rpe = 10, r = 5, name = "Squat") => ({
    end,
    ex: [{ name, sets: [{ ...done(30, 6), t: 1 }, done(w, rpe, r)] }],
  });
  const hard = [work(1), work(2, 60, 9.5), work(3)];
  assert.equal(effort(hard).recovery, false);
  assert.equal(effort([...hard, work(4, 55)]).recovery, true);
  assert.equal(effort([...hard, work(4, 60, 10, 6)]).recovery, false);
  assert.equal(effort([...hard, work(4, 60, null), work(5)]).high, 1);
  assert.equal(
    effort([1, 2, 3, 4].map((i) => work(i, 60, 10, 5, "Lift " + i))).recovery,
    false,
  );
  assert.deepEqual(
    effort([work(1, 60, 7.5), work(2, 60, 9), work(3, 60, null)]),
    { rated: 2, productive: 2, high: 0, recovery: false },
  );
});
test("replacement prioritizes the replaced exercise over the preceding one", () => {
  const legs = { name: "Squat", group: "LEGS" },
    focus = { name: "Press", group: "CHEST" },
    curl = { name: "Leg curl", group: "LEGS" },
    row = { name: "Row", group: "BACK" };
  const fly = { name: "Fly", group: "CHEST" };
  const list = [legs, focus, row, curl, fly];
  assert.deepEqual(
    replacements(
      list,
      { ex: [legs, focus] },
      focus,
      new Map(list.map((x) => [x.name, x])),
      new Set([row.name, curl.name]),
    ),
    [fly, row, curl],
  );
});

import { replacePending } from "../src/session.js";
import { templateEx } from "../src/core.js";
test("partial replacements preserve attribution, surrounding lifts and plan through reload", () => {
  const original = {
    name: "Barbell Bench Press - Medium Grip",
    sets: [done(100), set(100)],
  };
  const w = {
    ex: [
      { name: "Row", sets: [set(20)] },
      original,
      { name: "Z", sets: [set(0)] },
    ],
  };
  const sub = { name: "DB Bench Press", sets: [set(42.5)] };
  assert.ok(replacePending(w, original, sub, true));
  assert.ok(replacePending(w, sub, { name: "Custom", sets: [set(0)] }, true));
  assert.equal(w.ex[1].sets[0].w, 100);
  assert.deepEqual(
    w.ex.map((x) => x.name),
    ["Row", original.name, "Custom", "Z"],
  );
  const plan = templateEx(JSON.parse(JSON.stringify(w)));
  assert.deepEqual(
    plan.map((x) => x.name),
    ["Row", original.name, "Z"],
  );
  assert.equal(plan[1].sets.length, 2);
});
