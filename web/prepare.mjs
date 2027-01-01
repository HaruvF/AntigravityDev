import fs from "node:fs";
const root = "../app/src/main/";
const load = (f) => JSON.parse(fs.readFileSync(f));
const cues = load("src/cues.json"),
  forms = load(root + "assets/forms.json");
const catalog = load(root + "assets/exercises_db.json").map(
  ({
    name,
    equipment,
    isCompound,
    met,
    muscleGroup,
    primaryMuscle,
    secondaryMuscles,
  }) => {
    if (!cues[name]) throw Error("Missing cues for " + name);
    return {
      name,
      equipment,
      compound: isCompound,
      met,
      group: muscleGroup,
      primary: primaryMuscle,
      secondary: secondaryMuscles,
      gif: forms[name.toLowerCase()],
    };
  },
);
for (const [name, equipment, group, primary] of [
  ["Long Pause Bench Press", "barbell", "CHEST", "Chest"],
  ["Single-Arm Cable Overhead Extension", "cable", "ARMS", "Triceps"],
  ["Dumbbell Romanian Deadlift", "dumbbell", "LEGS", "Hamstrings"],
])
  if (!catalog.some((x) => x.name === name))
    catalog.push({
      name,
      equipment,
      group,
      primary,
      secondary: "",
      compound: group !== "ARMS",
    });
fs.writeFileSync("src/catalog.json", JSON.stringify(catalog));
fs.cpSync(root + "assets/forms", "public/forms", { recursive: true });
fs.copyFileSync(root + "res/mipmap-xxxhdpi/ic_launcher.png", "public/icon.png");
const repo = fs.readFileSync(
  root + "java/com/antigravity/ironlog/data/WorkoutRepository.kt",
  "utf8",
);
const plans = [
  ...repo.matchAll(
    /PresetTemplateSpec\(\s*title = "([^"]+)",\s*subtitle = ".*?",\s*folder = "([^"]+)",\s*exercises = listOf\(([\s\S]*?)\n\s*\)\s*\)/g,
  ),
].map(([, name, folder, block], id) => ({
  id: "preset" + id,
  name,
  folder,
  ex: [
    ...block.matchAll(
      /TemplateExerciseDraft\("([^"]+)", MuscleGroup\.\w+, (\d+), (\d+), ([\d.]+)\)/g,
    ),
  ].map(([, name, n, r, w]) => ({
    name,
    sets: Array.from({ length: +n }, () => ({ w: +w, r: +r, t: 0 })),
  })),
}));
if (plans.length !== 11 || plans.some((p) => !p.ex.length))
  throw Error("Check Android template format");
fs.writeFileSync("src/presets.json", JSON.stringify(plans));

const anatomy = fs.readFileSync(
  root + "java/com/antigravity/ironlog/ui/components/ExerciseAnatomy.kt",
  "utf8",
);
const [common, front, back] = anatomy
  .split(/private val (?:common|front|back) =/)
  .slice(1)
  .map((block) =>
    Array.from(block.matchAll(/region\("([^"]*)", "([^"]+)"\)/g), (m) =>
      m.slice(1),
    ),
  );
fs.writeFileSync(
  "src/figures.json",
  JSON.stringify([
    [...common, ...front],
    [...common, ...back],
  ]),
);

for (const variant of ["cyberpunk", "metal", "pastel"])
  fs.copyFileSync(
    root + "res/drawable-nodpi/rpe11_logo_" + variant + ".webp",
    "public/" + variant + ".webp",
  );
const engine = fs.readFileSync(
  root + "java/com/antigravity/ironlog/util/AchievementsEngine.kt",
  "utf8",
);
const milestones = [];
for (const [, id, title, lift, target, tier] of engine.matchAll(
  /LiftTrophy\("([^"]+)", "([^"]+)", "([^"]+)", \w+, ([\d.]+), TrophyTier\.(\w+)\)/g,
))
  milestones.push({ id, title, lift, target: +target, tier });
