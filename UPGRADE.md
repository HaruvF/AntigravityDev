# RPE 11 Android upgrade

The baseline is GitHub release v2.4.0, commit 9198ad1. The repository has one Android application module using Kotlin, Jetpack Compose, Room, DataStore and StateFlow. The Gradle build uses Java 17 and Android SDK 35. No new packages, Expo config plugins, prebuild steps or TypeScript checks apply to this native project.

## Installing a test build

Use `./gradlew -PsideBySide testDebugUnitTest assembleDebug` to build **RPE 11 Preview** with application ID `com.antigravity.ironlog.preview`. Its database is independent of the installed app. Regular builds retain the original app ID. An in-place update must be signed with the original certificate. Keep the existing installation and its data when testing the preview.

## Template and search changes

- `WorkoutPlans.kt`, `TemplateDefaultsHelper.kt`, `WorkoutRepository.kt`, `IronLogViewModel.kt`, `IronLogApp.kt` and `WorkoutScreen.kt` preserve each set, including fractional weights. A new exercise uses the most recent session containing completed working sets. Starting a saved plan uses its own targets. The update prompt follows the summary and only changes the source template on confirmation. Skipped targets remain in the plan. A temporary substitution keeps the original lift and targets when updating the source.
- `ExerciseDeduplicator.kt`, `ExerciseSearchEngine.kt`, `CatalogResults.kt`, `ExercisesScreen.kt`, `WorkoutScreen.kt`, `ProfileScreen.kt` and `HistoryChartsScreen.kt` move search work off the UI thread and reuse normalized catalog entries. A desktop comparison of 16 queries on all 941 bundled entries matched the v2.4.0 order.
- `Theme.kt`, `CyberComponents.kt`, `ForgedPlanCrest.kt` and `WorkoutCalendarCard.kt` add rounded heat-darkened surfaces, ash and a horned crest to Abyssal Metal.
- Room 9 → 10 adds `template_exercises.notes TEXT NOT NULL DEFAULT ''`. The editor and logger carry exercise notes through template updates.

## Phase 1 — Recovery and backups

- `Entities.kt`, `IronLogDatabase.kt`, `WorkoutDao.kt`, `DomainModels.kt`, `WorkoutRepository.kt`, `IronLogViewModel.kt` and `RestTimerController.kt` persist session changes and restore the active workout and timer from disk. Set RPE already existed as nullable REAL. RIR equals 10 minus RPE.
- Room 10 → 11 adds `exercise_sets.tags INTEGER NOT NULL DEFAULT 0`, nullable TEXT fields `supersetGroupId`, `originalExercise`, `originalMuscle` and nullable INTEGER fields `workouts.restEndsAt` and `restAnchor`. The INTEGER fields `restTotal` and `restPaused` default to zero and are non-null. The tag bits are warmup 1, top set 2, backoff 4, paused 8, beltless 16 and failure 32.
- The new `equipment` table has a single INTEGER primary key `id`, REAL fields `barKg` and `incrementKg`, TEXT fields `plates` and `formula`, and INTEGER fields `cycleLength`, `female` and `equipped`. All are non-null. Defaults before configuration are 20 kg, 2.5 kg, three template days, automatic formula and men's classic scoring. Plate counts include both sides.
- `DatabaseArchive.kt`, `BackupManager.kt`, `DatabaseTools.kt`, `SettingsScreen.kt`, `AndroidManifest.xml` and `share_paths.xml` implement exports, sharing and confirmed restore. JSON covers all nine application tables. The SQLite export reconstructs a standalone database from a consistent Room snapshot, including committed WAL changes. Restore validates the current schema and uses a transaction. Legacy workout-only JSON remains readable. DataStore preferences such as theme and sound are separate. The five newest automatic snapshots are stored in the app's private backups directory.
- Gradle unit tests and debug assembly passed with 42 tests. Coverage includes timer boundaries, per-set targets, template isolation and skipped warmups.

## Phase 2 — Workout controls

