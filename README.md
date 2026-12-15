# RPE 11 — Native Android Training & Bio-Metrics App

Native Android strength, workout, and bio-metrics tracker built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Room**, **DataStore**, and **Android Health Connect**.

## Features

- **Custom UI Colorways & Hideable Sidebar**: 6 selectable colorways (**Crimson Red**, **Cyber Cyan**, **Toxic Green**, **Royal Purple**, **Solar Gold**, **Cyber Light**) with a slide-out modal drawer opened via a compact top-left button.
- **Profile Tab**: Displays your RPE 11 athlete badge, Trophy Case counts, current Weight / Height / BF Estimate, customizable **Top 3 Highest-Weight Lifts** (default Bench / Squat / Deadlift), and **3 Featured Trophies**.
- **Workout Templates & Aggressive Overload Coach**: Built-in and user-created custom workout templates, live session logger with circular rest timer, **887+ exercises** with form cues and MET values (with online refresh + custom exercise creation), and aggressive next-session load/rep/set directives.
- **History / Charts & CSV Import**: Weekly volume bar chart, muscle group balance, PR leaderboard (**Wathan** 1RM for powerlifting/compound lifts, **Epley** default), sequential `>100 kg` outlier jump filtering, searchable history, and **CSV Import** / JSON backup.
- **Body Overview**: Da Vinci / Vitruvian-style Front & Back interactive weekly muscle heatmap (including Abs & Core credit from heavy compounds and tap-on-muscle exercise suggestions), Daily/Weekly Weight check-ins, **BF Estimate** (average of 2023 Army & Classic Navy equations), **Health Connect** steps sync (with Samsung Health raw record deduplication), and Daily Maintenance + selectable Cut/Bulk calorie targets.
- **Exercises Library**: Searchable 887-exercise directory with primary/secondary muscles, step-by-step form cues, and compound (`3–8 reps`) vs isolation (`8–12 / 10–15 reps`) load guidance.
- **Achievements (PlayStation Trophy Tiers)**: Bronze, Silver, Gold, and Platinum trophies for configurable weekly workout goals, 10k+ daily steps, weight logging, Cut/Bulk goal streaks, strength milestones, and total iron volume.

## Build & Test

```bash
./gradlew testDebugUnitTest
./gradlew assembleRelease
```

### Signing Android updates

Install the original RPE 11 keystore privately at `~/.android/rpe11.keystore`. Both normal build types check the certificate against v2.4.0 before packaging. Keep a separate encrypted backup. For development without this key, run `./gradlew -PsideBySide assembleDebug` to install a separate preview app with its own storage.

### Exercise demonstrations

The 861 offline GIFs pair start and finish photos from [Free Exercise DB](https://github.com/yuhonas/free-exercise-db/tree/1970b4a8326c2e2f65d289aca7f9b7420fddf48e) (Unlicense). To regenerate them on macOS, run `swift tools/forms.swift /path/to/free-exercise-db` from the project root using that revision. The generator matches catalog names exactly and skips missing, duplicate and incompatible image pairs. The app also recognizes three common aliases for Arnold dumbbell press, leg extensions and wide-grip lat pulldown. Exercises without a match retain their written cues.
