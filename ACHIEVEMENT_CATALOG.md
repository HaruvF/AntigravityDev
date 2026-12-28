# RPE 11 achievement catalog

Source audit of revision 40b6f5d, including the Phase 5 fixes below. The Android AchievementsEngine builds 39 base awards and one collection award. Web core.js adds weekly, phase and collection definitions to the 31 generated milestones. All 40 IDs and tiers agree. No secret, duplicate or unreachable definition was found. All entries have working evaluation paths. The overhead series skips Silver by design of the source. Thresholds overlap intentionally within a series. Phase titles change with the selected phase while IDs and earned dates remain shared. Weight descriptions use kg here and localize in Android.

Progress is the metric divided by the threshold and clamped to 0–100%. Meeting or exceeding the threshold unlocks permanently. Weekly goal ranges from 1 to 7. An earned badge stays earned when current progress falls. Android uses cleaned sessions and a persisted ID/date set. Web retains its legacy title/date map. Counts can differ because day logs, imported data, exercise aliases and outlier handling differ. Steps need synced or manually logged evidence. No step history is inferred.

## Integrity findings

- Phase streaks bridged missing weeks on both platforms. Web counted last week for Weekly Protocol I. Both corrected for new evaluations.
- Android collection progress could count itself or obsolete IDs. Web used title keys and could miss imports and edits until another unlock event. Preserve existing timestamps and backfill eligible awards without replaying notifications.
- Android rounded volume labels to thousands, sometimes suggesting completion early. Do not use labels to evaluate eligibility.
- Strength matching was broader on Android, especially machines and variations. The requirements do not mandate competition technique. Exercise renames or imports can change eligibility. Historical grants stay intact. Duplicate imported sessions with different identities may inflate totals.
- All 37 fallback awards need four illustrations each. Art direction and missing paths are in ARTWORK_COVERAGE.md. Symbols below are proposals only.

## 1-Plate Bench — Bronze

- ID `bench_60` · Strength · Series bench · Functional
- Hit 60 kg on Bench Press. Web label “1-Plate Bench” · 60 Bench Press kg
- Best completed non-warmup Bench Press in kg with positive reps. Bench press excluding dumbbells. · Threshold 60 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — single disc

## Heavy Bench — Silver

- ID `bench_80` · Strength · Series bench · Functional
- Hit 80 kg on Bench Press. Web label “Heavy Bench” · 80 Bench Press kg
- Best completed non-warmup Bench Press in kg with positive reps. Bench press excluding dumbbells. · Threshold 80 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — riveted bench

## 100 kg Bench Club — Gold

- ID `bench_100` · Strength · Series bench · Functional
- Hit 100 kg on Bench Press. Web label “100 kg Bench Club” · 100 Bench Press kg
- Best completed non-warmup Bench Press in kg with positive reps. Bench press excluding dumbbells. · Threshold 100 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — century crest

## 120 kg Bench Warlord — Platinum

- ID `bench_120` · Strength · Series bench · Functional
- Hit 120 kg on Bench Press. Web label “120 kg Bench Warlord” · 120 Bench Press kg
- Best completed non-warmup Bench Press in kg with positive reps. Bench press excluding dumbbells. · Threshold 120 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — skull under loaded bar

## 100 kg Squat — Bronze

- ID `squat_100` · Strength · Series squat · Functional
- Hit 100 kg on Squat. Web label “100 kg Squat” · 100 Squat kg
- Best completed non-warmup Squat in kg with positive reps. Squat excluding goblet, dumbbell, Bulgarian and split. · Threshold 100 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — squat silhouette

## 120 kg Iron Quads — Silver

- ID `squat_120` · Strength · Series squat · Functional
- Hit 120 kg on Squat. Web label “120 kg Iron Quads” · 120 Squat kg
- Best completed non-warmup Squat in kg with positive reps. Squat excluding goblet, dumbbell, Bulgarian and split. · Threshold 120 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — steel knee sleeves

## 150 kg Squat Club — Gold

