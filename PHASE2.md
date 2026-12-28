# RPE 11 · 2.9.0 (35)

Changes since 002d3fb. No new destination or required logging field.

## Replacement safety

The former picker filtered by muscle group and favored usage. It lacked the movement context to distinguish presses from flyes. The partial-completion guard also blocked swaps. Those defects are reproducible from the source. The exact path taken on the original phone remains unknown.

The [catalog report](TAXONOMY.md) lists examples and unresolved names. The shared offline vocabulary drives both rankers. The starting weights are family 30, movement 25, primary muscles 20, mechanics 10, equipment 5 and personal use 10. Compatibility checks limit the effect of history. Unknown names can fall back to group matching. Full search remains available. Aliases affect suggestions only. Historical performance still requires the replacement's own identity and comparable set type.

A partial swap keeps completed rows under the old name and separates the pending work. The original plan remains available for template edits. Catalog sync no longer consolidates names by fuzzy similarity. This cannot reconstruct identities lost before the upgrade.

## Goals and Android lifecycle

Profile uses existing monthly and yearly goal slots. Progress uses demonstrated loads. The featured lift selector remains independent. Goals for unpinned exercises remain editable. Web reads and writes the portable personal preferences.

Seven asynchronous producers previously assigned the result of withContext to value, which lint did not recognize. Keyed remembered state and a cancellable LaunchedEffect now isolate each computation. Notification posts check permission directly and handle revocation between check and post. The Android notification shade and background behavior still need device verification.

## Coaching boundaries

The logger and Coach use the same decisions within each client. Compare up to six exposures in 120 days. Ignore stale lifts after 28 days. Match the latest variation and working structure. A second exposure can show direction. Load increases require three supporting performances, a known range, all main sets at its ceiling and a feasible step. Missing effort stays unknown. A tagged failure needs repeated successful prescriptions and demonstrated improvement before an increase. A miss, reduced performance or changed context can block an increase. No recommendation automatically changes weight.

A potential plateau requires at least four comparable exposures spanning 14 days. The check excludes cuts, meaningful weight loss, fixed prescriptions and inconsistent histories. Repeated declines, higher effort, late-set drops and nearby declines on other lifts can prompt a lighter session. These are coaching heuristics. Completion spacing includes time spent lifting. Free text cannot reliably identify every programming convention or technique change. Equipment availability beyond configured plates, recorded loads and step settings cannot be verified.

Room 13 to 14 adds a nullable manualTarget flag. Older rows with unknown edit provenance are protected. Back up before installing on a primary device. Use the sandbox for destructive test cases. Do not downgrade a migrated database.