- `LiftingMath.kt`, `GymActions.kt`, `GymControls.kt`, `WorkoutScreen.kt`, `WorkoutSummaryDialogs.kt`, `IronLogApp.kt`, `IronLogViewModel.kt`, `WorkoutRepository.kt` and `WorkoutDao.kt` add ghost sets, nudges, RPE/RIR, plate loading, warmups, backoffs, swaps and superset rounds. The default effort estimate adjusts the selected formula by the ratio of the maximum-effort chart percentage to the logged effort percentage. The [RPE percentage chart](https://cdn.jtsstrength.com/wp-content/uploads/2018/12/15082921/AI-Powerlifting-Coaching-New-Client-Packet.pdf#page=5) is a training estimate.
- `RestActions.kt`, `RestTimerController.kt`, `WorkoutNotificationManager.kt` and the manifest add a private broadcast receiver, countdown, +30s and Skip. Notification permission must be granted on Android 13+. The app uses an inexact wakeup alarm and a wall-clock deadline. Android can delay the completion cue during idle periods.
- No migration. Gradle tests and assembly passed with 45 tests including uneven inventories, an empty bar, RPE interpolation, same-slot history and superset round completion.

## Phase 3 — Records and trends

- Room 11 → 12 adds non-null `exercise_sets.prMask INTEGER DEFAULT 0`, `prDelta REAL DEFAULT 0` and index `index_exercise_sets_exerciseName_isCompleted` on `(exerciseName, isCompleted)`. Mask bits 1, 2 and 4 identify estimated max, exact-rep weight and set volume records. Historical single-flag PRs retain their original flag.
- `StrengthAnalytics.kt`, `StrengthCharts.kt`, `StatsCalculator.kt`, `PrEvaluator.kt`, `GymActions.kt`, `GymControls.kt`, `WorkoutScreen.kt`, `HistoryChartsScreen.kt`, `IronLogViewModel.kt`, `IronLogApp.kt` and the Room files connect set completion, badges, animation, haptics and filtered charts. The first performance establishes a baseline. Ties do not trigger another record.
- Rotation groups count completed template workouts in chronological order. Changing the cycle length regroups history. Free sessions appear in calendar mode. Hard sets include working sets rated at least 7 and unrated working sets. Missing three-lift totals appear as gaps. Relative scores use the nearest body measurement per lift, averaged for a total. A single-lift comparison is a proxy. References include the [IPF GL coefficients](https://www.powerlifting.sport/fileadmin/ipf/data/ipf-formula/IPF_GL_Coefficients-2020.pdf) and [DOTS polynomial](https://fit.grow-lytics.com/dots-calculator).
- Gradle tests and assembly passed with 48 tests. Coverage includes independent records, ties, warmups, normalized scores, variation filters, missing measurements and cycle boundaries.

## Phase 4 — Sound and sharing

- `ThemeSoundEngine.kt`, `RestActions.kt`, `WorkoutNotificationManager.kt` and `SettingsScreen.kt` use the existing six themed PR and rest samples. The new rest channel avoids a duplicate system sound. The master mute switch covers both cues. Transient ducking is requested for 1.2 seconds. [Android audio focus](https://developer.android.com/media/optimize/audio-focus) and the other media app determine whether playback ducks, pauses or stays unchanged.
- `ShareSummary.kt`, `ShareCard.kt`, `WorkoutSummaryDialogs.kt` and `HistoryChartsScreen.kt` generate themed 1080 × 1350 PNG pages with the existing skull logo, rotation label, working tonnage, top sets and records. Seven exercise rows fit per page.
- No migration. Gradle tests and assembly passed with 50 tests. Coverage includes share content, PR deltas and free-session numbering.

## Final checks

`WorkoutPlansTest.kt`, `LiftingMathTest.kt`, `StrengthAnalyticsTest.kt` and `ShareSummaryTest.kt` supplement the release tests. The final regression case covers an edited temporary swap and preservation of the original lift when saving other template changes. The SQLite check extracted the release APK's schema, inserted sample history, active and template data, and ran the three migrations. Table columns, indexes and foreign keys matched the freshly built schema and integrity checks passed.

No device or emulator was connected. Physical-device checks remain for Android process death, background notifications and lock-screen actions, actual file-provider round trips, sound mixing, keyboard frame timing, haptics and visual layout across the three themes.