- ID `squat_150` · Strength · Series squat · Functional
- Hit 150 kg on Squat. Web label “150 kg Squat Club” · 150 Squat kg
- Best completed non-warmup Squat in kg with positive reps. Squat excluding goblet, dumbbell, Bulgarian and split. · Threshold 150 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — three discs

## 180 kg Squat Titan — Platinum

- ID `squat_180` · Strength · Series squat · Functional
- Hit 180 kg on Squat. Web label “180 kg Squat Titan” · 180 Squat kg
- Best completed non-warmup Squat in kg with positive reps. Squat excluding goblet, dumbbell, Bulgarian and split. · Threshold 180 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — atlas with rack

## 100 kg Pull — Bronze

- ID `deadlift_100` · Strength · Series deadlift · Functional
- Hit 100 kg on Deadlift. Web label “100 kg Pull” · 100 Deadlift kg
- Best completed non-warmup Deadlift in kg with positive reps. Deadlift excluding dumbbell and Romanian. · Threshold 100 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — chalked hand

## 3-Plate Deadlift — Silver

- ID `deadlift_140` · Strength · Series deadlift · Functional
- Hit 140 kg on Deadlift. Web label “3-Plate Deadlift” · 140 Deadlift kg
- Best completed non-warmup Deadlift in kg with positive reps. Deadlift excluding dumbbell and Romanian. · Threshold 140 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — three red discs

## 4-Plate Deadlift — Gold

- ID `deadlift_180` · Strength · Series deadlift · Functional
- Hit 180 kg on Deadlift. Web label “4-Plate Deadlift” · 180 Deadlift kg
- Best completed non-warmup Deadlift in kg with positive reps. Deadlift excluding dumbbell and Romanian. · Threshold 180 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — four black discs

## 200 kg Deadlift Apex — Platinum

- ID `deadlift_200` · Strength · Series deadlift · Functional
- Hit 200 kg on Deadlift. Web label “200 kg Deadlift Apex” · 200 Deadlift kg
- Best completed non-warmup Deadlift in kg with positive reps. Deadlift excluding dumbbell and Romanian. · Threshold 200 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — mountain pull

## Overhead Initiate — Bronze

- ID `ohp_40` · Strength · Series ohp · Functional
- Hit 40 kg on Overhead Press. Web label “Overhead Initiate” · 40 Overhead Press kg
- Best completed non-warmup Overhead Press in kg with positive reps. Overhead or military press excluding dumbbells. · Threshold 40 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — arrow above head

## 1-Plate Overhead Press — Gold

- ID `ohp_60` · Strength · Series ohp · Functional
- Hit 60 kg on Overhead Press. Web label “1-Plate Overhead Press” · 60 Overhead Press kg
- Best completed non-warmup Overhead Press in kg with positive reps. Overhead or military press excluding dumbbells. · Threshold 60 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — overhead disc

## 80 kg Overhead Monster — Platinum

- ID `ohp_80` · Strength · Series ohp · Functional
- Hit 80 kg on Overhead Press. Web label “80 kg Overhead Monster” · 80 Overhead Press kg
- Best completed non-warmup Overhead Press in kg with positive reps. Overhead or military press excluding dumbbells. · Threshold 80 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — storm hammer

## Street Runner (5k Steps) — Bronze

- ID `steps_5k` · Steps & Cut/Bulk · Series steps · Functional
- Hit 5,000 steps in a single day. Web label “Street Runner (5k Steps)” · 5,000 steps in a day
- Daily steps (Android today, web maximum logged day) · Threshold 5000 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — winged shoe

## 10K Daily Steps Club — Silver

- ID `steps_10k` · Steps & Cut/Bulk · Series steps · Functional
- Hit 10,000 steps in a single day. Web label “10K Daily Steps Club” · 10,000 steps in a day
- Daily steps (Android today, web maximum logged day) · Threshold 10000 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — double tread

## Relentless Pace (15k Steps) — Gold

- ID `steps_15k` · Steps & Cut/Bulk · Series steps · Functional
- Hit 15,000 steps in a single day. Web label “Relentless Pace (15k Steps)” · 15,000 steps in a day
- Daily steps (Android today, web maximum logged day) · Threshold 15000 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — road switchback