## Files changed
- [PHASE2.md](PHASE2.md)
- [TAXONOMY.md](TAXONOMY.md)
- [app/build.gradle.kts](app/build.gradle.kts)
- [app/src/main/java/com/antigravity/ironlog/data/WorkoutRepository.kt](app/src/main/java/com/antigravity/ironlog/data/WorkoutRepository.kt)
- [app/src/main/java/com/antigravity/ironlog/data/backup/DatabaseArchive.kt](app/src/main/java/com/antigravity/ironlog/data/backup/DatabaseArchive.kt)
- [app/src/main/java/com/antigravity/ironlog/data/local/Entities.kt](app/src/main/java/com/antigravity/ironlog/data/local/Entities.kt)
- [app/src/main/java/com/antigravity/ironlog/data/local/IronLogDatabase.kt](app/src/main/java/com/antigravity/ironlog/data/local/IronLogDatabase.kt)
- [app/src/main/java/com/antigravity/ironlog/data/local/WorkoutDao.kt](app/src/main/java/com/antigravity/ironlog/data/local/WorkoutDao.kt)
- [app/src/main/java/com/antigravity/ironlog/ui/IronLogApp.kt](app/src/main/java/com/antigravity/ironlog/ui/IronLogApp.kt)
- [app/src/main/java/com/antigravity/ironlog/ui/screens/CatalogResults.kt](app/src/main/java/com/antigravity/ironlog/ui/screens/CatalogResults.kt)
- [app/src/main/java/com/antigravity/ironlog/ui/screens/GymControls.kt](app/src/main/java/com/antigravity/ironlog/ui/screens/GymControls.kt)
- [app/src/main/java/com/antigravity/ironlog/ui/screens/HistoryChartsScreen.kt](app/src/main/java/com/antigravity/ironlog/ui/screens/HistoryChartsScreen.kt)
- [app/src/main/java/com/antigravity/ironlog/ui/screens/LiftGoals.kt](app/src/main/java/com/antigravity/ironlog/ui/screens/LiftGoals.kt)
- [app/src/main/java/com/antigravity/ironlog/ui/screens/ProfileScreen.kt](app/src/main/java/com/antigravity/ironlog/ui/screens/ProfileScreen.kt)
- [app/src/main/java/com/antigravity/ironlog/ui/screens/RememberResult.kt](app/src/main/java/com/antigravity/ironlog/ui/screens/RememberResult.kt)
- [app/src/main/java/com/antigravity/ironlog/ui/screens/StrengthCharts.kt](app/src/main/java/com/antigravity/ironlog/ui/screens/StrengthCharts.kt)
- [app/src/main/java/com/antigravity/ironlog/ui/screens/WorkoutScreen.kt](app/src/main/java/com/antigravity/ironlog/ui/screens/WorkoutScreen.kt)
- [app/src/main/java/com/antigravity/ironlog/util/CoachChatEngine.kt](app/src/main/java/com/antigravity/ironlog/util/CoachChatEngine.kt)
- [app/src/main/java/com/antigravity/ironlog/util/ExerciseTaxonomy.kt](app/src/main/java/com/antigravity/ironlog/util/ExerciseTaxonomy.kt)
- [app/src/main/java/com/antigravity/ironlog/util/ProgressiveOverloadEngine.kt](app/src/main/java/com/antigravity/ironlog/util/ProgressiveOverloadEngine.kt)
- [app/src/main/java/com/antigravity/ironlog/util/WorkoutNotificationManager.kt](app/src/main/java/com/antigravity/ironlog/util/WorkoutNotificationManager.kt)
- [app/src/main/java/com/antigravity/ironlog/util/WorkoutPlans.kt](app/src/main/java/com/antigravity/ironlog/util/WorkoutPlans.kt)
- [app/src/main/java/com/antigravity/ironlog/viewmodel/GymActions.kt](app/src/main/java/com/antigravity/ironlog/viewmodel/GymActions.kt)
- [app/src/main/java/com/antigravity/ironlog/viewmodel/IronLogViewModel.kt](app/src/main/java/com/antigravity/ironlog/viewmodel/IronLogViewModel.kt)
- [app/src/main/resources/movements.json](app/src/main/resources/movements.json)
- [app/src/test/java/com/antigravity/ironlog/AdaptiveTest.kt](app/src/test/java/com/antigravity/ironlog/AdaptiveTest.kt)
- [app/src/test/java/com/antigravity/ironlog/ArchiveRoundTripTest.kt](app/src/test/java/com/antigravity/ironlog/ArchiveRoundTripTest.kt)
- [app/src/test/java/com/antigravity/ironlog/BodyAndOverloadTest.kt](app/src/test/java/com/antigravity/ironlog/BodyAndOverloadTest.kt)
- [app/src/test/java/com/antigravity/ironlog/CalculationReliabilityTest.kt](app/src/test/java/com/antigravity/ironlog/CalculationReliabilityTest.kt)
- [app/src/test/java/com/antigravity/ironlog/NotificationTest.kt](app/src/test/java/com/antigravity/ironlog/NotificationTest.kt)
- [app/src/test/java/com/antigravity/ironlog/ReplacementTest.kt](app/src/test/java/com/antigravity/ironlog/ReplacementTest.kt)
- [app/src/test/resources/progression.csv](app/src/test/resources/progression.csv)
- [web/src/App.vue](web/src/App.vue)
- [web/src/backup.js](web/src/backup.js)
- [web/src/core.js](web/src/core.js)
- [web/src/goals.js](web/src/goals.js)
- [web/src/native.js](web/src/native.js)
- [web/src/progression.js](web/src/progression.js)
- [web/src/session.js](web/src/session.js)
- [web/src/taxonomy.js](web/src/taxonomy.js)
- [web/tests/coverage.mjs](web/tests/coverage.mjs)
- [web/tests/native.test.js](web/tests/native.test.js)
- [web/tests/progression.test.js](web/tests/progression.test.js)
- [web/tests/reliability.test.js](web/tests/reliability.test.js)
- [web/tests/session.test.js](web/tests/session.test.js)
- [web/tests/smoke.mjs](web/tests/smoke.mjs)
