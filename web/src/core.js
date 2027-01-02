export const copy = (x) => JSON.parse(JSON.stringify(x));
export const id = () => crypto.randomUUID();
export const day = (date = new Date()) => {
  const d = new Date(date);
  return new Date(+d - d.getTimezoneOffset() * 60000)
    .toISOString()
    .slice(0, 10);
};
export const names = [
  "Warmup",
  "Top set",
  "Backoff",
  "Paused",
  "Beltless",
  "Failure",
  "Drop set",
];
export const round = (n) => Math.round(n * 100) / 100;
export const units = (kg, unit) => round(kg * (unit === "lb" ? 2.20462262 : 1));
export const kg = (w, unit) =>
  Math.round((w / (unit === "lb" ? 2.20462262 : 1)) * 1000) / 1000;
export const fmtTime = (s) =>
  [
    ...(s >= 3600 ? [Math.floor(s / 3600)] : []),
    Math.floor(s / 60) % 60,
    s % 60,
  ]
    .map((n) => String(n).padStart(2, "0"))
    .join(":");
export const initial = (plans) => ({
  version: 1,
  plans,
  active: null,
  history: [],
  custom: [],
  logs: [],
  goal: 4,
  rest: 90,
  unit: "kg",
  theme: "Cyberpunk",
  formula: "Auto",
  bar: 20,
  step: 2.5,
  name: "Athlete",
  schedule: {},
  pinned: ["Bench press", "Deadlift", "Squat"],
  unlocks: {},
  sound: true,
  notify: false,
});
export const set = (w = 0, r = 5, t = 0) => ({ w, r, t });
import { barRamp } from "./loading.js";
export function plan(
  top,
  reps,
  bar,
  step,
  warm,
  back,
  drop = 15,
  gear = { bar, step },
) {
  if (!warm) return Array.from({ length: 3 }, () => set(top, reps));
  const ramp = bar
    ? barRamp(gear, top).map((v) => set(v.w, v.r, 1))
    : [bar || top * 0.2, top * 0.4, top * 0.6, top * 0.8]
        .map((w, i) =>
          set(
            i === 0 && bar ? bar : round(Math.round(w / step) * step),
            i < 2 ? 8 : 5,
            1,
          ),
        )
        .filter(
          (s, i, a) =>
            s.w > 0 &&
            s.w >= bar &&
            s.w < top &&
            a.findIndex((v) => v.w === s.w) === i,
        );
  if (!ramp.length || (back && round((top * (100 - drop)) / 100) < bar))
    throw Error("Choose a heavier top weight or turn off warmups.");
  return [
    ...ramp,
    ...Array.from({ length: 3 }, (_, i) =>
      back
        ? i
          ? set(round((top * (100 - drop)) / 100), reps, 4)
          : set(top, reps, 2)
        : set(top, reps),
    ),
  ];
}
export function clearEx(list) {
  return list.map(({ name, notes, rest, sets, link }) => ({
    name,
    notes,
    rest,
    link,
    sets: sets.map(({ w, r, t, targetReps, duration, restOverride, rx }) => ({
      w,
      r: targetReps > 0 ? targetReps : r,
      t: t & 95,
      ...(duration ? { duration } : {}),
      ...(restOverride ? { restOverride } : {}),
      ...(!restOverride && rx?.seconds ? { restOverride: rx.seconds } : {}),
    })),
  }));
}
export function templateEx(w) {
  return clearEx(
    w.ex
      .filter((x) => !x.splitPart)
      .map((x) => x.original || { ...x, notes: x.programNotes || "" }),
  );
}
export const prescribe = (s) => ({
  ...s,
  targetReps: s.r || null,
  manualTarget: false,
});
export function references(history, x) {
  const byRole = new Map(),
    slots = new Map();
  for (const w of history)
    for (const prev of w.ex) {
      if (prev.name.trim().toLowerCase() !== x.name.trim().toLowerCase())
        continue;
      const roles = new Map();
      for (const s of prev.sets.filter((s) => s.done)) {
        const role = s.t & 95;
        if (!roles.has(role)) roles.set(role, []);
        roles.get(role).push(s);
      }
      for (const [role, sets] of roles)
        if (!byRole.has(role)) byRole.set(role, sets);
    }
  return x.sets.map((s) => {
    const k = s.t & 95,
      i = slots.get(k) || 0;
    slots.set(k, i + 1);
    const old = byRole.get(k)?.[i];
    return old?.r > 0 && Number.isFinite(old.w) && old.w >= 0 ? old : null;
  });
}
export function useGhost(s, g) {
  if (
    !s.done &&
    !s.manualTarget &&
    g?.r > 0 &&
    Number.isFinite(g.w) &&
    g.w >= 0 &&
    ((s.t ^ g.t) & 95) === 0
  )
    Object.assign(s, { w: g.w, r: g.r, targetReps: g.r, manualTarget: true });
}
export function start(p) {
  return {
    id: id(),
    source: p?.id,
    name: p?.name || "Quick workout",
    start: Date.now(),
    ex: clearEx(p?.ex || []).map((x) => ({
      programNotes: p?.end ? "" : x.notes,
      ...x,
      notes: p?.end ? "" : x.notes,
      sets: x.sets.map(prescribe),
    })),
  };
}
export function completed(w) {
  return w.ex
    .map((x) => ({ ...x, sets: x.sets.filter((s) => s.done) }))
    .filter((x) => x.sets.length);
}
export const working = (w) =>
  w.ex.flatMap((x) =>
    x.sets
      .filter((s) => s.done && !(s.t & 1) && s.r > 0)
      .map((s) => ({ ...s, name: x.name })),
  );
