package com.antigravity.ironlog.util

import com.antigravity.ironlog.data.local.ExerciseCatalogEntity

/** Prefer the specific movement's instructions. Never infer technique from a muscle group. */
object FormCues {
    private val dumbbell = Regex("""\b(?:dumb[ -]?bells?|dumbells?|dbs?)\b""", RegexOption.IGNORE_CASE)
    private val bar = Regex("""\b(?:bar(?:s|bells?)?|ez[- ]?bar|t-bar)\b""", RegexOption.IGNORE_CASE)
    private val boilerplate = Regex(
        """(?i)\b(?:this (?:will be|is) your starting position|repeat for (?:the )?(?:recommended|prescribed|desired)[^.]*|repeat the movement for the recommended[^.]*)\.?"""
    )
    private val sentenceBreak = Regex("""(?<=[.!?])\s+(?=[A-Z])""")
    private val aside = Regex("""(?i)(?:^|\s)(?:variations?|note on grips|tips?)\s*:""")

    fun forExercise(exercise: ExerciseCatalogEntity): List<String> {
        val name = exercise.name.trim().lowercase()
        val usesDumbbells = dumbbell.containsMatchIn(name) ||
            dumbbell.containsMatchIn(exercise.equipment) || name == "arnold press"
        val specific = if (usesDumbbells) dumbbellCues(name) else otherCues(name)
        if (specific != null) return specific

        val steps = exercise.instructions.lineSequence()
            .map { it.split(aside, limit = 2).first().replace(boilerplate, "").trim() }
            .flatMap { if (it.length > 115) it.split(sentenceBreak).asSequence() else sequenceOf(it) }
            .filter { it.isNotBlank() }
            .distinct().toList()
        if (usesDumbbells && steps.any(bar::containsMatchIn)) {
            // Imported instructions can belong to a different implement. Do not substitute words
            // in a setup that may also assume a rack, safety pins, or a particular grip.
            return listOf("Use the dumbbell variation of this exercise. Specific form cues are unavailable.")
        }
        return steps.ifEmpty { listOf("No form instructions saved for this exercise.") }
    }

