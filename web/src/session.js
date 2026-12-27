import { set, round, working } from "./core.js";
export function source(x) {
  if (x.sets.some((s) => s.t & 4)) return;
  const work = x.sets.filter((s) => !(s.t & 1) && s.w > 0);
  const max = Math.max(...work.map((s) => s.w));
  return work.reverse().find((s) => s.done && s.w === max);
}
export function fill(x, s, drop, step) {
  if (!s || source(x) !== s) return;
  const w = round(Math.round((s.w * (100 - drop)) / 100 / step) * step);
  const pending = x.sets
    .slice(x.sets.indexOf(s) + 1)
    .filter((t) => !t.done && !(t.t & 1));
  const count = pending.length === 1 ? 2 : Math.max(pending.length, 1);
  for (let i = 0; i < count; i++) {
    const t = pending[i];
    if (t)
      Object.assign(t, { w, t: (t.t & ~7) | 4, targetReps: t.r, rpe: null });
    else x.sets.push({ ...set(w, s.r, 4), targetReps: s.r });
  }
}
export function applyCount(x, { w, r }, count) {
  const work = x.sets.filter((s) => !(s.t & 5));
  const matches = work.filter((s) => Math.abs(s.w - w) < 0.001 && s.r === r);
  const pending = work
    .slice(work.indexOf(matches[0]) + 1)
    .filter((s) => !s.done && !matches.includes(s));
  for (let i = 0; i < count - matches.length; i++) {
    if (pending[i])
      Object.assign(pending[i], { w, r, targetReps: r, rpe: null });
    else x.sets.push({ ...set(w, r), targetReps: r });
  }
}
export function effort(history) {
  const sessions = [...history].sort((a, b) => b.end - a.end).map(working);
  const averages = sessions.map((rows) => {
    const rated = rows.filter((s) => s.rpe);
    return rated.reduce((n, s) => n + s.rpe, 0) / rated.length;
  });
  const rated = averages.filter(Number.isFinite).length;
  const productive = averages.filter((n) => n >= 7.5 && n <= 9).length;
  let high = 0,
    compared = false,
    progress = false;
  while (averages[high] >= 9.5 && averages[high] <= 10) high++;
  const previous = new Map();
  const better = (a, b) => a.w > b.w || (a.w === b.w && a.r > b.r);
  for (const [index, rows] of sessions.slice(0, high).entries()) {
    const best = new Map();
    for (const s of rows) {
      const name = s.name.toLowerCase();
      if (!best.has(name) || better(s, best.get(name))) best.set(name, s);
    }
    for (const [name, s] of best) {
      if (previous.has(name)) {
        compared = true;
        if (better(previous.get(name), s)) progress = true;
      }
      previous.set(name, s);
    }
    if (index >= 3 && compared) break;
  }
  return {
    rated,
    productive,
    high,
    recovery: high >= 4 && compared && !progress,
  };
}
export function replacements(list, workout, focus, lookup, last) {
  const group = lookup.get(focus.name)?.group;
  const rank = (x) => (last.has(x.name) ? 1 : 0) + (x.group === group ? 2 : 0);
  return list
    .filter((x) => !workout.ex.some((y) => y.name === x.name))
    .sort((a, b) => rank(b) - rank(a));
}