export const volume = (w) =>
  round(working(w).reduce((a, s) => a + s.w * s.r, 0));
export function key(name) {
  const n = name
    .toLowerCase()
    .replace(/[() -]+/g, " ")
    .trim();
  if (
    [
      "barbell bench press medium grip",
      "barbell bench press",
      "flat barbell bench press",
      "bench press barbell",
      "bench press powerlifting",
      "bench",
    ].includes(n)
  )
    return "bench press";
  if (
    [
      "barbell squat",
      "barbell full squat",
      "back squat",
      "barbell back squat",
      "squat barbell",
      "back squat barbell",
    ].includes(n)
  )
    return "squat";
  if (
    ["barbell deadlift", "conventional deadlift", "deadlift barbell"].includes(
      n,
    )
  )
    return "deadlift";
  return n;
}
const chart = [
  1, 0.955, 0.922, 0.892, 0.863, 0.837, 0.811, 0.786, 0.762, 0.739, 0.707, 0.68,
];
export function fraction(reps, rpe) {
  const i = reps - 1 + 10 - rpe,
    a = Math.floor(i);
  return i >= 11
    ? (0.68 * 42) / (31 + i)
    : chart[a] + (chart[a + 1] - chart[a]) * (i - a);
}
export const assisted = (name) => /\b(assisted|assistance)\b/i.test(name);
export const missed = (s) =>
  s.r <= 0 || (s.targetReps != null && s.r < s.targetReps);
export function max(s, formula = "Auto") {
  if (
    !Number.isFinite(s.w) ||
    s.w <= 0 ||
    !Number.isInteger(s.r) ||
    s.r <= 0 ||
    s.t & 1 ||
    assisted(s.name)
  )
    return 0;
  const auto = !["Epley", "Wathan", "Brzycki"].includes(formula);
  if (auto)
    formula =
      /squat|bench press|deadlift|overhead press|military press|barbell row|bent over row|pendlay|leg press|pull up|chin up|dip|clean|snatch|rdl/.test(
        key(s.name || ""),
      )
        ? "Wathan"
        : "Epley";
  const r = Math.min(16, auto && s.r > 10 ? 10 + (s.r - 10) * 0.45 : s.r);
  const raw =
    r === 1
      ? s.w
      : formula === "Brzycki"
        ? (36 * s.w) / (37 - r)
        : formula === "Wathan"
          ? (100 * s.w) / (48.8 + 53.8 * Math.exp(-0.075 * r))
          : s.w * (1 + r / 30);
  const base = auto ? s.w + 0.8 * Math.max(0, raw - s.w) : raw;
  const reps = Math.min(16, s.r);
  const estimate =
    Number.isFinite(s.rpe) &&
    s.rpe >= 5 &&
    s.rpe < 10 &&
    !(s.t & 32) &&
    !missed(s)
      ? (base * fraction(reps, 10)) / fraction(reps, s.rpe)
      : base;
  return Number.isFinite(estimate) ? estimate : 0;
}