    private fun dumbbellCues(name: String): List<String>? = when (name) {
        "dumbbell squat", "squat (dumbbell)", "dumbbell squat to a bench" -> listOf(
            "Stand with a dumbbell at each side and your feet in a comfortable squat stance.",
            if (name.endsWith("bench")) "Sit back until you lightly touch the bench. Keep tension in your legs."
            else "Bend your hips and knees together. Keep your feet planted and knees tracking with your toes.",
            "Push through both feet to stand, keeping the dumbbells close to your sides."
        )
        "dumbbell lunges", "dumbbell rear lunge" -> listOf(
            "Stand tall with a dumbbell in each hand and your arms at your sides.",
            if (name.contains("rear")) "Step back and lower your rear knee toward the floor."
            else "Step forward and bend both knees, keeping your front foot flat.",
            "Push through your front foot to return to standing. Repeat on the other side."
        )
        "bulgarian split squat" -> listOf(
            "Rest your rear foot on a bench and hold a dumbbell at each side.",
            "Bend the front knee and lower your hips, keeping your front foot planted.",
            "Stand using your front leg. Complete both sides."
        )
        "b-stance romanian deadlift" -> listOf(
            "Hold the dumbbells close to your thighs. Stagger your feet and rest your rear toes lightly behind you.",
            "Keep most of your weight on your front leg and push your hips back with a soft front knee.",
            "Lower the dumbbells close to your front leg, then drive your hips forward. Switch sides."
        )
        "dumbbell romanian deadlift", "romanian deadlift (dumbbell)", "stiff-legged dumbbell deadlift" -> listOf(
            "Stand with a dumbbell in each hand in front of your thighs. Keep your knees slightly bent.",
            "Push your hips back, keeping your spine steady and the dumbbells close to your legs.",
            "Stop when you feel a hamstring stretch and extend your hips to stand tall."
        )
        "dumbbell bench press", "bench press (dumbbell)", "dumbbell bench press with neutral grip",
        "incline dumbbell press", "decline dumbbell bench press", "hammer grip incline db bench press",
        "incline dumbbell bench with palms facing in" -> {
            val angle = when {
                "incline" in name -> "incline"
                "decline" in name -> "decline"
                else -> "flat"
            }
            val neutral = "neutral" in name || "hammer" in name || "palms facing in" in name
            listOf(
                "Set up on a $angle bench with your shoulders supported and a dumbbell in each hand.",
                if (neutral) "Keep your palms facing each other and wrists over elbows throughout."
                else "Keep your wrists over your elbows as you lower the dumbbells to either side of your chest.",
                "Press both dumbbells up over your chest, then lower under control."
            )
        }
        "arnold dumbbell press", "arnold press" -> listOf(
            "Sit with your back supported. Start with the dumbbells at shoulder height, palms facing you.",
            "Open your elbows as you press overhead, rotating your palms to face forward.",
            "Reverse the rotation as you lower the dumbbells to the starting position."
        )
        "dumbbell scaption" -> listOf(
            "Stand with light dumbbells at your sides, thumbs pointing up.",
            "Raise your arms slightly forward of your sides, keeping your elbows soft.",
            "Pause at shoulder height and lower slowly without shrugging."
        )
        "dumbbell deadlift", "deadlift (dumbbell)" -> listOf(
            "Stand between two dumbbells. Bend your hips and knees to grasp the handles.",
            "Keep the weights close and push through your feet until you stand tall.",
            "Hinge at your hips, then bend your knees to lower the dumbbells under control."
        )
        "dumbbell floor press" -> listOf(
            "Lie on your back with a dumbbell over each shoulder and your feet planted.",
            "Bend your elbows until your upper arms gently touch the floor.",
            "Pause without bouncing and press the dumbbells back over your shoulders."
        )
        "dumbbell flyes", "incline dumbbell flyes", "decline dumbbell flyes" -> listOf(
            "Lie on the bench with a dumbbell over each shoulder, palms facing each other.",
            "Keep a slight bend in your elbows and open your arms in an arc to a comfortable chest stretch.",
            "Bring the dumbbells together along the same arc without turning the movement into a press."
        )
        "dumbbell bicep curl", "dumbbell curl", "hammer curls", "dumbbell hammer curl" -> listOf(
            if ("hammer" in name) "Stand holding a dumbbell at each side with your palms facing inward."
            else "Stand with a dumbbell in each hand, arms down and palms forward.",
            "Keep your upper arms still as you curl the dumbbells toward your shoulders.",
            "Lower both weights under control without swinging your torso."
        )
        "iron cross" -> listOf(
            "Stand with light dumbbells and raise your arms out to the sides at shoulder height.",
            "Squat as you sweep your arms forward until the dumbbells meet in front of your chest.",
            "Stand up while opening your arms back out to the sides."
        )
        "dumbbell shoulder press", "seated dumbbell press", "standing dumbbell press" -> listOf(
            if (name.startsWith("standing")) "Stand with your feet planted and a dumbbell at each shoulder."
            else "Sit with back support, feet planted and a dumbbell at each shoulder.",
            "Press both dumbbells overhead without leaning back.",
            "Lower them toward your shoulders, keeping your wrists over your elbows."
        )
        "one-arm dumbbell row", "dumbbell row", "one arm dumbbell row" -> listOf(
            "Support one hand on a bench and let the dumbbell hang from your other hand.",
            "Keep your torso steady and draw your elbow back toward your hip.",
            "Lower the dumbbell under control, then repeat on the other side."
        )
        else -> null
    }

