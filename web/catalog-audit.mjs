import fs from "node:fs";
import { trophies } from "./src/core.js";
const read = (p) =>
  fs.readFileSync(new URL("../" + p, import.meta.url), "utf8");
const native = read(
  "app/src/main/java/com/antigravity/ironlog/util/AchievementsEngine.kt",
);
const milestones = JSON.parse(read("web/src/milestones.json"));
const themes = ["cyberpunk", "pastel-pop", "forge", "abyssal-metal"];
const symbols =
  "single disc|riveted bench|century crest|skull under loaded bar|squat silhouette|steel knee sleeves|three discs|atlas with rack|chalked hand|three red discs|four black discs|mountain pull|arrow above head|overhead disc|storm hammer|winged shoe|double tread|road switchback|city skyline|dial scale|balanced beam|engraved logbook|scale with wreath|ten notches|half wheel|centurion helmet|veteran skull|anvil|quarter gear|split boulder|lightning barbell|checked calendar|twin links|calendar gear|discipline flame|compass|pulse line|guiding star|summit flag|twelve point crown".split(
    "|",
  );
const entries = trophies.map(([idTitle, webDescription, tier, , id], i) => {
  if (!native.includes('"' + id + '"')) throw Error(id);
  const kind = id.split("_")[0],
    spec = milestones.find((x) => x.id === id),
    weekly = id === "wk_this_week",
    meta = kind === "rpe11";
  const n =
    spec?.target ??
    (meta ? 12 : weekly ? "weeklyGoal" : Number(id.match(/\d+/)[0]));
  const title =
    kind === "phase"
      ? native
          .split('Triple("' + id + '", "')[1]
          .split('"')[0]
          .replace("$phaseWord", "{Cut|Bulk|Maintenance}")
      : idTitle;
  const category = spec?.lift
    ? "Strength"
    : kind === "wk"
      ? "Weekly Goal"
      : ["cnt", "vol", "rpe11"].includes(kind)
        ? "Volume & Sessions"
        : "Steps & Cut/Bulk";
  const description = spec?.lift
    ? "Hit " + n + " kg on " + spec.lift + "."
    : {
        wk: weekly
          ? "Hit your target of {goal} workouts this week."
          : "Hit {goal}+ workouts/week for " + n + " straight weeks.",
        phase:
          "Stay on track with your {phase} weight goal for " + n + " week(s).",
        steps:
          "Hit " + Number(n).toLocaleString("en") + " steps in a single day.",
        cnt: "Complete " + n + " total workouts.",
        vol: "Move " + n / 1000 + "k kg total cumulative iron.",
        wlog: "Report your daily or weekly weight " + n + " times.",
        rpe11: "Unlock at least 12 trophies across RPE 11.",
      }[kind];
  const metric = spec?.lift
    ? "Best completed non-warmup " +
      spec.lift +
      " in kg with positive reps. " +
      {
        bench: "Bench press excluding dumbbells.",
        squat: "Squat excluding goblet, dumbbell, Bulgarian and split.",
        deadlift: "Deadlift excluding dumbbell and Romanian.",
        ohp: "Overhead or military press excluding dumbbells.",
      }[kind]
    : {
        cnt: "Completed sessions",
        vol: "Sum of working kg × reps",
        steps: "Daily steps (Android today, web maximum logged day)",
        wk: weekly
          ? "Sessions since local Monday"
          : "Consecutive Monday weeks meeting current goal ending this or last week",
        wlog: "Weight entries",
        phase:
          "Consecutive weekly mean changes matching current phase (cut ≤ −0.1 kg, bulk ≥ +0.1 kg, maintenance within 1 kg). Single week fallback requires five days between logs.",
        rpe11: "Unique other trophies earned",
      }[kind];
  const variants = themes.filter(theme => fs.existsSync(
    new URL(`../app/src/main/assets/achievements/${theme}/${id}.png`, import.meta.url)
  ));
  return {
    id,
    title,
    webTitle: idTitle,
    description,
    webDescription,
    tier,
    category,
    threshold: n,
    ...(weekly && { range: [1, 7] }),
    metric,
    requirement: description,
    progress: "clamp(metric / threshold, 0, 1)",
    unlock: "metric >= threshold or previously awarded",
    series: meta ? null : kind,
    functional: true,
    artwork: variants.length ? "Custom shield" : "Tier medal fallback",
    themedArtwork: variants,
    symbol: symbols[i],
  };
});
if (
  new Set(entries.map((e) => e.id)).size !== 40 ||
  entries.some((e) => !e.symbol)
)
  throw Error("Review catalog");
const report =
  `# RPE 11 achievement catalog

Source audit of revision 40b6f5d, including the Phase 5 fixes below. The Android AchievementsEngine builds 39 base awards and one collection award. Web core.js adds weekly, phase and collection definitions to the 31 generated milestones. All 40 IDs and tiers agree. No secret, duplicate or unreachable definition was found. All entries have working evaluation paths. The overhead series skips Silver by design of the source. Thresholds overlap intentionally within a series. Phase titles change with the selected phase while IDs and earned dates remain shared. Weight descriptions use kg here and localize in Android.

Progress is the metric divided by the threshold and clamped to 0–100%. Meeting or exceeding the threshold unlocks permanently. Weekly goal ranges from 1 to 7. An earned badge stays earned when current progress falls. Android uses cleaned sessions and a persisted ID/date set. Web retains its legacy title/date map. Counts can differ because day logs, imported data, exercise aliases and outlier handling differ. Steps need synced or manually logged evidence. No step history is inferred.

## Integrity findings

- Phase streaks bridged missing weeks on both platforms. Web counted last week for Weekly Protocol I. Both corrected for new evaluations.
- Android collection progress could count itself or obsolete IDs. Web used title keys and could miss imports and edits until another unlock event. Preserve existing timestamps and backfill eligible awards without replaying notifications.
- Android rounded volume labels to thousands, sometimes suggesting completion early. Do not use labels to evaluate eligibility.
- Strength matching was broader on Android, especially machines and variations. The requirements do not mandate competition technique. Exercise renames or imports can change eligibility. Historical grants stay intact. Duplicate imported sessions with different identities may inflate totals.
- See ARTWORK_COVERAGE.md for current theme coverage. Symbols below are design suggestions only.

` +
  entries
    .map(
      (e) => `## ${e.title} — ${e.tier}

- ID \`${e.id}\` · ${e.category} · Series ${e.series ?? "none"} · Functional
- ${e.description} Web label “${e.webTitle}” · ${e.webDescription}
- ${e.metric} · Threshold ${e.threshold} · ${e.progress} · ${e.unlock}
- ${e.artwork} · ${e.themedArtwork.length}/4 dedicated variants · Suggested symbol — ${e.symbol}
`,
    )
    .join("\n");
for (const [ext, data] of [
  ["md", report],
  ["json", JSON.stringify(entries, null, 2) + "\n"],
])
  fs.writeFileSync(
    new URL("../ACHIEVEMENT_CATALOG." + ext, import.meta.url),
    data,
  );
