import { readFileSync } from "node:fs";
import { classify, recommended } from "../src/taxonomy.js";
const db = JSON.parse(
  readFileSync(
    new URL("../../app/src/main/assets/exercises_db.json", import.meta.url),
  ),
).map((x) => ({ ...x, group: x.muscleGroup }));
const unknown = db.filter((x) => !classify(x).movement);
console.log(
  "# Exercise classification\n\n" +
    (db.length - unknown.length) +
    " of " +
    db.length +
    " classified. " +
    unknown.length +
    " ambiguous or outside the supported movement families.\n\n## Example suggestions without user history\n",
);
for (const name of [
  "Barbell Bench Press - Medium Grip",
  "Barbell Squat",
  "Front Squat",
  "Conventional Deadlift",
  "Romanian Deadlift",
  "Bent Over Barbell Row",
  "Wide-Grip Lat Pulldown",
  "Barbell Curl",
  "Triceps Pushdown",
  "Leg Press",
  "Side Lateral Raise",
]) {
  const x = db.find((y) => y.name === name) || { name };
  console.log(
    "- **" +
      name +
      "** — " +
      recommended(db, x, new Set())
        .map((y) => y.name)
        .join(", "),
  );
}
console.log(
  "\n## Unclassified or ambiguous\n\n" + unknown.map((x) => x.name).join(" · "),
);