// One lifetime baseline per exercise and paused/beltless combination.
export function observe(index, s, formula) {
  const value = max(s, formula);
  if (!value || s.done === false) return [];
  const k = key(s.name) + "|" + (s.t & 24);
  const best = index.get(k) || { estimate: 0, volume: 0, loads: new Map() };
  if (s.w > 500 || s.r > 100 || (best.lastLoad && s.w - best.lastLoad > 100))
    return [];
  best.lastLoad = s.w;
  const result = [];
  const eps = 0.0001;
  if (
    best.estimate > 0 &&
    ![...best.loads].some(([r, w]) => r >= s.r && w + eps >= s.w)
  ) {
    if (value > best.estimate + eps) result.push("e1RM");
    if (s.r <= 12) result.push(s.r + "RM");
    if (s.w * s.r > best.volume + eps) result.push("Volume");
  }
  best.estimate = Math.max(best.estimate, value);
  best.volume = Math.max(best.volume, s.w * s.r);
  best.loads.set(s.r, Math.max(best.loads.get(s.r) || 0, s.w));
  index.set(k, best);
  return result;
}
export function records(s, prior, formula) {
  const index = new Map();
  for (const p of prior) if (p !== s) observe(index, p, formula);
  return observe(index, s, formula);
}
export function refreshRecords(d, index = new Map(), exact = null) {
  const sessions = [...(d.active ? [d.active] : []), ...d.history]
    .reverse()
    .sort((a, b) => a.start - b.start);
  for (const w of sessions) {
    const rows = w.ex.flatMap((x) => x.sets.map((s) => ({ s, name: x.name })));
    rows.sort(
      (a, b) => (a.s.completedAt ?? Infinity) - (b.s.completedAt ?? Infinity),
    );
    for (const { s, name } of rows) {
      const prev = index.get(key(name) + "|" + (s.t & 24))?.lastLoad;
      if (
        exact &&
        s.done &&
        max({ ...s, name }, d.formula) &&
        s.w <= 500 &&
        s.r <= 100 &&
        (!prev || s.w - prev <= 100)
      ) {
        const id = JSON.stringify([name, s.t & 24, s.w]);
        exact.set(id, Math.max(s.r, exact.get(id) || 0));
      }
      const badges = s.done ? observe(index, { ...s, name }, d.formula) : [];
      if (
        s.pr?.join("|") !== badges.join("|") &&
        (badges.length || s.pr?.length)
      ) {
        if (w !== d.active && s.pr?.length && !s.originalPr)
          s.originalPr = s.pr;
        s.pr = badges;
      }
    }
  }
}
export function profile(history, formula) {
  const best = {},
    current = {},
    weekly = {},
    totals = { sets: 0, volume: 0, prs: 0 };
  for (const w of history) {
    const session = new Map();
    const d = new Date(w.start);
    d.setDate(d.getDate() - ((d.getDay() + 6) % 7));
    const monday = day(d);
    for (const s of working(w)) {
      const k = key(s.name),
        old = best[k];
      if (
        !(s.t & 24) &&
        max(s, formula) > 0 &&
        (!Object.hasOwn(best, k) ||
          old.w < s.w ||
          (old.w === s.w && old.r < s.r))
      )
        Object.defineProperty(best, k, {
          value: s,
          enumerable: true,
          configurable: true,
        });
      if (!(s.t & 24) && max(s, formula) > 0)
        session.set(k, Math.max(max(s, formula), session.get(k) || 0));
      totals.sets++;
      totals.volume += s.w * s.r;
      if (s.pr?.length) totals.prs++;
      weekly[monday] = (weekly[monday] || 0) + s.w * s.r;
    }
    for (const [k, v] of session)
      if (!Object.hasOwn(current, k))
        Object.defineProperty(current, k, { value: v, enumerable: true });
  }
  return { best, current, totals, weekly };
}
import milestones from "./milestones.json" with { type: "json" };
export function streak(history, goal, now = new Date()) {
  const totals = new Map();
  for (const w of history) {
    const t = new Date(w.start);
    t.setDate(t.getDate() - ((t.getDay() + 6) % 7));
    const k = day(t);
    totals.set(k, (totals.get(k) || 0) + 1);
  }
  const monday = new Date(now);
  monday.setDate(monday.getDate() - ((monday.getDay() + 6) % 7));
  if ((totals.get(day(monday)) || 0) < goal)
    monday.setDate(monday.getDate() - 7);
  let n = 0;
  while ((totals.get(day(monday)) || 0) >= Math.max(1, goal)) {
    n++;
    monday.setDate(monday.getDate() - 7);
  }
  return n;
}
function weekCount(d) {
  const t = new Date();
  t.setDate(t.getDate() - ((t.getDay() + 6) % 7));
  const start = day(t),
    end = day();
  return d.history.filter((w) => day(w.start) >= start && day(w.start) <= end)
    .length;
}
const tiers = ["Bronze", "Silver", "Gold", "Platinum"];
export const trophies = milestones.map(({ id, title, lift, target, tier }) => {
  const kind = id.split("_")[0],
    unit = lift
      ? lift + " kg"
      : {
          cnt: "sessions",
          vol: "kg lifted",
          wlog: "weight entries",
          steps: "steps in a day",
        }[kind];
  return [
    title,
    target.toLocaleString("en") + " " + unit,
    tiers.find((t) => t.toUpperCase() === tier),
    (d, p) => {
      if (lift)
        return Object.values(p.best).some(
          (s) =>
            (kind === "ohp"
              ? /overhead press|military press/i.test(s.name)
              : key(s.name) === key(lift)) && s.w >= target,
        );
      if (kind === "steps") return d.logs.some((l) => l.steps >= target);
      return (
        (kind === "wlog"
          ? d.logs.filter((l) => l.w).length
          : kind === "cnt"
            ? d.history.length
            : p.totals.volume) >= target
      );
    },
    id,
    (d, p) => {
      if (lift)
        return Math.max(
          0,
          ...Object.values(p.best)
            .filter((s) =>
              kind === "ohp"
                ? /overhead press|military press/i.test(s.name)
                : key(s.name) === key(lift),
            )
            .map((s) => s.w),
        );
      if (kind === "steps")
        return d.logs.reduce((a, l) => Math.max(a, l.steps || 0), 0);
      if (kind === "wlog") return d.logs.filter((l) => l.w).length;
      return kind === "cnt" ? d.history.length : p.totals.volume;
    },
  ];
});
for (const [i, n] of [1, 2, 4, 12].entries())
  trophies.push([
    [
      "Weekly Protocol I",
      "Weekly Protocol II (2 Wks)",
      "Monthly Machine (4 Wks)",
      "Unbreakable Discipline (12 Wks)",
    ][i],
    "Reach your weekly goal for " + n + " weeks",
    tiers[i],
    (d) => (n === 1 ? weekCount(d) >= d.goal : streak(d.history, d.goal) >= n),
    n === 1 ? "wk_this_week" : "wk_streak_" + n,
    (d) => (n === 1 ? weekCount(d) : streak(d.history, d.goal)),
  ]);
