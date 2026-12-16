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
export function plan(top, reps, bar, step, warm, back, drop = 15) {
  if (!warm) return Array.from({ length: 3 }, () => set(top, reps));
  const ramp = [bar || top * 0.2, top * 0.4, top * 0.6, top * 0.8]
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
          ? set(round((top * (100 - drop)) / 100), 5, 4)
          : set(top, 5, 2)
        : set(top, 5),
    ),
  ];
}
export function clearEx(list) {
  return list.map(({ name, notes, rest, sets, link }) => ({
    name,
    notes,
    rest,
    link,
    sets: sets.map(({ w, r, t, rpe }) => ({ w, r, t, rpe })),
  }));
}
export function templateEx(w) {
  return clearEx(w.ex.map((x) => x.original || x));
}
export function start(p) {
  return {
    id: id(),
    source: p?.id,
    name: p?.name || "Quick workout",
    start: Date.now(),
    ex: clearEx(p?.ex || []),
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
function fraction(reps, rpe) {
  const i = reps - 1 + 10 - rpe,
    a = Math.floor(i);
  return i >= 11
    ? (0.68 * 42) / (31 + i)
    : chart[a] + (chart[a + 1] - chart[a]) * (i - a);
}
export function max(s, formula = "Auto") {
  if (!s.w || !s.r || s.t & 1) return 0;
  if (formula === "Auto")
    formula =
      /bench press|squat|deadlift|military press|overhead press|barbell row/i.test(
        s.name,
      )
        ? "Wathan"
        : "Epley";
  const base =
    s.r === 1
      ? s.w
      : formula === "Brzycki"
        ? (36 * s.w) / (37 - Math.min(s.r, 30))
        : formula === "Wathan"
          ? (100 * s.w) / (48.8 + 53.8 * Math.exp(-0.075 * s.r))
          : s.w * (1 + s.r / 30);
  return round((base * fraction(s.r, 10)) / fraction(s.r, s.rpe || 10));
}
export function records(s, prior, formula) {
  const previous = prior.filter(
    (p) => key(p.name) === key(s.name) && p.w > 0 && !(p.t & 1),
  );
  if (!s.w || s.t & 1 || !previous.length) return [];
  const result = [];
  if (previous.every((p) => max(p, formula) < max(s, formula)))
    result.push("1RM");
  if (
    previous.some((p) => p.r === s.r) &&
    previous.every((p) => p.r !== s.r || p.w < s.w)
  )
    result.push(s.r + "RM");
  if (previous.every((p) => p.w * p.r < s.w * s.r)) result.push("Volume");
  return result;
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
        s.w > 0 &&
        (!Object.hasOwn(best, k) ||
          old.w < s.w ||
          (old.w === s.w && old.r < s.r))
      )
        Object.defineProperty(best, k, {
          value: s,
          enumerable: true,
          configurable: true,
        });
      if (!(s.t & 24) && s.w > 0)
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
    (d) => streak(d.history, d.goal) >= n,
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
      ? delta <= -0.1
      : /Bulk/.test(d.phase)
        ? delta >= 0.1
        : Math.abs(delta) <= 1;
  if (groups.size < 2)
    return rows.length > 1 &&
      Date.parse(rows.at(-1).day) - Date.parse(rows[0].day) >= 5 * 86400000 &&
      ok(rows.at(-1).w - rows[0].w)
      ? 1
      : 0;
  const averages = [...groups.values()].map(
    (xs) => xs.reduce((a, b) => a + b) / xs.length,
  );
  let count = 0;
  for (
    let i = averages.length - 1;
    i > 0 && ok(averages[i] - averages[i - 1]);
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
  ]);
trophies.push([
  "RPE 11 Platinum",
  "Earn 12 trophies",
  "Platinum",
  (d) => trophies.filter(([name]) => d.unlocks[name]).length >= 12,
]);
export function unlock(d, stats) {
  const fresh = [];
  for (const [title, , , check] of trophies)
    if (!d.unlocks[title] && check(d, stats)) {
      d.unlocks[title] = Date.now();
      fresh.push(title);
    }
  return fresh;
}
