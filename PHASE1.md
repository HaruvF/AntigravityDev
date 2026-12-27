# RPE 11 reliability changes

The starting point was e1dbdd2 on both main and its upstream. There were no intervening fixes. Web already edited weights individually and checked failure in part of its progression logic. Android already converted RIR to RPE in the set editor and omitted effort from ordinary template targets. Web already serialized much of its state, including folders.

## Sets and recommendations

Starting from history or accepting a reference supplies targets. Only current-session input supplies actual effort. A manual edit changes one row. Explicit multi-set operations such as applying a plan remain available. Replacements use the substitute's own completed history, with zero representing an unset load when no usable history exists.

Room schema 13 adds nullable targetReps. Existing rows keep null. A zero-rep attempt or fewer completed reps than a known target indicates a miss. A failure flag blocks automatic increases even when the rep target was met. RPE 10 alone does not indicate a miss. The original progression approaches remain platform-specific. The new guards use observed performance, with no retrospective inference about why a session changed.

## Shared calculation rules

The reference cases are in [strength.csv](app/src/test/resources/strength.csv). Android uses LiftingMath.estimate and web uses max in core.js. The base equations take external load w in kg and effective reps r.

| Selection | Equation |
| --- | --- |
| Epley | w × (1 + r / 30) |
| Brzycki | 36w / (37 − r) |
| Wathan | 100w / (48.8 + 53.8 exp(−0.075r)) |

Explicit choices cap reps at 16. Auto uses Wathan for the existing compound keyword list and Epley elsewhere. Above ten reps it uses min(16, 10 + 0.45 × (reps − 10)). Auto retains 80% of the positive difference between the equation and the actual load. This keeps the existing conservative Android behavior. These limits are modeling choices, especially for high reps.

A single starts at the actual load. The estimate for a submaximal single can be higher. A maximal single receives no uplift. Demonstrated loads always come from performed sets. A zero-rep attempt, warmup, nonfinite or nonpositive load, or assisted exercise produces no strength estimate. Unweighted bodyweight work has no external-load estimate. Weighted bodyweight work uses only added weight. Assistance is identified by name.

Convert RIR to 10 − RIR once. Explicit RPE takes precedence in CSV. Missing effort, RPE outside 5–10, explicit failure, and missed targets receive no reserve adjustment. Otherwise multiply the base by fraction(reps, 10) / fraction(reps, RPE), with reps capped at 16. Interpolate linearly at zero-based index i = reps − 1 + 10 − RPE in the following percentages.

    100 95.5 92.2 89.2 86.3 83.7 81.1 78.6 76.2 73.9 70.7 68

At i ≥ 11 the fraction is 0.68 × 42 / (31 + i). Completed repetitions can count even when the target was missed.

## Records and trends

Replay completed sets in chronological order per normalized exercise and paused/beltless combination. The first qualifying set establishes a baseline. A previous set with at least as many reps and at least as much weight suppresses badges. Otherwise compare estimated maximum and single-set tonnage independently and award rep records through 12 reps. The comparison tolerance is 0.0001. The existing typo guard excludes loads above 500 kg, weighted sets over 100 reps and jumps over 100 kg since the previous qualifying load. It can exclude legitimate large jumps. Chart periods never reset lifetime badges. Edits, imports and deletions can change derived badges. Original logged efforts remain intact.

The Android heatmap sums fractional contributions before display. DOTS and IPF GL use the latest positive finite measurement or weight log no later than the performance. A set timestamp outside its workout falls back to the workout start. For a composite estimate, average the three associated weights. Omit the score if any are missing. This is an estimate across training performances, not a competition result.

## Recovery

Use a full archive for recovery. CSV transfers workout data only. Restore replaces data after confirmation. Keep an independent copy before replacing local data. Version 2 Android JSON, rolling backups and SQLite include the Room records and portable personal data, including goals, notes, folders, preferences, earned trophies and the profile photo. Treat exported files as private. Device permissions, credentials and local reminder state are excluded. Schema 12 archives retain the current personal settings that older archives could not contain. Legacy workout-only JSON remains a separate import path.

Room changes roll back on restore errors. The app also attempts to restore previous preferences and photo on failure. These independent stores cannot guarantee atomicity across process termination. Web backups retain web state and omit browser permission state. Web can also import Android JSON and retain additional Android metadata. A web backup is not a native SQLite archive.

## Changed files