export function phaseWeeks(d) {
  const rows = d.logs
    .filter((l) => l.w)
    .sort((a, b) => a.day.localeCompare(b.day));
  const groups = new Map();
  for (const l of rows) {
    const t = new Date(l.day + "T12:00:00");
    t.setDate(t.getDate() - ((t.getDay() + 6) % 7));
    const k = day(t);
    if (!groups.has(k)) groups.set(k, []);
    groups.get(k).push(l.w);
  }
  const ok = (delta) =>
    /Cut/.test(d.phase)
      ? delta <= -0.1 + 1e-9
      : /Bulk/.test(d.phase)
        ? delta >= 0.1 - 1e-9
        : Math.abs(delta) <= 1;
  if (groups.size < 2)
    return rows.length > 1 &&
      Date.parse(rows.at(-1).day) - Date.parse(rows[0].day) >= 5 * 86400000 &&
      ok(rows.at(-1).w - rows[0].w)
      ? 1
      : 0;
  const weeks = [...groups.keys()].map(Date.parse);
  const averages = [...groups.values()].map(
    (xs) => xs.reduce((a, b) => a + b) / xs.length,
  );
  let count = 0;
  for (
    let i = averages.length - 1;
    i > 0 &&
    weeks[i] - weeks[i - 1] === 604800000 &&
    ok(averages[i] - averages[i - 1]);
    i--
  )
    count++;
  return count;
}
for (const [i, n] of [1, 2, 4, 8].entries())
  trophies.push([
    ["Locked In", "Momentum", "Master", "Apex"][i] + " (" + n + " wk)",
    "Stay on phase for " + n + " weeks",
    tiers[i],
    (d) => phaseWeeks(d) >= n,
    "phase_" + n + "w",
    (d) => phaseWeeks(d),
  ]);
trophies.push([
  "RPE 11 Platinum",
  "Earn 12 trophies",
  "Platinum",
  (d) =>
    trophies.filter(
      ([name, , , , id]) => id !== "rpe11_platinum" && d.unlocks[name],
    ).length >= 12,
  "rpe11_platinum",
  (d) =>
    trophies.filter(
      ([name, , , , id]) => id !== "rpe11_platinum" && d.unlocks[name],
    ).length,
]);
export const equippedTitle = (d) =>
  trophies
    .find((t) => t[4] === d.titleId && d.unlocks[t[0]])?.[0]
    ?.split(" (")[0];
export function unlock(d, stats) {
  const fresh = [];
  for (const [title, , , check] of trophies)
    if (!Object.hasOwn(d.unlocks, title) && check(d, stats)) {
      d.unlocks[title] = Date.now();
      fresh.push(title);
    }
  return fresh;
}