## Cyber Marathoner (20k Steps) — Platinum

- ID `steps_20k` · Steps & Cut/Bulk · Series steps · Functional
- Hit 20,000 steps in a single day. Web label “Cyber Marathoner (20k Steps)” · 20,000 steps in a day
- Daily steps (Android today, web maximum logged day) · Threshold 20000 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — city skyline

## Scale Tracker I — Bronze

- ID `wlog_3` · Steps & Cut/Bulk · Series wlog · Functional
- Report your daily or weekly weight 3 times. Web label “Scale Tracker I” · 3 weight entries
- Weight entries · Threshold 3 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — dial scale

## Scale Tracker II — Silver

- ID `wlog_7` · Steps & Cut/Bulk · Series wlog · Functional
- Report your daily or weekly weight 7 times. Web label “Scale Tracker II” · 7 weight entries
- Weight entries · Threshold 7 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — balanced beam

## Scale Discipline — Gold

- ID `wlog_14` · Steps & Cut/Bulk · Series wlog · Functional
- Report your daily or weekly weight 14 times. Web label “Scale Discipline” · 14 weight entries
- Weight entries · Threshold 14 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — engraved logbook

## Bio-Log Veteran — Platinum

- ID `wlog_30` · Steps & Cut/Bulk · Series wlog · Functional
- Report your daily or weekly weight 30 times. Web label “Bio-Log Veteran” · 30 weight entries
- Weight entries · Threshold 30 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — scale with wreath

## First 10 Sessions — Bronze

- ID `cnt_10` · Volume & Sessions · Series cnt · Functional
- Complete 10 total workouts. Web label “First 10 Sessions” · 10 sessions
- Completed sessions · Threshold 10 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — ten notches

## 50 Sessions Logged — Silver

- ID `cnt_50` · Volume & Sessions · Series cnt · Functional
- Complete 50 total workouts. Web label “50 Sessions Logged” · 50 sessions
- Completed sessions · Threshold 50 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — half wheel

## Centurion (100 Sessions) — Gold

- ID `cnt_100` · Volume & Sessions · Series cnt · Functional
- Complete 100 total workouts. Web label “Centurion (100 Sessions)” · 100 sessions
- Completed sessions · Threshold 100 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — centurion helmet

## RPE 11 Veteran (250 Sessions) — Platinum

- ID `cnt_250` · Volume & Sessions · Series cnt · Functional
- Complete 250 total workouts. Web label “RPE 11 Veteran (250 Sessions)” · 250 sessions
- Completed sessions · Threshold 250 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Custom shield · 4/4 dedicated variants · Suggested symbol — veteran skull

## 50-Ton Mover — Bronze

- ID `vol_50k` · Volume & Sessions · Series vol · Functional
- Move 50k kg total cumulative iron. Web label “50-Ton Mover” · 50,000 kg lifted
- Sum of working kg × reps · Threshold 50000 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — anvil

## Quarter-Million Lifter — Silver

- ID `vol_250k` · Volume & Sessions · Series vol · Functional
- Move 250k kg total cumulative iron. Web label “Quarter-Million Lifter” · 250,000 kg lifted
- Sum of working kg × reps · Threshold 250000 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — quarter gear

## Half-Million Club — Gold

- ID `vol_500k` · Volume & Sessions · Series vol · Functional
- Move 500k kg total cumulative iron. Web label “Half-Million Club” · 500,000 kg lifted
- Sum of working kg × reps · Threshold 500000 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — split boulder

## Million-Kilo Titan — Platinum

- ID `vol_1m` · Volume & Sessions · Series vol · Functional
- Move 1000k kg total cumulative iron. Web label “Million-Kilo Titan” · 1,000,000 kg lifted
- Sum of working kg × reps · Threshold 1000000 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Custom shield · 4/4 dedicated variants · Suggested symbol — lightning barbell

## Weekly Protocol I — Bronze