- [PHASE1.md](PHASE1.md)
- [app/build.gradle.kts](app/build.gradle.kts)
- [app/src/main/java/com/antigravity/ironlog/data/WorkoutRepository.kt](app/src/main/java/com/antigravity/ironlog/data/WorkoutRepository.kt)
- [app/src/main/java/com/antigravity/ironlog/data/backup/BackupManager.kt](app/src/main/java/com/antigravity/ironlog/data/backup/BackupManager.kt)
- [app/src/main/java/com/antigravity/ironlog/data/backup/CsvWorkoutImporter.kt](app/src/main/java/com/antigravity/ironlog/data/backup/CsvWorkoutImporter.kt)
- [app/src/main/java/com/antigravity/ironlog/data/backup/DatabaseArchive.kt](app/src/main/java/com/antigravity/ironlog/data/backup/DatabaseArchive.kt)
- [app/src/main/java/com/antigravity/ironlog/data/backup/PersonalArchive.kt](app/src/main/java/com/antigravity/ironlog/data/backup/PersonalArchive.kt)
- [app/src/main/java/com/antigravity/ironlog/data/local/Entities.kt](app/src/main/java/com/antigravity/ironlog/data/local/Entities.kt)
- [app/src/main/java/com/antigravity/ironlog/data/local/IronLogDatabase.kt](app/src/main/java/com/antigravity/ironlog/data/local/IronLogDatabase.kt)
- [app/src/main/java/com/antigravity/ironlog/data/local/WorkoutDao.kt](app/src/main/java/com/antigravity/ironlog/data/local/WorkoutDao.kt)
- [app/src/main/java/com/antigravity/ironlog/data/model/DomainModels.kt](app/src/main/java/com/antigravity/ironlog/data/model/DomainModels.kt)
- [app/src/main/java/com/antigravity/ironlog/data/preferences/UserPreferencesRepository.kt](app/src/main/java/com/antigravity/ironlog/data/preferences/UserPreferencesRepository.kt)
- [app/src/main/java/com/antigravity/ironlog/ui/IronLogApp.kt](app/src/main/java/com/antigravity/ironlog/ui/IronLogApp.kt)
- [app/src/main/java/com/antigravity/ironlog/ui/components/BodyHeatmapDiagram.kt](app/src/main/java/com/antigravity/ironlog/ui/components/BodyHeatmapDiagram.kt)
- [app/src/main/java/com/antigravity/ironlog/ui/screens/DatabaseTools.kt](app/src/main/java/com/antigravity/ironlog/ui/screens/DatabaseTools.kt)
- [app/src/main/java/com/antigravity/ironlog/ui/screens/HistoryChartsScreen.kt](app/src/main/java/com/antigravity/ironlog/ui/screens/HistoryChartsScreen.kt)
- [app/src/main/java/com/antigravity/ironlog/ui/screens/SettingsScreen.kt](app/src/main/java/com/antigravity/ironlog/ui/screens/SettingsScreen.kt)
- [app/src/main/java/com/antigravity/ironlog/ui/screens/StrengthCharts.kt](app/src/main/java/com/antigravity/ironlog/ui/screens/StrengthCharts.kt)
- [app/src/main/java/com/antigravity/ironlog/ui/screens/WorkoutScreen.kt](app/src/main/java/com/antigravity/ironlog/ui/screens/WorkoutScreen.kt)
- [app/src/main/java/com/antigravity/ironlog/util/CoachChatEngine.kt](app/src/main/java/com/antigravity/ironlog/util/CoachChatEngine.kt)
- [app/src/main/java/com/antigravity/ironlog/util/ExerciseGuidanceEngine.kt](app/src/main/java/com/antigravity/ironlog/util/ExerciseGuidanceEngine.kt)
- [app/src/main/java/com/antigravity/ironlog/util/LiftingMath.kt](app/src/main/java/com/antigravity/ironlog/util/LiftingMath.kt)
- [app/src/main/java/com/antigravity/ironlog/util/PrEvaluator.kt](app/src/main/java/com/antigravity/ironlog/util/PrEvaluator.kt)
- [app/src/main/java/com/antigravity/ironlog/util/ProgressiveOverloadEngine.kt](app/src/main/java/com/antigravity/ironlog/util/ProgressiveOverloadEngine.kt)
- [app/src/main/java/com/antigravity/ironlog/util/SessionRules.kt](app/src/main/java/com/antigravity/ironlog/util/SessionRules.kt)
- [app/src/main/java/com/antigravity/ironlog/util/StatsCalculator.kt](app/src/main/java/com/antigravity/ironlog/util/StatsCalculator.kt)
- [app/src/main/java/com/antigravity/ironlog/util/StrengthAnalytics.kt](app/src/main/java/com/antigravity/ironlog/util/StrengthAnalytics.kt)
- [app/src/main/java/com/antigravity/ironlog/util/WorkoutPlans.kt](app/src/main/java/com/antigravity/ironlog/util/WorkoutPlans.kt)
- [app/src/main/java/com/antigravity/ironlog/viewmodel/GymActions.kt](app/src/main/java/com/antigravity/ironlog/viewmodel/GymActions.kt)
- [app/src/main/java/com/antigravity/ironlog/viewmodel/IronLogViewModel.kt](app/src/main/java/com/antigravity/ironlog/viewmodel/IronLogViewModel.kt)
- [app/src/test/java/com/antigravity/ironlog/ArchiveRoundTripTest.kt](app/src/test/java/com/antigravity/ironlog/ArchiveRoundTripTest.kt)
- [app/src/test/java/com/antigravity/ironlog/BodyAndOverloadTest.kt](app/src/test/java/com/antigravity/ironlog/BodyAndOverloadTest.kt)
- [app/src/test/java/com/antigravity/ironlog/CalculationReliabilityTest.kt](app/src/test/java/com/antigravity/ironlog/CalculationReliabilityTest.kt)
- [app/src/test/java/com/antigravity/ironlog/SessionRulesTest.kt](app/src/test/java/com/antigravity/ironlog/SessionRulesTest.kt)
- [app/src/test/resources/strength.csv](app/src/test/resources/strength.csv)
- [web/src/App.vue](web/src/App.vue)
- [web/src/backup.js](web/src/backup.js)
- [web/src/core.js](web/src/core.js)
- [web/src/history.js](web/src/history.js)
- [web/src/native.js](web/src/native.js)
- [web/src/session.js](web/src/session.js)
- [web/tests/core.test.js](web/tests/core.test.js)
- [web/tests/reliability.test.js](web/tests/reliability.test.js)
- [web/tests/session.test.js](web/tests/session.test.js)
