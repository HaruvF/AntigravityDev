import { initial, set, day, id, working, unlock, profile } from "./core.js";
const valid = (v) => {
  if (!v) throw Error("Invalid or incompatible backup. No changes were made.");
};
const number = (x) => typeof x === "number" && Number.isFinite(x) && x >= 0;
function validate(d) {
  valid(
    d.version === 1 &&
      Array.isArray(d.history) &&
      Array.isArray(d.plans) &&
      Array.isArray(d.custom) &&
      Array.isArray(d.logs),
  );
  valid(
    ["kg", "lb"].includes(d.unit) &&
      number(d.rest) &&
      number(d.step) &&
      d.step > 0 &&
      number(d.bar) &&
      Array.isArray(d.pinned) &&
      d.pinned.every((n) => typeof n === "string") &&
      d.schedule &&
      d.unlocks,
  );
  for (const x of d.custom)
    valid(
      typeof x.name === "string" &&
        typeof x.group === "string" &&
        typeof x.equipment === "string",
    );
  for (const l of d.logs)
    valid(
      /^\d{4}-\d\d-\d\d$/.test(l.day) &&
        number(l.w || 0) &&
        number(l.steps || 0),
    );
  for (const w of [...d.plans, ...d.history, ...(d.active ? [d.active] : [])]) {
    valid(
      typeof w.name === "string" &&
        typeof w.id === "string" &&
        Array.isArray(w.ex),
    );
    for (const x of w.ex) {
      valid(typeof x.name === "string" && Array.isArray(x.sets));
      for (const s of x.sets)
        valid(
          number(s.w) &&
            number(s.r) &&
            number(s.t) &&
            (!s.rpe || (number(s.rpe) && s.rpe <= 10)) &&
            (!s.pr || Array.isArray(s.pr)),
        );
    }
  }
  for (const w of d.history) valid(number(w.start) && number(w.end));
  if (d.active) valid(number(d.active.start));
  d.history.sort((a, b) => b.end - a.end);
  return d;
}
function parsePlans(row) {
  const plans = (row.setPlanSpec || "")
    .split(";")
    .filter(Boolean)
    .map((p) => {
      const [r, w, t] = p.split(":");
      return set(+w, +r, { w: 1, b: 4, t: 2 }[t] || 0);
    });
  return plans.length
    ? plans
    : Array.from({ length: Math.min(100, row.defaultSets || 3) }, () =>
        set(row.defaultWeightKg, row.defaultReps),
      );
}
export function restore(raw) {
  if (raw.version === 1) return validate({ ...raw, notify: false });
  valid(
    raw.schema >= 10 &&
      Array.isArray(raw.workouts) &&
      Array.isArray(raw.exercise_sets) &&
      Array.isArray(raw.workout_templates),
  );
  const d = initial([]),
    equipment = raw.equipment?.[0];
  if (equipment) {
    d.bar = equipment.barKg;
    d.step = equipment.incrementKg;
    d.formula = equipment.formula;
  }
  const tid = (n) => "android-" + n;
  d.custom = (raw.exercise_catalog || [])
    .filter((x) => x.isCustom)
    .map((x) => ({
      name: x.name,
      compound: !!x.isCompound,
      group: x.muscleGroup,
      equipment: x.equipment,
      primary: x.primaryMuscle,
      secondary: x.secondaryMuscles,
      instructions: x.instructions,
    }));
  d.plans = raw.workout_templates.map((t) => ({
    name: t.title,
    id: tid(t.id),
    folder: t.folderName || "My plans",
    ex: raw.template_exercises
      .filter((x) => x.templateId === t.id)
      .sort((a, b) => a.orderIndex - b.orderIndex)
      .map((x) => ({
        name: x.exerciseName,
        notes: x.notes,
        sets: parsePlans(x),
      })),
  }));
  const rows = new Map();
  for (const s of raw.exercise_sets) {
    if (!rows.has(s.workoutId)) rows.set(s.workoutId, []);
    rows.get(s.workoutId).push(s);
  }
  for (const w of raw.workouts) {
    const work = {
      name: w.name,
      id: id(),
      start: w.startedAtEpochMs,
      end: w.finishedAtEpochMs,
      source: w.sourceTemplateId ? tid(w.sourceTemplateId) : null,
      ex: [],
      notes: w.notes,
    };
    let last;
    for (const s of (rows.get(w.id) || []).sort(
      (a, b) => a.exerciseOrder - b.exerciseOrder || a.setNumber - b.setNumber,
    )) {
      if (work.end && !s.isCompleted) continue;
      const k = s.exerciseOrder + "-" + s.exerciseName;
      if (k !== last) {
        work.ex.push({
          name: s.exerciseName,
          notes: s.notes,
          link: s.supersetGroupId,
          sets: [],
        });
        last = k;
      }
      work.ex
        .at(-1)
        .sets.push({
          ...set(s.weightKg, s.reps, s.tags || 0),
          rpe: s.rpe,
          done: !!s.isCompleted,
          pr: ["1RM", s.reps + "RM", "Volume"].filter(
            (_, i) => s.prMask & (1 << i),
          ),
        });
    }
    if (work.end) d.history.push(work);
    else {
      if (w.restEndsAt > Date.now()) work.until = w.restEndsAt;
      d.active = work;
    }
  }
  for (const s of raw.scheduled_workouts || [])
    d.schedule[s.dateIso] = tid(s.templateId);
  const checks = new Map();
  for (const l of [
    ...(raw.body_measurements || []),
    ...(raw.weight_logs || []),
  ].sort((a, b) => a.recordedAtEpochMs - b.recordedAtEpochMs)) {
    const k = day(l.recordedAtEpochMs);
    checks.set(k, {
      ...checks.get(k),
      day: k,
      w: l.weightKg,
      ...(l.heightCm
        ? { height: l.heightCm, waist: l.waistCm, bf: l.estimatedBodyFatPct }
        : {}),
    });
  }
  d.logs = [...checks.values()].reverse();
  validate(d);
  unlock(d, profile(d.history, d.formula));
  return d;
}
export function csv(history) {
  const field = (s) =>
    '"' +
    String(s ?? "")
      .replace(/^[=+@-]/, "'$&")
      .replaceAll('"', '""') +
    '"';
  const rows = history.flatMap((w) =>
    w.ex.flatMap((x) =>
      x.sets
        .filter((s) => s.done)
        .map((s, i) => [
          day(w.start),
          w.name,
          x.name,
          i + 1,
          s.w,
          s.r,
          s.rpe,
          s.t,
          x.notes,
        ]),
    ),
  );
  return [
    [
      "Date",
      "Workout",
      "Exercise",
      "Set",
      "kg",
      "Reps",
      "RPE",
      "Tag mask",
      "Notes",
    ],
    ...rows,
  ]
    .map((r) => r.map(field).join(","))
    .join("\r\n");
}