- ID `wk_this_week` · Weekly Goal · Series wk · Functional
- Hit your target of {goal} workouts this week. Web label “Weekly Protocol I” · Reach your weekly goal for 1 weeks
- Sessions since local Monday · Threshold weeklyGoal · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — checked calendar

## Weekly Protocol II (2 Wks) — Silver

- ID `wk_streak_2` · Weekly Goal · Series wk · Functional
- Hit {goal}+ workouts/week for 2 straight weeks. Web label “Weekly Protocol II (2 Wks)” · Reach your weekly goal for 2 weeks
- Consecutive Monday weeks meeting current goal ending this or last week · Threshold 2 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — twin links

## Monthly Machine (4 Wks) — Gold

- ID `wk_streak_4` · Weekly Goal · Series wk · Functional
- Hit {goal}+ workouts/week for 4 straight weeks. Web label “Monthly Machine (4 Wks)” · Reach your weekly goal for 4 weeks
- Consecutive Monday weeks meeting current goal ending this or last week · Threshold 4 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — calendar gear

## Unbreakable Discipline (12 Wks) — Platinum

- ID `wk_streak_12` · Weekly Goal · Series wk · Functional
- Hit {goal}+ workouts/week for 12 straight weeks. Web label “Unbreakable Discipline (12 Wks)” · Reach your weekly goal for 12 weeks
- Consecutive Monday weeks meeting current goal ending this or last week · Threshold 12 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Custom shield · 4/4 dedicated variants · Suggested symbol — discipline flame

## {Cut|Bulk|Maintenance} Locked In (1 Wk) — Bronze

- ID `phase_1w` · Steps & Cut/Bulk · Series phase · Functional
- Stay on track with your {phase} weight goal for 1 week(s). Web label “Locked In (1 wk)” · Stay on phase for 1 weeks
- Consecutive weekly mean changes matching current phase (cut ≤ −0.1 kg, bulk ≥ +0.1 kg, maintenance within 1 kg). Single week fallback requires five days between logs. · Threshold 1 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — compass

## {Cut|Bulk|Maintenance} Momentum (2 Wks) — Silver

- ID `phase_2w` · Steps & Cut/Bulk · Series phase · Functional
- Stay on track with your {phase} weight goal for 2 week(s). Web label “Momentum (2 wk)” · Stay on phase for 2 weeks
- Consecutive weekly mean changes matching current phase (cut ≤ −0.1 kg, bulk ≥ +0.1 kg, maintenance within 1 kg). Single week fallback requires five days between logs. · Threshold 2 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — pulse line

## {Cut|Bulk|Maintenance} Master (4 Wks) — Gold

- ID `phase_4w` · Steps & Cut/Bulk · Series phase · Functional
- Stay on track with your {phase} weight goal for 4 week(s). Web label “Master (4 wk)” · Stay on phase for 4 weeks
- Consecutive weekly mean changes matching current phase (cut ≤ −0.1 kg, bulk ≥ +0.1 kg, maintenance within 1 kg). Single week fallback requires five days between logs. · Threshold 4 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — guiding star

## {Cut|Bulk|Maintenance} Apex (8 Wks) — Platinum

- ID `phase_8w` · Steps & Cut/Bulk · Series phase · Functional
- Stay on track with your {phase} weight goal for 8 week(s). Web label “Apex (8 wk)” · Stay on phase for 8 weeks
- Consecutive weekly mean changes matching current phase (cut ≤ −0.1 kg, bulk ≥ +0.1 kg, maintenance within 1 kg). Single week fallback requires five days between logs. · Threshold 8 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — summit flag

## RPE 11 Platinum — Platinum

- ID `rpe11_platinum` · Volume & Sessions · Series none · Functional
- Unlock at least 12 trophies across RPE 11. Web label “RPE 11 Platinum” · Earn 12 trophies
- Unique other trophies earned · Threshold 12 · clamp(metric / threshold, 0, 1) · metric >= threshold or previously awarded
- Tier medal fallback · 0/4 dedicated variants · Suggested symbol — twelve point crown
