import {
  copy,
  id,
  day,
  assisted,
  missed,
  fraction,
  max,
  prescribe,
} from "./core.js";
import { load } from "./progression.js";
import { heavyTarget, label } from "./heavy.js";
import { barRamp, plates, warmup, presets } from "./loading.js";
import { at, ordinal } from "./rotation.js";
import { iso } from "./analytics.js";
import data from "./programs.json" with { type: "json" };

export const modes = Object.keys(data.programs);
export const lifts = {
  squat: "Barbell Squat",
  bench: "Barbell Bench Press - Medium Grip",
  deadlift: "Barbell Deadlift",
};
export const goals = { squat: 5, bench: 2.5, deadlift: 10 };
export const factor = (unit) => (unit === "lb" ? 2.20462262 : 1);
export const plus = (date, n) => iso(ordinal(date) + n);
export const bounds = (s) =>
  String(s || "")
    .replaceAll(/[−–—]/g, "-")
    .replace("+", "")
    .split("-")
    .filter(Boolean)
    .map(Number);
export const required = (p) => [
  ...new Set(p.rows.map((r) => r.base).filter(Boolean)),
];
export const restRow = (r) => r.role.toLowerCase() === "rest";
export const running = (d) =>
  d.blocks?.find((b) => ["active", "paused"].includes(b.status));
export const link = (b, s) => "block:" + b.id + ":" + s.token;
export const slotOn = (b, k) => b?.plan.slots.find((s) => s.date === k);
export const done = (d, b, s) =>
  d.active?.id === link(b, s) || d.history.some((w) => w.id === link(b, s));
export const protectedDay = (d, b, s) =>
  !!(s.locked || d.schedule[s.date] || done(d, b, s));
export const rows = (b, s) =>
  (s.finish?.length
    ? s.finish
    : s.day
      ? b.source.rows.filter((r) => r.day === s.day)
      : [recovery(0)]
  ).map((r) => {
    const x = s.swaps?.[r.order];
    return x ? { ...r, key: x.name, exercise: x.name, cue: "" } : r;
  });
export function phase(b, s) {
  const r = rows(b, s)[0];
  if (restRow(r)) return "Recovery";
  if (s.finish?.length)
    return r.order === "test1" ? "1RM test" : r.stage === 4 ? "Peak" : "Taper";
  if (
    b.source.custom
      ? /deload/i.test(r.session + r.role)
      : r.stage >= (b.source.mode === "bodybuilding" ? 6 : 5)
  )
    return "Deload";
  return !b.source.custom && b.source.mode !== "bodybuilding" && r.stage === 4
    ? "Peak"
    : "Stage " + r.stage;
}
export function position(b, s) {
  const r = rows(b, s)[0];
  return (
    (b.source.mode === "powerlifting" ? "Week " : "Cycle ") +
    r.stage +
    " of " +
    Math.max(...b.source.rows.map((r) => r.stage)) +
    " · " +
    phase(b, s) +
    " · Day " +
    (b.plan.slots.indexOf(s) + 1) +
    " of " +
    b.plan.slots.length
  );
}
export function seconds(raw) {
  const m =
    /^(\d+(?:\.\d+)?)(?:\s*[-–—−]\s*(\d+(?:\.\d+)?))?\s*(min(?:utes?)?|s(?:ec(?:onds?)?)?)$/i.exec(
      raw?.trim(),
    );
  if (!m || +m[2] < +m[1]) return;
  const n = Math.round(+m[1] * (/^m/i.test(m[3]) ? 60 : 1));
  if (n >= 5 && n <= 600) return n;
}
export function effectiveRest(d, x, s, override = s.restOverride) {
  if (override >= 5 && override <= 600) return +override;
  if (s.rx?.seconds >= 5 && s.rx.seconds <= 600) return s.rx.seconds;
  const base = x.rest ?? d.exerciseRest?.[x.name.toLowerCase()] ?? d.rest;
  return Math.max(
    5,
    Math.min(
      600,
      Math.round(
        base *
          (s.t & 1 && x.sets.filter((v) => v.t & 1).indexOf(s) < 3 ? 0.75 : 1),
      ),
    ),
  );
}
export const role = (r) =>
  /^warm-?up$/i.test(r.role)
    ? 1
    : r.role.startsWith("Attempt ")
      ? 2
      : /back-?off/i.test(r.exercise + r.role)
        ? 4
        : /top /i.test(r.exercise) ||
            /top/i.test(r.role) ||
            (/heavy strength/i.test(r.role) && r.reps === "2") ||
            (r.percent && r.reps === "1")
          ? 2
          : 0;
