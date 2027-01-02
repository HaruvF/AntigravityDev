import { validateBlock } from "./blocks.js";
import { validateSource } from "./blockFiles.js";
import {
  initial,
  completed,
  set,
  day,
  id,
  refreshRecords,
  unlock,
  trophies,
  profile,
} from "./core.js";
const valid = (v) => {
  if (!v) throw Error("Invalid or incompatible backup. No changes were made.");
};
const number = (x) => typeof x === "number" && Number.isFinite(x) && x >= 0;
function validate(d) {
  if (d.blocks != null) {
    valid(
      Array.isArray(d.blocks) &&
        new Set(d.blocks.map((b) => b.id)).size === d.blocks.length &&
        d.blocks.filter((b) => ["active", "paused"].includes(b.status))
          .length <= 1,
    );
    for (const b of d.blocks) {
      validateSource(b.source);
      validateBlock(b);
    }
  }

  if (d.plates != null)
    valid(
      typeof d.plates === "string" &&
        d.plates.split(",").length <= 30 &&
        d.plates.split(",").every((raw) => {
          const [kg, n, ...rest] = raw.split(":").map(Number);
          return (
            !rest.length &&
            kg >= 0.001 &&
            kg <= 500 &&
            Number.isInteger(n) &&
            n >= 2 &&
            n <= 100
          );
        }),
    );
  for (const data of [d.warm, d.cues, d.nextNotes])
    if (data != null)
      valid(
        typeof data === "object" &&
          !Array.isArray(data) &&
          Object.values(data).every((s) => typeof s === "string"),
      );
  if (d.photo)
    valid(
      typeof d.photo === "string" &&
        /^data:image\/(jpeg|png|webp);base64,/i.test(d.photo),
    );
  if (d.rotation) {
    const r = d.rotation,
      date = (k) =>
        typeof k === "string" &&
        /^\d{4}-\d\d-\d\d$/.test(k) &&
        Number.isFinite(Date.parse(k)) &&
        new Date(k).toISOString().slice(0, 10) === k;
    valid(
      Array.isArray(r.skip) && r.skip.every(date) && Array.isArray(r.rules),
    );
    r.rules.forEach((c, i) =>
      valid(
        date(c.from) &&
          (!i || c.from > r.rules[i - 1].from) &&
          Array.isArray(c.days) &&
          c.days.every(
            (id) =>
              id === null || typeof id === "string" || Number.isSafeInteger(id),
          ) &&
          Number.isInteger(c.pos) &&
          c.pos >= 0 &&
          c.pos < Math.max(1, c.days.length) &&
          typeof c.repeat === "boolean" &&
          typeof c.paused === "boolean" &&
          Array.isArray(c.holds) &&
          c.holds.every((k) => date(k) && k >= c.from) &&
          new Set(c.holds).size === c.holds.length,
      ),
    );
  }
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
  for (const list of [
    d.plans,
    [...d.history, ...(d.active ? [d.active] : [])],
  ]) {
    valid(
      list.every((w) => w.id?.trim()) &&
        new Set(list.map((w) => w.id)).size === list.length,
    );
  }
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
    valid(w.resumeRows == null || Array.isArray(w.resumeRows));
    for (const x of [...w.ex, ...(w.resumeRows || [])]) {
      valid(typeof x.name === "string" && Array.isArray(x.sets));
      for (const s of x.sets) {
        if (s.durationSeconds != null && s.duration == null)
          s.duration = s.durationSeconds;
        valid(number(s.duration ?? 0));
        valid(
          number(s.w) &&
            number(s.r) &&
            number(s.t) &&
            (!s.rpe || (number(s.rpe) && s.rpe <= 10)) &&
            (!s.pr || Array.isArray(s.pr)),
        );
      }
    }
  }
  for (const w of d.history) valid(number(w.start) && number(w.end));
  if (d.active) valid(number(d.active.start));
  d.history.sort((a, b) => b.end - a.end);
  refreshRecords(d);
  return d;
}
function parsePlans(row) {
  const plans = (row.setPlanSpec || "")
    .split(";")
    .filter(Boolean)
    .map((p) => {
      const [r, w, t] = p.split(":");
      return set(
        +w,
        +r,
        { w: 1, b: 4, t: 2, d: 68 }[t] ||
          (t?.startsWith("v") ? Number(t.slice(1)) & 95 : 0),
      );
    });
  return plans.length
    ? plans
    : Array.from({ length: Math.min(100, row.defaultSets || 3) }, () =>
        set(row.defaultWeightKg, row.defaultReps),
      );
}
export function backup(data) {
  // Browser permissions are local. Keep all portable state, including unsaved active work.
  const { notify, ...state } = data;
  return JSON.stringify({ ...state, archiveVersion: 2 });
}
export function restore(raw) {
  valid(raw.archiveVersion === undefined || raw.archiveVersion === 2);
  if (raw.version === 1) return validate({ ...raw, notify: false });
  valid(
    raw.schema >= 10 &&
      raw.schema <= 16 &&
      Array.isArray(raw.workouts) &&
      Array.isArray(raw.exercise_sets) &&
      Array.isArray(raw.workout_templates),
  );
  const d = initial([]),
    equipment = raw.equipment?.[0];
  if (raw.archiveVersion === 2) {
    valid(
      raw.personal?.preferences &&
        Array.isArray(raw.scheduled_workouts) &&
        Array.isArray(raw.body_measurements) &&
        Array.isArray(raw.weight_logs) &&
        Array.isArray(raw.exercise_catalog) &&
        Array.isArray(raw.equipment) &&
        Array.isArray(raw.template_exercises),
    );
  }
  const workouts = new Set(raw.workouts.map((w) => w.id));
  const templates = new Set(raw.workout_templates.map((p) => p.id));
  valid(
    [raw.exercise_sets, raw.template_exercises || []].every((rows) => {
      const ids = rows.filter((x) => x.id != null).map((x) => x.id);
      return ids.length === new Set(ids).size;
    }) &&
      workouts.size === raw.workouts.length &&
      templates.size === raw.workout_templates.length &&
      raw.exercise_sets.every((s) => workouts.has(s.workoutId)) &&
      (raw.template_exercises || []).every((x) => templates.has(x.templateId)),
  );
  // Keep Android-only records intact when exporting a converted web backup.
  d.android = {
    personal: raw.personal,
    equipment,
    bodyMeasurements: raw.body_measurements,
    weightLogs: raw.weight_logs,
  };
  if (raw.schema === 16) {
    valid(Array.isArray(raw.training_blocks));
    d.blocks = raw.training_blocks.map((row) => {
      const b = JSON.parse(row.payload);
      b.status ??= "active";
      valid(b.id === row.id && b.status === row.status);
      return b;
    });
  }
  const prefs = raw.personal?.preferences || {};
  d.theme =
    {
      CYBERPUNK: "Cyberpunk",
      PASTEL_POP: "Pastel Pop",
      FORGE: "Forge",
      ABYSSAL_METAL: "Abyssal Metal",
    }[prefs.theme_mode] || d.theme;
  d.exerciseRest = Object.fromEntries(
    (prefs.exercise_rest_seconds || "")
      .split("|")
      .filter(Boolean)
      .map((v) => {
        const i = v.lastIndexOf("=");
        return [v.slice(0, i), Number(v.slice(i + 1))];
      })
      .filter(([, n]) => n >= 5 && n <= 600),
  );

  d.folders = prefs.template_folders?.split("|").filter(Boolean) || [];
  d.tone = prefs.rest_sound || "bell";
  d.customDelta = prefs.use_custom_calorie_delta
    ? prefs.custom_calorie_delta
    : undefined;
  d.frequency = prefs.coach_suggestion_frequency;
  d.animations = prefs.completion_animations_enabled;
  d.animationMode = prefs.completion_animation_mode;
  d.styles = prefs.selected_completion_animations?.split("|") || [];
  d.weeklyDay = prefs.weekly_summary_day || 0;
  d.recordsWindow = prefs.pr_time_range === "LAST_YEAR" ? 365 : 0;
  d.aliases = JSON.parse(raw.personal?.training_views?.aliases || "{}");
  d.name = prefs.athlete_name ?? d.name;
  d.titleId = raw.personal?.training_views?.title;
  if (raw.personal?.photo)
    d.photo = "data:image/jpeg;base64," + raw.personal.photo;
  for (const row of prefs.earned_trophies_v1 || []) {
    const [id, stamp] = row.split(":");
    const item = trophies.find((t) => t[4] === id);
    if (item) d.unlocks[item[0]] = Number(stamp) || true;
  }
  d.medals = (prefs.profile_pinned_achievements || "")
    .split("|")
    .map((id) => trophies.find((t) => t[4] === id)?.[0])
    .filter(Boolean);
  d.pinned = prefs.profile_pinned_lifts?.split("|") ?? d.pinned;
  d.goal = prefs.weekly_workout_goal ?? d.goal;
  d.rest =
    prefs.auto_start_rest_timer === false
      ? 0
      : (prefs.default_rest_seconds ?? d.rest);
  d.sound = prefs.sound_effects_enabled ?? d.sound;
  d.suggestions = prefs.coach_suggestions_enabled ?? true;
  d.unit = prefs.weight_unit === "LB" ? "lb" : "kg";
  d.phase =
    {
      AGGRESSIVE_CUT: "Hard Cut",
      CUT: "Cut",
      MAINTENANCE: "Maintain",
      LEAN_BULK: "Lean Bulk",
      BULK: "Bulk",
    }[prefs.calorie_goal_mode] || "Maintain";
  if (equipment) {
    d.bar = equipment.barKg;
    d.step = equipment.incrementKg;
    d.formula = equipment.formula;
  }
  const tid = (n) => "android-" + n;
  const views = raw.personal?.training_views;
  if (["Light", "Standard", "Off"].includes(views?.haptics))
    d.haptics = views.haptics;
  if (views?.rotation) {
    d.rotation = JSON.parse(views.rotation);
    for (const c of d.rotation.rules)
      c.days = c.days.map((n) => (n === 0 ? null : tid(n)));
  }
  if (views)
    d.muscleTargets = Object.fromEntries(
      Object.entries(views)
        .filter(([k, v]) => k.startsWith("target.") && +v > 0)
        .map(([k, v]) => [k.slice(7), +v]),
    );
  if (views)
    d.cues = Object.fromEntries(
      Object.entries(views)
        .filter(([k]) => k.startsWith("cue."))
        .map(([k, v]) => [k.slice(4), v]),
    );
  d.nextNotes = Object.fromEntries(
    Object.entries(raw.personal?.next_workout_notes || {}).map(([k, v]) => [
      tid(k),
      v,
    ]),
  );
  if (views)
    d.warm = Object.fromEntries(
      Object.entries(views)
        .filter(([k]) => k.startsWith("warm."))
        .map(([k, v]) => [k.slice(5), v]),
    );
  if (views?.period) d.period = views.period;
  if (views?.metric)
    d.metric = views.metric === "Total" ? "total" : views.metric;
  d.custom = (raw.exercise_catalog || [])
    .filter((x) => x.isCustom)
    .map((x) => ({
      name: x.name,
      aliases: JSON.parse(views?.aliases || "{}")[x.name] || "",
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
        link: x.linkGroup,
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
      blockId: w.exchangeId?.startsWith("block:")
        ? w.exchangeId.split(":")[1]
        : undefined,
      id:
        w.exchangeId?.replace(
          /^calendar:(\d{4}-\d\d-\d\d):(\d+)$/,
          "calendar:$1:android-$2",
        ) || "android-" + w.id + "-" + w.startedAtEpochMs,
      start: w.startedAtEpochMs,
      end: w.finishedAtEpochMs,
      excludedMs: w.excludedMs || 0,
      source: w.sourceTemplateId ? tid(w.sourceTemplateId) : null,
      ex: [],
      notes: w.notes,
    };
    const plan = d.plans.find((p) => p.id === work.source)?.ex || [];
    let last;
    for (const s of (rows.get(w.id) || []).sort(
      (a, b) => a.exerciseOrder - b.exerciseOrder || a.setNumber - b.setNumber,
    )) {
      if (work.end && !s.isCompleted) {
        (work.skipped ??= []).push(s);
      }
      const k = s.exerciseOrder + "-" + s.exerciseName;
      if (k !== last) {
        work.ex.push({
          name: s.exerciseName,
          group: s.muscleGroup,
          notes: s.notes,
          link: s.supersetGroupId,
          programNotes:
            plan.find((x) => x.name === s.exerciseName)?.notes || "",
          ...(s.originalExercise
            ? {
                originalExercise: s.originalExercise,
                originalMuscle: s.originalMuscle,
              }
            : {}),
          sets: [],
        });
        last = k;
      }
      work.ex.at(-1).sets.push({
        ...set(s.weightKg, s.reps, s.tags || 0),
        rx: s.blockTarget ? JSON.parse(s.blockTarget) : undefined,
        rpe: s.rpe,
        targetReps: s.targetReps,
        manualTarget: s.manualTarget == null ? null : !!s.manualTarget,
        completedAt: s.completedAtEpochMs,
        duration: s.durationSeconds || 0,
        restOverride:
          raw.personal?.session_rest?.[w.id + ":" + s.id] || undefined,
        ...(s.intent ? { id: String(s.id), intent: JSON.parse(s.intent) } : {}),
        done: !!s.isCompleted,
        pr: ["e1RM", s.reps + "RM", "Volume"].filter(
          (_, i) => s.prMask & (1 << i),
        ),
      });
    }
    // A split substitute and retained completed rows represent one template slot.
    for (const x of work.ex) {
      if (!x.originalExercise) continue;
      const original = plan.find((e) => e.name === x.originalExercise);
      const owner = work.ex.find(
        (e) =>
          e.name === x.originalExercise ||
          e.originalExercise === x.originalExercise,
      );
      if (original) owner.original = structuredClone(original);
      x.splitPart = !original || owner !== x;
    }
    if (work.end) {
      if (work.skipped) {
        work.resumeRows = work.ex;
        work.ex = completed(work);
      }
      d.history.push(work);
    } else {
      valid(!d.active);
      work.restTotal = w.restTotal;
      if (w.restPaused > 0) work.pause = w.restPaused;
      if (w.restEndsAt > Date.now()) work.until = w.restEndsAt;
      d.active = work;
    }
  }
  for (const s of raw.scheduled_workouts || [])
    d.schedule[s.dateIso] = s.templateId === 0 ? "rest" : tid(s.templateId);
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
        ? {
            height: l.heightCm,
            waist: l.waistCm,
            neck: l.neckCm,
            hip: l.hipCm,
            bf: l.estimatedBodyFatPct,
          }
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
          s.targetReps,
          w.id,
          w.start,
          w.end,
          s.duration || 0,
          x.link,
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
      "target_reps",
      "session_id",
      "start_ms",
      "end_ms",
      "seconds",
      "superset",
    ],
    ...rows,
  ]
    .map((r) => r.map(field).join(","))
    .join("\r\n");
}
