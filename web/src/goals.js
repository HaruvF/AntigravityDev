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