    private fun otherCues(name: String): List<String>? = when (name) {
        "barbell lunge" -> listOf(
            "Set the bar across your upper back and brace. Step forward with one foot.",
            "Lower your rear knee toward the floor, keeping the front foot planted and knee aligned with your toes.",
            "Push through the front foot to step back. Repeat on the other side."
        )
        "lying machine squat" -> listOf(
            "Adjust the machine so your back and shoulders stay supported and both feet sit flat on the platform.",
            "Release the stops and bend your knees and hips, keeping your pelvis against the pad.",
            "Press the platform away smoothly. Re-engage the stops before stepping out."
        )
        "standing elevated quad stretch" -> listOf(
            "Stand facing away from a low bench and rest the top of one foot behind you on the bench.",
            "Keep your trunk upright and gently bend your standing knee until the rear thigh stretches.",
            "Hold comfortably, then switch legs."
        )
        "push press" -> listOf(
            "Start with the bar across your front shoulders. Brace and keep your feet planted.",
            "Dip slightly at the knees with your torso upright, then drive through your legs.",
            "Finish the press overhead without a second dip. Lower to your shoulders under control."
        )
        "one-arm kettlebell swings" -> listOf(
            "Hinge at your hips and hike the kettlebell back between your legs with one hand.",
            "Extend your hips to send the bell forward. Keep your shoulders square and your arm relaxed.",
            "Let the bell fall back toward you before hinging again. Repeat on both sides."
        )
        "side bridge" -> listOf(
            "Lie on your side with your elbow under your shoulder and your legs stacked.",
            "Press through your forearm and raise your hips until your body forms a straight line.",
            "Hold without rolling forward, then lower your hips and switch sides."
        )
        "side jackknife" -> listOf(
            "Lie on one side with your legs together. Rest your lower arm on the floor for balance.",
            "Bring your ribs and hips toward each other, lifting your torso and legs together.",
            "Lower slowly. Keep your neck relaxed and repeat on the other side."
        )
        "bicycling" -> listOf(
            "Adjust the saddle so your knee stays slightly bent at the bottom of the pedal stroke.",
            "Keep a relaxed grip and pedal smoothly at a sustainable pace."
        )
        "shoulder stretch", "side wrist pull" -> listOf(
            "Bring one arm across your chest, keeping that shoulder down.",
            "Use your other arm to draw it gently closer until you feel a stretch. Hold, then switch sides."
        )
        "seated close-grip concentration barbell curl" -> listOf(
            "Sit with feet apart. Hold the barbell with a narrow palms-up grip and brace your upper arms on your thighs.",
            "Curl the bar toward your shoulders without lifting your upper arms.",
            "Lower slowly until your elbows are nearly straight."
        )
        "seated two-arm palms-up low-pulley wrist curl" -> listOf(
            "Attach a short straight handle to a low cable and sit facing the pulley.",
            "Hold the handle palms up with forearms on your thighs and wrists just past your knees.",
            "Curl your wrists upward, then lower slowly without moving your forearms."
        )
        "incline bench pull" -> listOf(
            "Lie chest down on an incline bench with room for the barbell to hang below your shoulders.",
            "Pull the bar toward your torso while keeping your chest supported.",
            "Pause briefly, then lower until your arms are extended."
        )
        "leg extensions", "leg extension" -> listOf(
            "Align your knees with the machine pivot and position the roller just above your ankles.",
            "Keep your hips against the seat as you straighten your knees smoothly.",
            "Lower the roller slowly without letting the stack slam down."
        )
        "bench press", "barbell bench press", "barbell bench press - medium grip", "bench press (barbell)" -> listOf(
            "Plant your feet and keep your shoulder blades together against the bench.",
            "Unrack over your shoulders. Lower toward your chest with wrists stacked over elbows.",
            "Press up and slightly back over your shoulders without bouncing the bar."
        )
        "barbell squat", "squat", "back squat", "barbell squat to a bench", "front barbell squat",
        "front squat", "front barbell squat to a bench", "narrow stance squats", "wide stance barbell squat" -> listOf(
            when {
                "front" in name -> "Support the bar on your front shoulders with elbows high."
                "narrow" in name -> "Secure the bar across your upper back and use a comfortable narrow stance."
                "wide" in name -> "Secure the bar across your upper back and take a wider stance with toes angled out."
                else -> "Set the bar across your upper back and brace before stepping out of the rack."
            },
            if ("bench" in name) "Sit back to a light touch on the bench, keeping both feet flat."
            else "Bend your hips and knees together. Let your knees follow your toes while keeping your feet flat.",
            "Push through the floor and stand up with your hips and shoulders rising together."
        )
        "deadlift", "barbell deadlift", "conventional deadlift" -> listOf(
            "Set the bar over midfoot. Hinge and bend your knees to grip just outside your legs.",
            "Brace and press through the floor, keeping the bar close as your hips and shoulders rise.",
            "Stand tall, then hinge to lower the bar past your knees before bending them to return to the floor."
        )
        "face pull", "cable face pull" -> listOf(
            "Face a high pulley with a rope attached. Step back until the cable is taut.",
            "Pull the rope toward your forehead, separating the ends as your elbows move outward.",
            "Return slowly with your torso steady."
        )
        "lat pulldown", "wide-grip lat pulldown", "neutral-grip lat pulldown", "v-bar pulldown",
        "close-grip front lat pulldown", "underhand cable pulldowns" -> listOf(
            "Sit facing the high pulley. Secure your thighs under the pad and keep both feet flat.",
            when (name) {
                "neutral-grip lat pulldown", "v-bar pulldown" -> "Hold the handles with your palms facing each other."
                "underhand cable pulldowns" -> "Use a shoulder-width grip with palms toward you."
                "close-grip front lat pulldown" -> "Take a narrow overhand grip."
                else -> "Take an overhand grip just wider than your shoulders."
            },
            "Draw your elbows down toward your sides, bringing the attachment toward your upper chest.",
            "Let your arms extend slowly without rocking your torso or lifting off the seat."
        )
        else -> null
    }
}