export function mapProgram(p, catalog = []) {
  const index = new Map(catalog.map((x) => [x.name.toLowerCase(), x.name]));
  return {
    ...p,
    rows: p.rows.map((r) => ({
      ...r,
      key:
        r.key ||
        data.names[r.exercise] ||
        index.get(r.exercise.toLowerCase()) ||
        "",
    })),
  };
}
export const program = (m) => mapProgram(data.programs[m]);
export function library(m) {
  const p = program(m),
    titles = {
      powerlifting: {
        1: "Strength Volume 5s",
        4: "Strength Singles & Triples",
      },
      powerbuilding: { 1: "Powerbuilding Heavy Legs", 2: "Powerbuilding Push" },
      bodybuilding: { 1: "Bodybuilding Push", 2: "Bodybuilding Pull" },
    };
  return Array.from({ length: p.rotationDays }, (_, i) => i + 1).flatMap(
    (n) => {
      const g = p.rows.filter((r) => r.day === n && !restRow(r));
      if (!g.length) return [];
      const session = titles[m][n] || g[0].session;
      return [
        {
          ...p,
          days: 1,
          rows: g.map((r) => ({
            ...r,
            day: 1,
            session,
            reps:
              m === "bodybuilding" && bounds(r.reps).join("-") !== "12-15"
                ? "8-12"
                : r.reps,
          })),
        },
      ];
    },
  );
}
const recovery = (day, stage = 1) => ({
  day,
  stage,
  session: "Recovery",
  exercise: "Optional mobility",
  order: "1",
  role: "rest",
  sets: 0,
  reps: "",
});
const peak = {
  29: [["squat", 2, 3, 80]],
  30: [["bench", 3, 3, 82.5]],
  31: [["deadlift", 1, 1, 90]],
  33: [
    ["squat", 1, 1, 90],
    ["squat", 2, 2, 65, "1B", "Backoff"],
  ],
  34: [["bench", 2, 2, 82.5]],
  35: [
    ["deadlift", 2, 2, 60],
    ["bench", 1, 1, 90, "2"],
  ],
};
function finishRows(p, n) {
  const power = p.mode === "powerlifting",
    stage = !power && n <= 32 ? 4 : 5;
  const test = (
    power
      ? { 31: "squat", 33: "bench", 35: "deadlift" }
      : { 37: "squat", 38: "bench", 39: "deadlift" }
  )[n];
  const session = test
    ? test[0].toUpperCase() + test.slice(1) + " · 1RM test"
    : power
      ? n === 29
        ? "Squat · Taper"
        : "Bench · Taper"
      : {
          29: "Legs B · Peak",
          30: "Push B · Peak",
          31: "Pull B · Peak",
          33: "Squat · Taper",
          34: "Bench · Taper",
          35: "Pull + bench · Taper",
        }[n];
  const main = test
    ? [
        [test, 1, 1, 92.5, "test1", "Attempt 1"],
        [test, 1, 1, 100, "test2", "Attempt 2 · goal"],
      ]
    : power
      ? {
          29: [["squat", 2, 3, 60]],
          30: [
            ["bench", 1, 1, 90],
            ["deadlift", 2, 2, 60, "2"],
          ],
        }[n]
      : peak[n];
  if (!main) return [recovery(n, stage)];
  const extra = test
      ? (power
          ? { squat: 22, bench: 25, deadlift: 23 }
          : { squat: 29, bench: 30, deadlift: 31 })[test]
      : n,
    light = test || stage === 5;
  return [
    ...main.map(
      ([base, sets, reps, percent, order = "1", role = "Technique"]) => ({
        day: n,
        stage,
        session,
        base,
        sets,
        reps: String(reps),
        percent,
        order,
        role,
        key: lifts[base],
        exercise: lifts[base],
        rir: test ? "" : percent >= 80 ? "2+" : "4+",
        rest: test ? "4–6 min" : percent >= 80 ? "4 min" : "2–3 min",
        cue: test
          ? order === "test1"
            ? "Rate the opener before deciding"
            : "Optional · skip after a miss or grind"
          : percent >= 80
            ? "Cap at RPE 8"
            : "Easy technique",
      }),
    ),
    ...p.rows
      .filter(
        (r) =>
          r.day === extra &&
          !r.percent &&
          !restRow(r) &&
          r.key &&
          !/hyperextension|back extension|deadlift/i.test(r.exercise) &&
          !(power && test === "bench" && /leg/i.test(r.exercise)),
      )
      .map((r, i) => ({
        ...r,
        day: n,
        stage,
        session,
        order: "acc" + i,
        sets: light
          ? 1
          : Math.max(1, roundEven(r.sets * (n === 31 ? 0.5 : 0.7))),
        role: light ? "Light accessory" : r.role,
        rir: light ? "4+" : "3+",
        cue: light
          ? "Optional · about half your usual load"
          : "Leave reps in reserve",
      })),
  ];
}
const nearest = (d, w) => plates(d, w, [], true)?.total || 0;
export function weight(d, m, r, target) {
  if (r.load != null) return r.load / factor(r.unit);
  if (!m || !r.percent) return;
  const f = factor(m.unit),
    raw =
      r.role === "Attempt 2 · goal"
        ? (target ?? m.value / f + goals[r.base]) * f
        : (m.value * r.percent) / 100;
  const w = (Math.round(raw / m.step + 1e-10) * m.step) / f;
  if (w < d.bar) return 0;
  const real = nearest(d, w);
  return Math.abs(w - real) > Math.max(m.step / f, w * 0.05) ? 0 : real;
}
export function createBlock(
  d,
  source,
  date,
  maxes,
  adaptive = "Assisted",
  targets = {},
) {
  const b = {
    id: id(),
    source,
    initial: copy(maxes),
    plan: { slots: [], maxes: copy(maxes), goals: copy(targets) },
    previous: [],
    status: "active",
    adaptive,
    lockedLifts: [],
    adjustments: [],
    reviewed: [],
    finishVersion: 2,
  };
  const strength =
    !source.custom &&
    !source.step &&
    !Object.keys(source.inputs || {}).length &&
    source.days === { powerbuilding: 40, powerlifting: 35 }[source.mode];
  for (let n = 1; n <= source.days; n++) {
    const s = {
      day: n,
      date: plus(date, n - 1),
      token: id(),
      weights: {},
      swaps: {},
    };
    if (strength && n >= 29) s.finish = finishRows(source, n);
    for (const r of rows(b, s)) {
      const w = weight(d, maxes[r.base], r, targets[r.base]);
      if (w != null) s.weights[r.order] = w;
    }
    s.original = { ...s.weights };
    b.plan.slots.push(s);
  }
  return b;
}
export function accessory(d, r, deload, fixed) {
  const [lo, ...end] = bounds(r.reps),
    hi = end[0] ?? lo;
  const samples = d.history
    .map((w) =>
      w.ex
        .filter((x) => x.name === r.key && !x.originalExercise && !x.original)
        .flatMap((x) =>
          x.sets.filter(
            (s) =>
              s.done &&
              !s.duration &&
              (s.t & 95) === role(r) &&
              s.w <= 500 &&
              s.r <= 100,
          ),
        ),
    )
    .filter((x) => x.length);
  const g = samples[0],
    w = g?.find((s) => s.r)?.w;
  if (w == null) return { w: 0, r: lo };
  const min = Math.min(...g.map((s) => s.r)),
    clamp = (n) => Math.min(hi, Math.max(lo, n));
  if (deload)
    return {
      w:
        g.some((s) => s.rx?.deload) || assisted(r.key)
          ? w
          : Math.round((w * 0.85) / d.step) * d.step,
      r: lo,
    };
  const reserve = bounds(r.rir)[0],
    ok = g.every(
      (s) =>
        !missed(s) &&
        !(s.t & 32) &&
        (s.rpe == null || 10 - s.rpe >= (reserve || 0)),
    );
  if (
    !fixed &&
    ok &&
    w > 0 &&
    g.length === r.sets &&
    reserve != null &&
    g.every((s) => s.r >= hi && s.w === w && s.rpe != null)
  ) {
    const next = load(
      r.key,
      w,
      d,
      null,
      samples
        .flat()
        .filter((s) => !missed(s))
        .slice(0, 36)
        .map((s) => ({ weight: s.w })),
    );
    if (next != null && Math.abs(next - w) <= w * 0.1)
      return { w, r: clamp(min), suggestion: next, offerReps: lo };
  }
  return { w, r: clamp(min + (!fixed && ok ? 1 : 0)) };
}
export function resolve(d, b, s) {
  const groups = new Map(),
    segments = rows(b, s),
    drop =
      !b.source.custom &&
      b.source.mode === "bodybuilding" &&
      segments[0].stage === 6;
  for (const r of segments.filter((r) => !restRow(r))) {
    const name = r.key,
      assigned = s.weights[r.order],
      light = r.role === "Light accessory";
    const a =
      assigned != null
        ? { w: assigned, r: bounds(r.reps)[0] }
        : accessory(d, r, drop, b.adaptive === "Fixed" || light);
    if (light && !assisted(name) && a.w)
      a.w = /barbell/i.test(name)
        ? nearest(d, Math.max(d.bar, a.w / 2))
        : Math.round(a.w / 2 / d.step) * d.step;
    if (drop && s.swaps?.[r.order] && !assisted(name))
      a.w = Math.round((a.w * 0.85) / d.step) * d.step;
    const m = b.plan.maxes[r.base],
      start = b.initial[r.base];
    const rx = {
      order: r.order,
      role: role(r),
      variation: name,
      plannedKg: a.w,
      originalKg: s.swaps?.[r.order] ? a.w : (s.original?.[r.order] ?? a.w),
      plannedReps: a.r,
      seconds: seconds(r.rest),
      stage: r.stage,
      targetRir: r.rir || "",
      percent: r.percent,
      reference: m?.value,
      suggestion: a.suggestion,
      offerReps: a.offerReps,
      deload: phase(b, s) === "Deload",
      test: !!s.finish?.length && r.order.startsWith("test"),
      stepKg: m && m.step / factor(m.unit),
      startKg: start && start.value / factor(start.unit),
      text: [
        r.role,
        s.swaps?.[r.order]?.estimated ? "Estimated · adjust in logger" : "",
        r.percent && !a.w ? "Check plates · load unset" : "",
        r.reps + " reps",
        r.rir && (r.rir === "Pump" ? r.rir : r.rir + " RIR"),
        r.rest && "Rest " + r.rest,
        r.cue ||
          (!s.swaps?.[r.order] &&
            {
              bench: "Bar over wrist",
              squat: "Brace before descent",
              deadlift: "Take the slack out",
            }[r.base]),
      ]
        .filter(Boolean)
        .join(" · "),
    };
    if (!groups.has(name)) groups.set(name, { name, sets: [] });
    const heavy = heavyTarget(d, b, s, r, { rows, phase, role, lifts, link });
    const choice =
      heavy &&
      b.adjustments
        .slice()
        .reverse()
        .find((a) => a.heavy?.token === s.token && a.heavy.order === r.order)
        ?.heavy.accepted;
    for (let i = 0; i < r.sets; i++) {
      const target = { ...rx };
      if (heavy && choice !== false) {
        target.detail = heavy.reason + " · " + label(heavy);
        if (choice ?? b.adaptive === "Automatic")
          target.plannedKg = heavy.loads[i];
        else {
          target.suggestion = heavy.loads[i];
          target.offerReps = heavy.reps;
        }
      }
      groups
        .get(name)
        .sets.push(
          prescribe({ w: target.plannedKg, r: a.r, t: rx.role, rx: target }),
        );
    }
  }
  for (const x of groups.values()) {
    const first = x.sets[0];
    if (
      !Object.values(lifts).includes(x.name) ||
      x.sets.some((s) => s.t & 1) ||
      first.w <= d.bar
    )
      continue;
    const test = first.rx.test;
    let ramp = test
      ? barRamp(d, first.w, true)
      : warmup(d, x, d.warm?.[x.name] || presets.Standard, true);
    if (!ramp.length && !test) ramp = warmup(d, x, presets.Standard, true);
    x.sets.unshift(
      ...ramp.map(({ w, r, t }, i) =>
        prescribe({
          w,
          r,
          t,
          rx: {
            order: "warm" + i,
            text: "Warmup · " + r + " reps",
            seconds: 90,
            role: 1,
            plannedKg: w,
            plannedReps: r,
          },
        }),
      ),
    );
  }
  return {
    id: link(b, s),
    name: segments[0].session,
    ex: [...groups.values()],
    blockId: b.id,
  };
}

