import { key, units, kg, day } from "./core.js";

// Use the same three slots per period as the Android portable archive.
export function readGoals(
  d,
  months = d.android?.personal?.lift_goals?.months || 1,
) {
  const saved = d.android?.personal?.lift_goals || {};
  const defaults = [...d.pinned, "Bench Press", "Squat", "Deadlift"].filter(
    (n, i, a) => a.findIndex((m) => key(m) === key(n)) === i,
  );
  const slots = defaults.slice(0, 3).map((n, i) => {
    const target = Number(saved[months + ".kg." + i]) || 0;
    return {
      name: saved[months + ".name." + i] || n,
      target,
      input: target ? units(target, d.unit) : "",
    };
  });
  return { months, slots, due: saved[months + ".due"] };
}
export function saveGoals(d, { months, slots, due }, now = new Date()) {
  const saved = { ...d.android?.personal?.lift_goals, months };
  let any = false;
  slots.forEach(({ name, input, target }, i) => {
    if (!name || !Number.isFinite(+input) || +input < 0 || +input > 9999)
      throw Error("Check goal weights");
    const amount =
      +input === units(target, d.unit) ? target : kg(+input, d.unit);
    saved[months + ".name." + i] = name;
    saved[months + ".kg." + i] = String(amount);
    any ||= amount > 0;
  });
  const next = new Date(now.getFullYear(), now.getMonth() + months + 1, 0);
  next.setDate(Math.min(now.getDate(), next.getDate()));
  if (any) saved[months + ".due"] = due > day(now) ? due : day(next);
  else delete saved[months + ".due"];
  ((d.android ??= {}).personal ??= {}).lift_goals = saved;
}

export function summary(d, stats, today) {
  const logs = d.logs
    .filter((l) => l.day <= today && Number.isFinite(l.w) && l.w > 0)
    .sort((a, b) => b.day.localeCompare(a.day));
  const w = logs[0]?.w;
  const diff = (a, b) => (Date.parse(a) - Date.parse(b)) / 86400000;
  const old =
    w &&
    diff(today, logs[0].day) <= 2 &&
    logs
      .filter((l) => Math.abs(diff(logs[0].day, l.day) - 30) <= 2)
      .sort(
        (a, b) =>
          Math.abs(diff(logs[0].day, a.day) - 30) -
          Math.abs(diff(logs[0].day, b.day) - 30),
      )[0];
  const keys = ["bench press", "squat", "deadlift"];
  const sum = (a) =>
    a.length === 3 && a.every((x) => x > 0 && Number.isFinite(x))
      ? a.reduce((a, b) => a + b)
      : null;
  const standard =
    d.pinned.length === 3 && keys.every((k) => d.pinned.map(key).includes(k));
  const total = standard ? sum(keys.map((k) => stats.best[k]?.w)) : null;
  const goals = readGoals(d).slots;
  const target =
    total && sum(keys.map((k) => goals.find((g) => key(g.name) === k)?.target));
  const e = sum(keys.map((k) => stats.current[k]));
  const female =
    d.android?.equipment?.female ??
    (["Male", "Female"].includes(d.sex) ? d.sex === "Female" : null);
  const dots = scoreDots(e, w, female);
  return { w, delta: old ? w - old.w : null, total, target, dots };
}

export function scoreDots(e, w, female) {
  let dots = null;
  if (e && w && female != null) {
    const b = Math.max(40, Math.min(w, female ? 150 : 210));
    const coefficients = female
      ? [-0.0000010706, 0.0005158568, -0.1126655495, 13.6175032, -57.96288]
      : [-0.000001093, 0.0007391293, -0.1918759221, 24.0900756, -307.75076];
    dots = Math.round((500 * e) / coefficients.reduce((a, c) => a * b + c));
  }
  return dots;
}