for (const [, id, title, target, tier] of engine.matchAll(
  /Triple\("((?:steps|wlog|cnt|vol)_[^"]+)", "([^"]+)", ([\d._]+) to TrophyTier\.(\w+)\)/g,
))
  milestones.push({ id, title, target: +target.replaceAll("_", ""), tier });
if (milestones.length !== 31) throw Error("Check Android achievements");
fs.writeFileSync("src/milestones.json", JSON.stringify(milestones));

fs.mkdirSync("public/sound", { recursive: true });
for (const f of fs.readdirSync(root + "res/raw"))
  if (/^sfx_(cyber|metal|pastel)_.*\.wav$/.test(f))
    fs.copyFileSync(root + "res/raw/" + f, "public/sound/" + f);

fs.copyFileSync(
  root + "res/raw/sfx_boxing_bell.wav",
  "public/sound/sfx_boxing_bell.wav",
);

// Use the same versioned prescriptions, exercise identities and workbook layouts as Android.
const blocks = root + "assets/blocks/";
const modes = ["powerlifting", "powerbuilding", "bodybuilding"];
const tables = (suffix) =>
  Object.fromEntries(modes.map((m) => [m, load(blocks + m + suffix)]));
fs.writeFileSync(
  "src/programs.json",
  JSON.stringify({
    programs: tables(".json"),
    names: load(blocks + "names.map"),
    layouts: tables(".layout"),
  }),
);

const domain = fs.readFileSync(
  root + "java/com/antigravity/ironlog/data/model/DomainModels.kt",
  "utf8",
);
const options = Object.fromEntries(
  [
    ...domain.matchAll(
      /key = "([^"]+)",\s+label = "([^"]+)",\s+stamp = "([^"]+)"/g,
    ),
  ].map(([, k, label, stamp]) => [k, { label, stamp }]),
);
const sound = fs.readFileSync(
  root + "java/com/antigravity/ironlog/util/ThemeSoundEngine.kt",
  "utf8",
);
const tones = Object.fromEntries(
  [...sound.matchAll(/\("([^"]+)", "([^"]+)", R.raw.(sfx_\w+)\)/g)].map(
    ([, k, label, file]) => [k, { label, file }],
  ),
);
for (const { file } of Object.values(tones))
  fs.copyFileSync(
    root + "res/raw/" + file + ".wav",
    "public/sound/" + file + ".wav",
  );
for (const file of ["anime_cheer", "skull_hellfire_cutout"])
  fs.copyFileSync(
    root + "res/drawable-nodpi/rpe11_" + file + ".webp",
    "public/" + file + ".webp",
  );
const packs = {};
for (const [, key, group] of repo.matchAll(
  /SampleWorkoutPack\.(\w+) -> listOf\(([\s\S]*?)(?=SampleWorkoutPack\.|for \(\(meta, entries)/g,
)) {
  packs[key] = [
    ...group.matchAll(
      /Triple\((\d+)L, "([^"]+)", (\d+)L\) to listOf\(([\s\S]+?)(?=Triple\(\d+L|$)/g,
    ),
  ].map(([, days, name, minutes, rows]) => ({
    name,
    days: +days,
    minutes: +minutes,
    ex: [
      ...rows.matchAll(
        /Triple\("([^"]+)", MuscleGroup\.(\w+), listOf\(([^)]+)\)/g,
      ),
    ].map(([, name, group, list]) => ({
      name,
      group,
      sets: [...list.matchAll(/([\d.]+) to (\d+)/g)].map(([, w, r]) => ({
        w: +w,
        r: +r,
        t: 0,
        done: true,
      })),
    })),
  }));
}
if (
  Object.keys(options).length !== 10 ||
  Object.keys(tones).length !== 8 ||
  Object.keys(packs).length !== 5 ||
  Object.values(packs).some((g) => !g.length || g.some((x) => !x.ex.length))
)
  throw Error("Check native settings");
fs.writeFileSync("src/effects.json", JSON.stringify({ options, tones, packs }));
