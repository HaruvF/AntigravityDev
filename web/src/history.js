import Papa from "papaparse";
import { id, kg, day, working, max } from "./core.js";
export function importCsv(text, history) {
  const parsed = Papa.parse(text, {
    header: true,
    skipEmptyLines: "greedy",
    transformHeader: (h) => h.trim().toLowerCase(),
  });
  const fields = parsed.meta.fields || [];
  const android = fields.includes("workout_name");
  if (
    parsed.errors.length ||
    ![
      "date",
      "exercise",
      "reps",
      android ? "weight" : "kg",
      android ? "workout_name" : "workout",
    ].every((k) => fields.includes(k))
  )
    throw Error("Choose a workout CSV exported by RPE 11.");
  const sessions = new Map();
  for (const r of parsed.data) {
    if (!r.exercise || ["false", "0"].includes(r.completed)) continue;
    const name = r.workout_name || r.workout,
      start = r.start_ms
        ? Number(r.start_ms)
        : Date.parse(
            r.date.replace(" ", "T") +
              (r.date.length === 10 ? "T12:00:00" : ""),
          );
    const duration = Number(r.duration_min || 0),
      w = kg(Number(r.weight ?? r.kg), r.unit),
      reps = Number(r.reps),
      t = Number(r.tags || r["tag mask"] || 0),
      rpe = r.rpe?.trim()
        ? Number(r.rpe)
        : r.rir?.trim()
          ? 10 - Number(r.rir)
          : null;
    if (
      !name ||
      !Number.isFinite(start) ||
      (r.start_ms && !r.session_id?.trim()) ||
      (r.end_ms && (!Number.isFinite(+r.end_ms) || +r.end_ms < start)) ||
      (r.seconds && !(+r.seconds >= 0 && Number.isFinite(+r.seconds))) ||
      !(duration >= 0 && duration <= 1440) ||
      !(w >= 0 && w < 100000) ||
      !Number.isInteger(reps) ||
      reps < 0 ||
      (reps === 0 &&
        !(Number(r.seconds) > 0) &&
        (!(t & 32) || !r.reps?.trim())) ||
      !Number.isInteger(t) ||
      (rpe !== null && !(rpe >= 5 && rpe <= 10))
    )
      throw Error("Invalid workout data in CSV.");
    const key = r.session_id || name + " " + start;
    if (
      sessions.has(key) &&
      (sessions.get(key).start !== start || sessions.get(key).name !== name)
    )
      throw Error("Conflicting session ID in CSV.");
    if (!sessions.has(key))
      sessions.set(key, {
        name,
        start,
        end: Number(r.end_ms) || start + duration * 60000,
        id: r.session_id || id(),
        ex: [],
      });
    const list = sessions.get(key).ex;
    let x = list.find((x) => x.name === r.exercise);
    if (!x) {
      x = { name: r.exercise, notes: r.notes, link: r.superset, sets: [] };
      list.push(x);
    }
    x.sets.push({
      w,
      r: reps,
      duration: Number(r.seconds) || 0,
      t,
      rpe,
      targetReps: Number(r.target_reps) || null,
      done: true,
    });
  }
  return [...sessions.values()].filter(
    (w) =>
      !history.some((h) =>
        fields.includes("session_id")
          ? h.id === w.id || (h.start === w.start && h.name === w.name)
          : h.name === w.name &&
            (android
              ? Math.floor(h.start / 60000) === Math.floor(w.start / 60000)
              : day(h.start) === day(w.start)),
      ),
  );
}
export function liftTrend(history, lift, formula, days, now) {
  return history
    .filter((w) => !days || now - w.start <= days * 86400000)
    .flatMap((w) => {
      const sets = working(w).filter((s) => s.name === lift && !(s.t & 24));
      if (!sets.length) return [];
      const best = sets.reduce((a, b) =>
        max(b, formula) > max(a, formula) ? b : a,
      );
      return [{ ...best, date: w.start, estimate: max(best, formula) }];
    });
}
