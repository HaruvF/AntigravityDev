import { recommended } from "./taxonomy.js";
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
      Object.assign(t, { w, t: (t.t & ~71) | 4, targetReps: t.r, rpe: null });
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
export function replacements(
  list,
  workout,
  focus,
  lookup,
  last,
  browse = true,
) {
  const choices = list.filter(
    (x) =>
      !workout.ex.some((y) => y.name.toLowerCase() === x.name.toLowerCase()),
  );
  const top = browse
    ? recommended(choices, lookup.get(focus.name) || focus, last)
    : [];
  return [...top, ...choices.filter((x) => !top.includes(x))];
}

export function replacePending(workout, focus, item, active) {
  const i = workout.ex.indexOf(focus);
  if (i < 0 || workout.ex.some((x) => x.name === item.name)) return false;
  const done = focus.sets.filter((s) => s.done);
  if (active && done.length === focus.sets.length) return false;
  item.link = focus.link;
  if (active) {
    const pending = focus.sets.filter(
      (s) => !s.done && !(s.rx && s.t & 128 && s.t & 1),
    );
    if (pending.some((s) => s.rx)) {
      item.notes = focus.notes;
      item.sets = pending.map((s, i) => {
        if (!s.rx) return item.sets[i] || { w: 0, r: s.r, t: s.t & 95 };
        const w = item.sets[i]?.w || 0,
          r = s.rx.plannedReps;
        const text = s.rx.text
          .split(" · ")
          .filter((t, i) => !i || / reps$| RIR$|^Rest |^Pump$|^Deload$/.test(t))
          .join(" · ");
        return {
          w,
          r,
          t: s.t & 95,
          targetReps: r,
          restOverride: s.restOverride,
          manualTarget: false,
          rx: {
            order: s.rx.order,
            variation: item.name,
            plannedKg: w,
            originalKg: w,
            plannedReps: r,
            text,
            role: s.t & 95,
            targetRir: s.rx.targetRir,
            stage: s.rx.stage,
            seconds: s.rx.seconds,
            deload: s.rx.deload,
          },
        };
      });
    }
    item.original =
      focus.original ||
      JSON.parse(JSON.stringify({ ...focus, notes: focus.programNotes || "" }));
    if (done.length) {
      const retained = { ...focus, sets: done, splitPart: true };
      workout.ex.splice(i, 1, retained, item);
      return true;
    }
  }
  workout.ex.splice(i, 1, item);
  return true;
}

export function searchCatalog(data, query, group) {
  const norm = (s) =>
    s
      .toLowerCase()
      .replace(/[^\p{L}\p{N}]+/gu, " ")
      .trim()
      .replace(/\bpull down\b/g, "pulldown")
      .split(/ +/)
      .map(
        (t) =>
          ({
            db: "dumbbell",
            bb: "barbell",
            kb: "kettlebell",
            rdl: "romanian deadlift",
            ohp: "overhead press",
          })[t] || t,
      )
      .join(" ");
  const q = norm(query),
    terms = q.split(" ");
  return data
    .filter((x) => group === "All" || x.group === group)
    .map((x) => {
      const n = norm(x.name),
        alias = norm(x.aliases || "");
      const fields = [n, alias, x.equipment, x.primary, x.secondary, x.group]
        .join(" ")
        .toLowerCase();
      return {
        x,
        rank: !q
          ? 0
          : n === q
            ? 0
            : alias === q
              ? 1
              : n.startsWith(q)
                ? 2
                : terms.every((t) => n.includes(t))
                  ? 3
                  : terms.every((t) => fields.includes(t))
                    ? 4
                    : 5,
      };
    })
    .filter((v) => v.rank < 5)
    .sort((a, b) => a.rank - b.rank)
    .map((v) => v.x);
}

export function nextInGroup(ex, link) {
  const members = ex.filter((x) => x.link === link);
  for (const warm of [true, false]) {
    const lanes = members.map((x) =>
      x.sets.filter((s) => !!(s.t & 1) === warm),
    );
    for (let i = 0; i < Math.max(...lanes.map((l) => l.length)); i++) {
      const lane = lanes.findIndex((l) => l[i] && !l[i].done);
      if (lane >= 0) {
        const x = members[lane],
          s = lanes[lane][i];
        return { s, name: x.name, index: x.sets.indexOf(s) };
      }
    }
  }
}
export function roundRest(ex, x, s) {
  if (!x.link || (s.restOverride >= 5 && s.restOverride <= 600)) return true;
  if (s.t & 1) return false;
  const work = (x) => x.sets.filter((r) => !(r.t & 1));
  const round = work(x).indexOf(s);
  return ex
    .filter((y) => y.link === x.link)
    .every((y) => y === x || !work(y)[round] || work(y)[round].done);
}