import { classify } from "./taxonomy.js";
export function check(value, message = "Invalid block data") {
  if (!value) throw Error(message);
}
export function checkDates(slots) {
  check(
    slots.length > 0 &&
      slots.length <= 730 &&
      new Set(slots.map((s) => s.token)).size === slots.length,
  );
  slots.forEach((s, i) =>
    check(
      s.token &&
        Number.isInteger(ordinal(s.date)) &&
        iso(ordinal(s.date)) === s.date &&
        (!i || slots[i - 1].date < s.date),
      "Dates overlap or are invalid",
    ),
  );
}
export function validateBlock(b) {
  check(
    b.id &&
      modes.includes(b.source.mode) &&
      ["draft", "archived", "active", "paused"].includes(b.status),
  );
  check(
    b.source.days >= 1 &&
      b.source.days <= 366 &&
      b.source.rotationDays > 0 &&
      b.source.rows.length <= 2000,
  );
  check(
    ["Fixed", "Assisted", "Automatic"].includes((b.adaptive ??= "Assisted")),
  );
  b.previous ??= [];
  b.lockedLifts ??= [];
  b.adjustments ??= [];
  b.reviewed ??= [];
  for (const a of b.adjustments) if (a.heavy) a.heavy.accepted ??= true;
  for (const plan of [b.plan, ...b.previous]) {
    checkDates(plan.slots);
    plan.goals ??= {};
    for (const m of Object.values(plan.maxes))
      check(
        m.value > 0 &&
          m.value <= 2000 &&
          m.step >= 0.01 &&
          m.step <= 500 &&
          ["kg", "lb"].includes(m.unit),
      );
    for (const s of plan.slots) {
      s.swaps ??= {};
      s.weights ??= {};
      s.original ??= {};
      const g = rows(b, s);
      check(
        g.length &&
          g.every(
            (r) =>
              restRow(r) ||
              ((r.key || b.status === "draft") &&
                Number.isInteger(r.sets) &&
                r.sets >= 1 &&
                r.sets <= 30 &&
                bounds(r.reps)[0] > 0 &&
                bounds(r.reps).at(-1) <= 100),
          ),
      );
      check(
        Object.values(s.weights).every(
          (w) => Number.isFinite(w) && w >= 0 && w <= 3000,
        ),
      );
    }
  }
  return b;
}
export function agenda(d, k, under = false) {
  const b = running(d),
    s = slotOn(b, k),
    manual = under ? null : d.schedule[k],
    tid = manual ?? (s ? undefined : at(d.rotation, k)),
    template = d.plans.find((p) => p.id === tid),
    block = s && !manual;
  const key = block
    ? link(b, s)
    : template
      ? "calendar:" + k + ":" + template.id
      : null;
  const actual = d.history.filter((w) => day(w.start) === k);
  const assigned =
    key &&
    (d.history.find((w) => w.id === key) ||
      (!block &&
        actual.find((w) => w.source === tid && !w.id.startsWith("calendar:"))));
  const live = d.active && (d.active.id === key || day(d.active.start) === k);
  const first = block && rows(b, s)[0],
    rest = tid === null || tid === "rest" || (!!first && restRow(first));
  const title = template?.name || first?.session;
  return {
    b,
    s,
    block,
    manual,
    template,
    key,
    title,
    rest,
    assigned,
    live,
    sessions: [...new Set([...actual, ...(assigned ? [assigned] : [])])],
    pending: !!title && !rest && !assigned && key !== d.active?.id,
  };
}
export function revise(d, b, plan, undo = false) {
  check(b === running(d), "Block changed. Reopen Calendar.");
  checkDates(plan.slots);
  for (const s of b.plan.slots)
    if (protectedDay(d, b, s))
      check(
        plan.slots.some(
          (v) => v.token === s.token && JSON.stringify(v) === JSON.stringify(s),
        ),
        "A completed, manual or protected day would change.",
      );
  for (const s of plan.slots)
    if (!b.plan.slots.some((v) => v.date === s.date))
      check(
        !d.schedule[s.date] && at(d.rotation, s.date) == null,
        "Calendar conflict on " + s.date,
      );
  if (!undo) b.previous.push(b.plan);
  b.plan = plan;
}
export function undo(d, b, today) {
  const old = copy(b.previous.at(-1)),
    keep = b.plan.slots.filter((s) => s.date < today || protectedDay(d, b, s));
  old.slots = [
    ...keep,
    ...old.slots.filter(
      (s) => s.date >= today && !keep.some((v) => v.token === s.token),
    ),
  ].sort(byDate);
  revise(d, b, old, true);
  b.previous.pop();
}
export function reset(d, b, today) {
  const base = b.previous[0] || b.plan;
  const fresh = createBlock(d, b.source, base.slots[0].date, b.initial);
  const keep = b.plan.slots.filter(
    (s) => s.date < today || done(d, b, s) || d.schedule[s.date],
  );
  const future = fresh.plan.slots.filter(
    (s) => s.date >= today && !keep.some((k) => k.day === s.day),
  );
  for (const s of future)
    s.token = base.slots.find((v) => v.day === s.day)?.token || s.token;
  fresh.plan.slots = [...keep, ...future].sort(byDate);
  checkDates(fresh.plan.slots);
  check(
    !future.some((s) => d.schedule[s.date] || at(d.rotation, s.date) != null),
    "Calendar conflict",
  );
  Object.assign(b, {
    plan: fresh.plan,
    previous: [],
    adaptive: "Assisted",
    lockedLifts: [],
    adjustments: [
      ...b.adjustments.filter((a) => !a.heavy),
      ...Object.entries(b.initial)
        .filter(([k, m]) => m.value !== b.plan.maxes[k]?.value)
        .map(([base, m]) => ({
          base,
          before: b.plan.maxes[base].value,
          after: m.value,
          date: today,
          reason: "Reset to starting max",
          unit: m.unit,
        })),
    ],
  });
}
const byDate = (x, y) => x.date.localeCompare(y.date);
export function move(d, b, s, to, action) {
  const plan = copy(b.plan),
    from = s.date,
    delta = ordinal(to) - ordinal(from);
  check(!protectedDay(d, b, s), "Protected date");
  if (action === "move") {
    const other = plan.slots.find((v) => v.date === to);
    if (other) {
      check(restRow(rows(b, other)[0]), "Choose a free date or recovery day");
      other.date = from;
    }
    plan.slots.find((v) => v.token === s.token).date = to;
  } else if (action === "repeat" || action === "deload") {
    const stage =
      action === "repeat"
        ? rows(b, s)[0].stage
        : Math.max(...b.source.rows.map((r) => r.stage));
    const days = [
      ...new Set(
        b.source.rows.filter((r) => r.stage === stage).map((r) => r.day),
      ),
    ];
    const extra = days.map((n, i) => ({
      ...plan.slots.find((v) => v.day === n),
      date: plus(from, i),
      token: id(),
      locked: false,
    }));
    const after = plan.slots.filter((v) => v.date >= from);
    check(
      !after.some((v) => protectedDay(d, b, v)),
      "Choose a date after locked workouts.",
    );
    plan.slots = [
      ...plan.slots.filter((v) => v.date < from),
      ...extra,
      ...(action === "repeat"
        ? after.map((v) => ({ ...v, date: plus(v.date, days.length) }))
        : []),
    ];
  } else {
    for (const v of plan.slots)
      if (v.date >= from && !protectedDay(d, b, v))
        v.date = plus(v.date, delta);
    if (action === "insert")
      plan.slots.push({ date: from, day: 0, weights: {}, token: id() });
  }
  plan.slots.sort(byDate);
  revise(d, b, plan);
}
export function copyCalendar(d, from, to, length) {
  const updates = {};
  for (let i = 0; i < length; i++) {
    const a = plus(from, i),
      k = plus(to, i);
    if (!d.schedule[a] || slotOn(running(d), a)) continue;
    check(
      !slotOn(running(d), k) &&
        !d.schedule[k] &&
        at(d.rotation, k) === undefined &&
        !d.rotation?.skip.includes(k) &&
        !agenda(d, k).sessions.length,
      "Calendar conflict on " + k,
    );
    updates[k] = d.schedule[a];
  }
  check(Object.keys(updates).length, "No manual workouts to copy.");
  Object.assign(d.schedule, updates);
}
export function eligible(d, b, s, name, live = false, today = day()) {
  if (b.status !== "active") return [];
  return b.plan.slots.filter(
    (v) =>
      v.date >= s.date &&
      (!live || (v.date > s.date && v.date >= today)) &&
      !protectedDay(d, b, v) &&
      rows(b, v).some(
        (r) =>
          r.key === name &&
          !b.lockedLifts.includes(r.base) &&
          !r.order.startsWith("test"),
      ),
  );
}
function sample(s) {
  return (
    s.done &&
    !(s.t & 89) &&
    !s.duration &&
    !missed(s) &&
    s.w > 0 &&
    s.w <= 500 &&
    s.r <= 100
  );
}
function reference(d, x, list) {
  const sets = d.history.flatMap((w) =>
    w.ex.flatMap((y) =>
      y.sets.filter(sample).map((s) => ({ ...s, name: y.name })),
    ),
  );
  const best = sets
    .filter((s) => s.name === x.name)
    .sort((a, b) => (assisted(x.name) ? a.w - b.w : b.w - a.w) || b.r - a.r)[0];
  const ref = { name: x.name, equipment: x.equipment || "custom" };
  if (best) return { ...ref, kg: best.w, reps: best.r };
  const a = classify(x),
    peers = new Set(
      list
        .filter(
          (v) =>
            v.group === x.group &&
            v.equipment === x.equipment &&
            a.family !== "unknown" &&
            classify(v).family === a.family &&
            classify(v).unilateral === a.unilateral,
        )
        .map((v) => v.name),
    );
  const loads = sets
    .filter((s) => peers.has(s.name))
    .map((s) => s.w)
    .sort((a, b) => a - b);
  const kg =
    assisted(x.name) || /body|none/i.test(ref.equipment)
      ? 0
      : loads.length
        ? loads[loads.length >> 1] * 0.75
        : /barbell/i.test(ref.equipment)
          ? d.bar
          : d.step;
  return { ...ref, kg, reps: 12, estimated: true };
}
function roundEven(n) {
  return n % 1 === 0.5 ? Math.round(n / 2) * 2 : Math.round(n);
}
function swapWeight(d, x, r) {
  if (!x.kg || assisted(x.name)) return x.kg;
  const ratio = r.percent
    ? r.percent / 100
    : Math.min(
        1,
        fraction(bounds(r.reps)[0], 10 - (bounds(r.rir)[0] || 0)) /
          fraction(x.reps, 10),
      );
  const w = x.kg * ratio;
  return /barbell/i.test(x.equipment)
    ? w < d.bar && !x.estimated
      ? 0
      : nearest(d, Math.max(d.bar, w))
    : Math.max(1, Math.round(w / d.step)) * d.step;
}
export function replace(
  d,
  b,
  s,
  name,
  x,
  tokens,
  list,
  live = false,
  today = day(),
) {
  const selected = eligible(d, b, s, name, live, today).filter((v) =>
    tokens.includes(v.token),
  );
  check(
    tokens.length && selected.length === tokens.length && x.name !== name,
    "Reopen the schedule.",
  );
  const ref = reference(d, x, list),
    plan = copy(b.plan);
  if (live) {
    check(d.active?.id === link(b, s));
    ref.liveFrom = d.active.id;
  }
  for (const v of plan.slots.filter((v) => tokens.includes(v.token))) {
    const g = rows(b, v);
    check(!g.some((r) => r.key === x.name), "Already in " + g[0].session);
    v.swaps ??= {};
    for (const r of g)
      if (
        r.key === name &&
        !b.lockedLifts.includes(r.base) &&
        !r.order.startsWith("test")
      ) {
        v.swaps[r.order] = ref;
        v.weights[r.order] = swapWeight(d, ref, r);
      }
  }
  revise(d, b, plan);
}
export function adjusted(d, b, maxes, from, targets = b.plan.goals) {
  const plan = copy(b.plan);
  plan.maxes = copy(maxes);
  plan.goals = copy(targets);
  for (const s of plan.slots)
    if (s.date >= from && !protectedDay(d, b, s))
      for (const r of rows(b, s)) {
        if (
          r.percent &&
          !s.swaps?.[r.order] &&
          (JSON.stringify(maxes[r.base]) !==
            JSON.stringify(b.plan.maxes[r.base]) ||
            (r.role === "Attempt 2 · goal" &&
              targets[r.base] !== b.plan.goals[r.base]))
        )
          s.weights[r.order] = weight(d, maxes[r.base], r, targets[r.base]);
      }
  return plan;
}
export function adjust(d, b, a, today) {
  const m = b.plan.maxes[a.base];
  if (a.heavy) {
    const s = b.plan.slots.find((s) => s.token === a.heavy.token);
    check(
      s &&
        s.date >= today &&
        !protectedDay(d, b, s) &&
        !b.lockedLifts.includes(a.base),
      "Session changed or locked",
    );
    b.adjustments.push(copy(a));
    return;
  }
  check(
    m.value === a.before &&
      m.unit === a.unit &&
      !b.lockedLifts.includes(a.base),
    "Training max changed or locked",
  );
  revise(
    d,
    b,
    adjusted(
      d,
      b,
      { ...b.plan.maxes, [a.base]: { ...m, value: a.after } },
      a.date > today ? a.date : today,
    ),
  );
  b.adjustments.push(copy(a));
}
function signal(d, b, s, w, base) {
  const m = b.plan.maxes[base],
    g = rows(b, s).filter(
      (r) => r.base === base && r.key === lifts[base] && !s.swaps?.[r.order],
    );
  if (!g.length) return;
  const x = w.ex.find(
    (x) => x.name === lifts[base] && !x.original && !x.originalExercise,
  );
  if (
    !x ||
    s.locked ||
    (g[0].stage >= 4 &&
      !(b.source.mode === "powerbuilding" && s.day >= 25 && s.day <= 28)) ||
    /taper|deload/i.test(g[0].session + g[0].role) ||
    /partial|short rom|reduced rom|half rep|half squat/i.test(x.notes)
  )
    return null;
  const deltas = [];
  let hard = false;
  for (const r of g) {
    const kg = s.weights[r.order],
      [low, ...high] = bounds(r.reps),
      reserve = bounds(r.rir),
      sets = x.sets.filter((v) => v.rx?.order === r.order && !(v.t & 1));
    if (
      !kg ||
      r.percent < 40 ||
      r.percent > 95 ||
      !reserve.length ||
      high.length ||
      low > 12 ||
      sets.length !== r.sets ||
      sets.some(
        (v) =>
          !v.done ||
          (v.t & 95) !== role(r) ||
          v.rx.plannedKg !== kg ||
          v.rx.plannedReps !== low ||
          (v.rx.reference != null && v.rx.reference !== m.value),
      )
    )
      return null;
    if (sets.some((v) => v.r < low || v.w < kg || missed(v))) {
      deltas.push(-1);
      continue;
    }
    if (
      sets.some(
        (v) =>
          v.w > kg * 1.15 ||
          v.r > low + 2 ||
          (v.rpe != null && (v.rpe < 5 || v.rpe > 10)),
      )
    )
      return null;
    if (
      sets.some((v) => v.t & 32 || (v.rpe != null && 10 - v.rpe < reserve[0]))
    ) {
      hard = true;
      deltas.push(
        sets.every(
          (v) =>
            v.w <= kg &&
            v.r <= low &&
            v.rpe != null &&
            10 - v.rpe <= reserve[0] - 1,
        )
          ? -1
          : 0,
      );
      continue;
    }
    const rated = sets.filter((v) => v.rpe != null),
      heavy = rated
        .filter((v) => v.w > kg && v.r === low)
        .map((v) => (v.w * factor(m.unit) * 100) / r.percent)
        .sort((a, b) => a - b);
    if (heavy.length)
      deltas.push(Math.max(0, heavy[(heavy.length - 1) >> 1] - m.value));
    else {
      const target = max(
        { name: r.key, w: kg, r: low, t: role(r), rpe: 10 - reserve[0] },
        d.formula,
      );
      deltas.push(
        Math.max(
          0,
          ...rated
            .filter((v) => v.r !== low || 10 - v.rpe >= reserve.at(-1) + 1)
            .map((v) =>
              Math.min(
                m.step,
                m.value * (max({ ...v, name: r.key }, d.formula) / target - 1),
              ),
            ),
        ),
      );
    }
  }
  const up = deltas.filter((v) => v > 0);
  return {
    delta: deltas.includes(-1)
      ? -1
      : hard || !up.length || x.sets.some(missed)
        ? 0
        : Math.min(...up),
    key: [g[0].role, role(g[0]), g[0].reps, g[0].sets].join("|"),
    id: w.id,
  };
}
export function review(d, b, w, today) {
  const current = b.plan.slots.find((s) => link(b, s) === w.id);
  if (
    !current ||
    current.locked ||
    b.status !== "active" ||
    phase(b, current) === "Deload" ||
    b.reviewed.includes(w.id)
  )
    return [];
  const from = plus(current.date, 1) > today ? plus(current.date, 1) : today;
  const plan = copy(b.plan),
    changes = [];
  for (const x of w.ex) {
    const best = x.sets.filter(sample).sort((a, b) => b.w - a.w)[0],
      source = x.originalExercise || x.original?.name;
    if (
      !best ||
      best.rx?.plannedKg === best.w ||
      (!source && current.swaps?.[best.rx?.order]?.name !== x.name) ||
      rows(b, current).some(
        (r) => r.key === (source || x.name) && r.role === "Light accessory",
      )
    )
      continue;
    for (const s of plan.slots)
      if (s.date >= from && !protectedDay(d, b, s))
        for (const r of rows(b, s)) {
          const ref = s.swaps?.[r.order];
          if (
            ref?.name === x.name &&
            (!source || ref.liveFrom === w.id) &&
            !b.lockedLifts.includes(r.base)
          ) {
            const next = {
              ...ref,
              kg: best.w,
              reps: best.r,
              estimated: false,
              liveFrom: null,
            };
            s.swaps[r.order] = next;
            s.weights[r.order] = swapWeight(d, next, r);
          }
        }
  }
  if (b.adaptive === "Automatic" && current.finish?.length)
    for (const r of rows(b, current)) {
      if (
        r.reps !== "1" ||
        !(r.percent >= 85) ||
        r.key !== lifts[r.base] ||
        r.order.startsWith("test") ||
        b.lockedLifts.includes(r.base) ||
        b.plan.goals[r.base] ||
        current.swaps?.[r.order]
      )
        continue;
      const v = w.ex
        .find((x) => x.name === r.key && !x.original)
        ?.sets.find((v) => v.rx?.order === r.order);
      if (!v || v.rpe == null || v.r !== 1 || !v.w || (v.t & 95) !== role(r))
        continue;
      const m = b.plan.maxes[r.base],
        ref = m.value / factor(m.unit),
        goal = ref + goals[r.base] + m.step / factor(m.unit);
      const target =
        v.rpe >= 9 || v.t & 32
          ? ref
          : v.rpe <= 7.5 &&
              v.w >= current.weights[r.order] &&
              max({ ...v, name: r.key }, d.formula) >= goal
            ? goal
            : null;
      if (target)
        for (const s of plan.slots)
          if (
            s.date >= from &&
            !protectedDay(d, b, s) &&
            s.finish?.[0]?.order === "test1" &&
            s.finish[0].base === r.base
          )
            s.weights.test2 = nearest(d, target);
    }
  if (JSON.stringify(plan) !== JSON.stringify(b.plan)) revise(d, b, plan);
  if (b.adaptive === "Fixed") return [];
  for (const [base, m] of Object.entries(b.plan.maxes)) {
    if (b.lockedLifts.includes(base)) continue;
    let step;
    for (const s of b.plan.slots.filter(
      (v) => v.date >= from && !protectedDay(d, b, v),
    )) {
      for (const r of rows(b, s).filter((y) => y.base === base)) {
        const heavy = heavyTarget(d, b, s, r, {
          rows,
          phase,
          role,
          lifts,
          link,
        });
        if (heavy?.evidence === w.id)
          step = {
            base,
            before: m.value,
            after: m.value,
            unit: m.unit,
            date: from,
            heavy,
            evidence: [w.id],
            reason: heavy.reason,
            changes: [s.date + " · " + label(heavy)],
            blockId: b.id,
            applied: b.adaptive === "Automatic",
          };
      }
      if (step) break;
    }
    if (step) {
      if (step.applied) adjust(d, b, step, today);
      changes.push(step);
    }
    const first = signal(d, b, current, w, base);
    if (!first?.delta) continue;
    const evidence = [w.id];
    if (first.delta < 0) {
      const previous = d.history
        .filter((y) => y.id !== w.id && y.start < w.start)
        .map((y) => {
          const s = b.plan.slots.find((s) => link(b, s) === y.id);
          return s ? signal(d, b, s, y, base) : undefined;
        })
        .find((v) => v !== undefined);
      if (
        !previous ||
        previous.key !== first.key ||
        previous.delta >= 0 ||
        b.adjustments.some((a) => !a.heavy && a.evidence?.includes(previous.id))
      )
        continue;
      evidence.push(previous.id);
    }
    const next = b.plan.slots.find(
      (s) =>
        s.date >= from &&
        !protectedDay(d, b, s) &&
        rows(b, s).some((r) => r.base === base),
    );
    if (!next || ["Deload", "Taper", "1RM test"].includes(phase(b, next)))
      continue;
    const after = first.delta > 0 ? m.value + first.delta : m.value - m.step;
    if (after < 1 || after > 2000) continue;
    const preview = adjusted(
      d,
      b,
      { ...b.plan.maxes, [base]: { ...m, value: after } },
      from,
    );
    const diff = preview.slots.flatMap((s, i) =>
      rows(b, s)
        .filter(
          (r) =>
            r.base === base &&
            s.weights[r.order] !== b.plan.slots[i].weights[r.order],
        )
        .map((r) => ({
          date: s.date,
          role: r.role,
          before: b.plan.slots[i].weights[r.order],
          after: s.weights[r.order],
        })),
    );
    if (!diff.length || diff.some((v) => !v.after || !plates(d, v.after)))
      continue;
    const a = {
      base,
      before: m.value,
      after,
      unit: m.unit,
      date: from,
      evidence,
      changes: diff.map(
        (v) =>
          v.date + " · " + v.role + " · " + v.before + " → " + v.after + " kg",
      ),
      reason:
        after > m.value * 1.075
          ? "Above 7.5% · approval required"
          : first.delta > 0
            ? "Ahead of target at comparable effort"
            : "Repeated misses or high effort · consider recovery",
    };
    const applied =
      b.adaptive === "Automatic" &&
      after > m.value &&
      after <= m.value * 1.075 + 1e-8;
    if (applied) adjust(d, b, a, today);
    changes.push({ ...a, applied, blockId: b.id });
  }
  if (changes.length) b.reviewed.push(w.id);
  return changes;
}
export function attemptAdvice(d, x) {
  const tests = x.sets.filter((v) => v.rx?.test),
    pending = tests.find((v) => !v.done),
    prior = tests.filter((v) => v.done),
    last = prior.at(-1);
  if (
    !last ||
    (tests.length > 4 && !pending) ||
    x.original ||
    prior.some(
      (v, i) => v !== tests[i] || v.rx.variation !== x.name || (v.t & 95) !== 2,
    )
  )
    return;
  if (prior.some((v) => v.r !== 1 || !v.w || v.t & 32 || v.rpe >= 9.5))
    return { message: "Stop here · skip remaining attempts" };
  if (!last.rpe)
    return { message: "Rate your last single for an optional target" };
  if (
    (pending &&
      (pending.manualTarget ||
        pending.w !== pending.rx.plannedKg ||
        pending.r !== 1)) ||
    (!pending && x.sets.at(-1) !== last)
  )
    return;
  const step = last.rx.stepKg || d.step,
    goal = pending?.rx.order === "test2",
    limit = Math.min(
      max({ ...last, name: x.name }, d.formula),
      last.w * (goal && last.rpe <= 7 ? 1.125 : last.rpe <= 8 ? 1.075 : 1.04),
    ),
    preferred =
      last.w +
      (last.rpe <= 8
        ? goals[Object.keys(lifts).find((k) => lifts[k] === x.name)] || step
        : step);
  const loads = Array.from(
    { length: 100 },
    (_, i) => last.w + (i + 1) * step,
  ).filter((w) => w <= limit + 0.001 && plates(d, w));
  if (!loads.length)
    return { message: "No higher load supported · stop or repeat" };
  const target = pending
    ? Math.min(pending.w > last.w ? pending.w : Infinity, loads.at(-1))
    : loads.sort(
        (a, b) => Math.abs(a - preferred) - Math.abs(b - preferred),
      )[0];
  return {
    target,
    message: pending ? "Optional target" : "Try another single",
    pending,
    last,
    number: tests.length + 1,
  };
}
