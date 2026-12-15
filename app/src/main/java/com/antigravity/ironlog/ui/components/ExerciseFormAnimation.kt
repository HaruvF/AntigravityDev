package com.antigravity.ironlog.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.antigravity.ironlog.data.model.MuscleGroup
import com.antigravity.ironlog.ui.theme.LocalRpeThemeTokens
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private enum class FormMotionPattern(val label: String) {
    SQUAT("SQUAT MECHANICS"),
    DEADLIFT("HIP HINGE & PULL"),
    BENCH_PRESS("HORIZONTAL PRESS"),
    LARSEN_PRESS("LEGS-UP PRESS"),
    OVERHEAD_PRESS("VERTICAL PRESS"),
    ROW("HORIZONTAL PULL"),
    PULL_UP_PULLDOWN("VERTICAL PULL"),
    CHEST_FLY("PEC ADDUCTION ARC"),
    LATERAL_RAISE("DELT ABDUCTION"),
    BICEP_CURL("ELBOW FLEXION"),
    TRICEP_EXT("ELBOW EXTENSION"),
    LUNGE("SPLIT LEG DRIVE"),
    HIP_THRUST("GLUTE EXTENSION"),
    CORE_CALF("CORE & ISOLATION")
}

private fun classifyMotionPattern(exerciseName: String, group: MuscleGroup): FormMotionPattern {
    val n = exerciseName.lowercase(Locale.US)
    return when {
        n.contains("larsen") -> FormMotionPattern.LARSEN_PRESS
        n.contains("fly") || n.contains("pec deck") || n.contains("crossover") -> FormMotionPattern.CHEST_FLY
        n.contains("bench") || n.contains("spoto") || n.contains("board press") || n.contains("floor press") ||
            n.contains("chest press") || n.contains("push-up") || n.contains("pushup") || n.contains("dip") ||
            n.contains("squeeze press") -> FormMotionPattern.BENCH_PRESS
        n.contains("overhead") || n.contains("shoulder press") || n.contains("military") ||
            n.contains("arnold") || n.contains("z-press") || n.contains("viking") || n.contains("landmine press") ->
            FormMotionPattern.OVERHEAD_PRESS
        n.contains("lateral raise") || n.contains("front raise") || n.contains("lu raise") || n.contains("rear delt") ->
            FormMotionPattern.LATERAL_RAISE
        n.contains("hip thrust") || n.contains("glute bridge") -> FormMotionPattern.HIP_THRUST
        n.contains("lunge") || n.contains("split squat") || n.contains("bulgarian") || n.contains("step-up") ->
            FormMotionPattern.LUNGE
        n.contains("squat") || n.contains("leg press") || n.contains("hack") -> FormMotionPattern.SQUAT
        n.contains("deadlift") || n.contains("rdl") || n.contains("romanian") || n.contains("good morning") ||
            n.contains("block pull") || n.contains("rack pull") || n.contains("back extension") || n.contains("hyperextension") ||
            n.contains("jefferson") -> FormMotionPattern.DEADLIFT
        n.contains("pull-up") || n.contains("chin-up") || n.contains("pulldown") || n.contains("pullover") ->
            FormMotionPattern.PULL_UP_PULLDOWN
        n.contains("row") || n.contains("shrug") || n.contains("face pull") -> FormMotionPattern.ROW
        n.contains("tricep") || n.contains("pushdown") || n.contains("skull") || n.contains("jm press") ||
            n.contains("katana") || n.contains("tate press") || n.contains("kickback") -> FormMotionPattern.TRICEP_EXT
        n.contains("curl") || n.contains("bicep") || n.contains("hammer") || n.contains("preacher") || n.contains("wrist") ->
            FormMotionPattern.BICEP_CURL
        else -> when (group) {
            MuscleGroup.CHEST -> FormMotionPattern.BENCH_PRESS
            MuscleGroup.LEGS -> FormMotionPattern.SQUAT
            MuscleGroup.BACK -> FormMotionPattern.ROW
            MuscleGroup.SHOULDERS -> FormMotionPattern.OVERHEAD_PRESS
            MuscleGroup.ARMS -> FormMotionPattern.BICEP_CURL
            else -> FormMotionPattern.CORE_CALF
        }
    }
}

/**
 * Looping 60fps procedural movement animation demonstrating exercise mechanics below the form cues.
 */
@Composable
fun ExerciseFormAnimation(
    exerciseName: String,
    muscleGroup: MuscleGroup,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val tokens = LocalRpeThemeTokens.current
    val pattern = classifyMotionPattern(exerciseName, muscleGroup)
    val transition = rememberInfiniteTransition(label = "exercise_form_anim")
    val rawPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rep_cycle"
    )

    // Smooth sinusoidal rep cycle: 0 = start/lockout, 1 = deepest eccentric/peak contraction
    val rep = (0.5f - 0.5f * cos(rawPhase * 2f * PI.toFloat())).coerceIn(0f, 1f)
    val isConcentric = rawPhase > 0.5f
    val phaseText = if (isConcentric) "CONCENTRIC • DRIVE" else "ECCENTRIC • CONTROL"
    val stageBg = if (tokens.isLight) Color(0xFFFFF4FA) else Color(0xFF0A0F1C)
    val bodyCol = if (tokens.isLight) Color(0xFF4A1936) else Color(0xFFEAF2FF)
    val equipCol = if (tokens.isLight) Color(0xFF7B5CE0) else Color(0xFF8EA4C8)
    val gridCol = if (tokens.isLight) Color(0x224A1936) else Color(0x22FFFFFF)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "FORM DEMO // ${pattern.label}",
                style = MaterialTheme.typography.labelMedium,
                color = accentColor,
                fontWeight = FontWeight.Bold
            )
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = accentColor.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f))
            ) {
                Text(
                    text = phaseText,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = accentColor,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(152.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(stageBg)
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                // Subtle floor & calibration grid
                drawLine(gridCol, Offset(w * 0.10f, h * 0.86f), Offset(w * 0.90f, h * 0.86f), 2.dp.toPx())
                drawLine(gridCol, Offset(w * 0.50f, h * 0.12f), Offset(w * 0.50f, h * 0.86f), 1.dp.toPx())

                when (pattern) {
                    FormMotionPattern.SQUAT -> drawSquatAnim(rep, bodyCol, accentColor, equipCol)
                    FormMotionPattern.DEADLIFT -> drawDeadliftAnim(rep, bodyCol, accentColor, equipCol)
                    FormMotionPattern.BENCH_PRESS -> drawBenchAnim(rep, larsen = false, bodyCol, accentColor, equipCol)
                    FormMotionPattern.LARSEN_PRESS -> drawBenchAnim(rep, larsen = true, bodyCol, accentColor, equipCol)
                    FormMotionPattern.OVERHEAD_PRESS -> drawOverheadPressAnim(rep, bodyCol, accentColor, equipCol)
                    FormMotionPattern.ROW -> drawRowAnim(rep, bodyCol, accentColor, equipCol)
                    FormMotionPattern.PULL_UP_PULLDOWN -> drawPullUpAnim(rep, bodyCol, accentColor, equipCol)
                    FormMotionPattern.CHEST_FLY -> drawChestFlyAnim(rep, bodyCol, accentColor, equipCol)
                    FormMotionPattern.LATERAL_RAISE -> drawLateralRaiseAnim(rep, bodyCol, accentColor, equipCol)
                    FormMotionPattern.BICEP_CURL -> drawCurlAnim(rep, bodyCol, accentColor, equipCol)
                    FormMotionPattern.TRICEP_EXT -> drawTricepAnim(rep, bodyCol, accentColor, equipCol)
                    FormMotionPattern.LUNGE -> drawLungeAnim(rep, bodyCol, accentColor, equipCol)
                    FormMotionPattern.HIP_THRUST -> drawHipThrustAnim(rep, bodyCol, accentColor, equipCol)
                    FormMotionPattern.CORE_CALF -> drawCoreAnim(rep, bodyCol, accentColor, equipCol)
                }
            }
        }
    }
}

private fun DrawScope.limb(a: Offset, b: Offset, color: Color, widthDp: Float = 4.5f) {
    drawLine(color, a, b, strokeWidth = widthDp.dp.toPx(), cap = StrokeCap.Round)
}

private fun DrawScope.joint(p: Offset, color: Color, rDp: Float = 3.5f) {
    drawCircle(color, rDp.dp.toPx(), p)
}

private fun DrawScope.head(p: Offset, color: Color) {
    drawCircle(color, 8.5.dp.toPx(), p, style = Stroke(width = 3.dp.toPx()))
}

private fun DrawScope.barbellPlate(p: Offset, accent: Color, equip: Color) {
    drawCircle(accent.copy(alpha = 0.25f), 14.dp.toPx(), p)
    drawCircle(equip, 9.5.dp.toPx(), p, style = Stroke(width = 3.5.dp.toPx()))
    drawCircle(accent, 3.dp.toPx(), p)
}

private fun DrawScope.drawSquatAnim(rep: Float, body: Color, accent: Color, equip: Color) {
    val cx = size.width * 0.50f
    val floor = size.height * 0.85f
    val ankle = Offset(cx, floor)
    val knee = Offset(cx + (6f + 22f * rep).dp.toPx(), floor - (36f - 6f * rep).dp.toPx())
    val hip = Offset(cx - (6f + 24f * rep).dp.toPx(), floor - (74f - 36f * rep).dp.toPx())
    val shoulder = Offset(hip.x + (10f + 14f * rep).dp.toPx(), hip.y - (36f - 6f * rep).dp.toPx())
    val hd = Offset(shoulder.x + 4.dp.toPx(), shoulder.y - 13.dp.toPx())
    limb(ankle, knee, body)
    limb(knee, hip, accent, 5.5f) // Quads/glutes highlighted
    limb(hip, shoulder, body, 5f)
    head(hd, body)
    barbellPlate(Offset(shoulder.x - 4.dp.toPx(), shoulder.y - 2.dp.toPx()), accent, equip)
    joint(hip, accent)
    joint(knee, accent)
}

private fun DrawScope.drawDeadliftAnim(rep: Float, body: Color, accent: Color, equip: Color) {
    val cx = size.width * 0.50f
    val floor = size.height * 0.85f
    val ankle = Offset(cx, floor)
    val knee = Offset(cx + (4f + 12f * rep).dp.toPx(), floor - (34f - 4f * rep).dp.toPx())
    val hip = Offset(cx - (4f + 24f * rep).dp.toPx(), floor - (72f - 18f * rep).dp.toPx())
    val shoulder = Offset(hip.x + (6f + 34f * rep).dp.toPx(), hip.y - (38f - 22f * rep).dp.toPx())
    val barPos = Offset(cx + 12.dp.toPx(), floor - (52f - 38f * rep).dp.toPx())
    val hd = Offset(shoulder.x + (4f + 8f * rep).dp.toPx(), shoulder.y - (13f - 5f * rep).dp.toPx())
    limb(ankle, knee, body)
    limb(knee, hip, accent, 5.5f) // Hamstrings & glutes
    limb(hip, shoulder, accent, 5f)
    limb(shoulder, barPos, body, 4f)
    head(hd, body)
    barbellPlate(barPos, accent, equip)
}

private fun DrawScope.drawBenchAnim(rep: Float, larsen: Boolean, body: Color, accent: Color, equip: Color) {
    val cx = size.width * 0.50f
    val benchY = size.height * 0.68f
    // Bench pad & supports
    drawRect(equip.copy(alpha = 0.45f), Offset(cx - 56.dp.toPx(), benchY), Size(104.dp.toPx(), 7.dp.toPx()))
    limb(Offset(cx - 44.dp.toPx(), benchY + 7.dp.toPx()), Offset(cx - 44.dp.toPx(), size.height * 0.85f), equip, 3.5f)
    limb(Offset(cx + 36.dp.toPx(), benchY + 7.dp.toPx()), Offset(cx + 36.dp.toPx(), size.height * 0.85f), equip, 3.5f)

    val hd = Offset(cx - 44.dp.toPx(), benchY - 9.dp.toPx())
    val shoulder = Offset(cx - 24.dp.toPx(), benchY - 5.dp.toPx())
    val hip = Offset(cx + 16.dp.toPx(), benchY - 5.dp.toPx())
    val knee = if (larsen) Offset(cx + 50.dp.toPx(), benchY - 12.dp.toPx()) else Offset(cx + 42.dp.toPx(), benchY + 4.dp.toPx())
    val foot = if (larsen) Offset(cx + 80.dp.toPx(), benchY - 14.dp.toPx()) else Offset(cx + 46.dp.toPx(), size.height * 0.85f)
    val barY = benchY - (48f - 32f * rep).dp.toPx()
    val hand = Offset(shoulder.x + (6f * rep).dp.toPx(), barY)
    val elbow = Offset(shoulder.x + (4f + 10f * rep).dp.toPx(), (shoulder.y + hand.y) * 0.5f + (10f * rep).dp.toPx())

    head(hd, body)
    limb(shoulder, hip, body, 5f)
    limb(hip, knee, body)
    limb(knee, foot, body)
    limb(shoulder, elbow, accent, 5f)
    limb(elbow, hand, accent, 4.5f)
    barbellPlate(hand, accent, equip)
}

private fun DrawScope.drawOverheadPressAnim(rep: Float, body: Color, accent: Color, equip: Color) {
    val cx = size.width * 0.50f
    val floor = size.height * 0.86f
    val hip = Offset(cx, floor - 52.dp.toPx())
    val shoulder = Offset(cx, hip.y - 36.dp.toPx())
    val hd = Offset(cx, shoulder.y - 13.dp.toPx())
    limb(Offset(cx - 10.dp.toPx(), floor), hip, body)
    limb(Offset(cx + 10.dp.toPx(), floor), hip, body)
    limb(hip, shoulder, body, 5f)
    head(hd, body)

    val pressLift = 1f - rep // 0 = racked at shoulders, 1 = locked overhead
    val barY = shoulder.y - (4f + 36f * pressLift).dp.toPx()
    val leftHand = Offset(cx - 24.dp.toPx(), barY)
    val rightHand = Offset(cx + 24.dp.toPx(), barY)
    val leftElbow = Offset(cx - (26f - 4f * pressLift).dp.toPx(), shoulder.y + (10f - 20f * pressLift).dp.toPx())
    val rightElbow = Offset(cx + (26f - 4f * pressLift).dp.toPx(), shoulder.y + (10f - 20f * pressLift).dp.toPx())

    limb(Offset(cx - 12.dp.toPx(), shoulder.y), leftElbow, accent, 4.5f)
    limb(leftElbow, leftHand, accent, 4f)
    limb(Offset(cx + 12.dp.toPx(), shoulder.y), rightElbow, accent, 4.5f)
    limb(rightElbow, rightHand, accent, 4f)
    limb(Offset(cx - 46.dp.toPx(), barY), Offset(cx + 46.dp.toPx(), barY), equip, 3.5f)
    barbellPlate(Offset(cx - 40.dp.toPx(), barY), accent, equip)
    barbellPlate(Offset(cx + 40.dp.toPx(), barY), accent, equip)
}

private fun DrawScope.drawRowAnim(rep: Float, body: Color, accent: Color, equip: Color) {
    val cx = size.width * 0.50f
    val floor = size.height * 0.85f
    val ankle = Offset(cx - 12.dp.toPx(), floor)
    val knee = Offset(cx - 2.dp.toPx(), floor - 32.dp.toPx())
    val hip = Offset(cx - 20.dp.toPx(), floor - 64.dp.toPx())
    val shoulder = Offset(cx + 18.dp.toPx(), floor - 72.dp.toPx())
    val hd = Offset(shoulder.x + 12.dp.toPx(), shoulder.y - 6.dp.toPx())

    val pull = rep // 0 = hanging, 1 = rowed to torso
    val hand = Offset(shoulder.x - (10f * pull).dp.toPx(), shoulder.y + (44f - 28f * pull).dp.toPx())
    val elbow = Offset(shoulder.x - (20f * pull).dp.toPx(), shoulder.y + (22f - 26f * pull).dp.toPx())

    limb(ankle, knee, body)
    limb(knee, hip, body)
    limb(hip, shoulder, accent, 5.5f)
    head(hd, body)
    limb(shoulder, elbow, accent, 4.5f)
    limb(elbow, hand, body, 4f)
    barbellPlate(hand, accent, equip)
}

private fun DrawScope.drawPullUpAnim(rep: Float, body: Color, accent: Color, equip: Color) {
    val cx = size.width * 0.50f
    val barY = size.height * 0.16f
    limb(Offset(cx - 60.dp.toPx(), barY), Offset(cx + 60.dp.toPx(), barY), equip, 4f)

    val pull = rep // 0 = dead hang, 1 = chin above bar
    val shoulderY = barY + (44f - 28f * pull).dp.toPx()
    val hipY = shoulderY + 34.dp.toPx()
    val hd = Offset(cx, shoulderY - 12.dp.toPx())
    val leftHand = Offset(cx - 32.dp.toPx(), barY)
    val rightHand = Offset(cx + 32.dp.toPx(), barY)
    val leftElbow = Offset(cx - (30f + 10f * pull).dp.toPx(), (barY + shoulderY) * 0.5f + (10f * pull).dp.toPx())
    val rightElbow = Offset(cx + (30f + 10f * pull).dp.toPx(), (barY + shoulderY) * 0.5f + (10f * pull).dp.toPx())

    limb(Offset(cx - 12.dp.toPx(), shoulderY), leftElbow, accent, 4.5f)
    limb(leftElbow, leftHand, body, 4f)
    limb(Offset(cx + 12.dp.toPx(), shoulderY), rightElbow, accent, 4.5f)
    limb(rightElbow, rightHand, body, 4f)
    limb(Offset(cx, shoulderY), Offset(cx, hipY), accent, 5.5f)
    limb(Offset(cx, hipY), Offset(cx - 8.dp.toPx(), hipY + 34.dp.toPx()), body)
    limb(Offset(cx, hipY), Offset(cx + 8.dp.toPx(), hipY + 34.dp.toPx()), body)
    head(hd, body)
}

private fun DrawScope.drawChestFlyAnim(rep: Float, body: Color, accent: Color, equip: Color) {
    val cx = size.width * 0.50f
    val cy = size.height * 0.54f
    // Cable towers on left & right
    limb(Offset(size.width * 0.12f, size.height * 0.15f), Offset(size.width * 0.12f, size.height * 0.85f), equip, 3.5f)
    limb(Offset(size.width * 0.88f, size.height * 0.15f), Offset(size.width * 0.88f, size.height * 0.85f), equip, 3.5f)

    // Front-view athlete sweeping arms together
    val hip = Offset(cx, size.height * 0.64f)
    val shoulderY = cy - 16.dp.toPx()
    head(Offset(cx, shoulderY - 14.dp.toPx()), body)
    limb(Offset(cx, shoulderY), hip, body, 5.5f)
    limb(hip, Offset(cx - 12.dp.toPx(), size.height * 0.85f), body)
    limb(hip, Offset(cx + 12.dp.toPx(), size.height * 0.85f), body)

    val squeeze = rep // 0 = wide stretch, 1 = hands meet at center
    val reach = (54f - 44f * squeeze).dp.toPx()
    val leftHand = Offset(cx - reach, shoulderY + (6f + 10f * squeeze).dp.toPx())
    val rightHand = Offset(cx + reach, shoulderY + (6f + 10f * squeeze).dp.toPx())

    // Cables from towers to hands
    limb(Offset(size.width * 0.12f, shoulderY), leftHand, equip.copy(alpha = 0.65f), 2f)
    limb(Offset(size.width * 0.88f, shoulderY), rightHand, equip.copy(alpha = 0.65f), 2f)
    limb(Offset(cx - 12.dp.toPx(), shoulderY), leftHand, accent, 4.5f)
    limb(Offset(cx + 12.dp.toPx(), shoulderY), rightHand, accent, 4.5f)
    joint(leftHand, accent, 4.5f)
    joint(rightHand, accent, 4.5f)
}

private fun DrawScope.drawLateralRaiseAnim(rep: Float, body: Color, accent: Color, equip: Color) {
    val cx = size.width * 0.50f
    val floor = size.height * 0.86f
    val hip = Offset(cx, floor - 48.dp.toPx())
    val shoulderY = hip.y - 36.dp.toPx()
    head(Offset(cx, shoulderY - 13.dp.toPx()), body)
    limb(Offset(cx, shoulderY), hip, body, 5f)
    limb(hip, Offset(cx - 10.dp.toPx(), floor), body)
    limb(hip, Offset(cx + 10.dp.toPx(), floor), body)

    val angle = (12f + 78f * rep) * (PI.toFloat() / 180f)
    val armLen = 38.dp.toPx()
    val lh = Offset(cx - 12.dp.toPx() - sin(angle) * armLen, shoulderY + cos(angle) * armLen)
    val rh = Offset(cx + 12.dp.toPx() + sin(angle) * armLen, shoulderY + cos(angle) * armLen)
    limb(Offset(cx - 12.dp.toPx(), shoulderY), lh, accent, 4.5f)
    limb(Offset(cx + 12.dp.toPx(), shoulderY), rh, accent, 4.5f)
    joint(lh, equip, 5.5f)
    joint(rh, equip, 5.5f)
}

private fun DrawScope.drawCurlAnim(rep: Float, body: Color, accent: Color, equip: Color) {
    val cx = size.width * 0.50f
    val floor = size.height * 0.86f
    val hip = Offset(cx, floor - 50.dp.toPx())
    val shoulder = Offset(cx, hip.y - 36.dp.toPx())
    val elbow = Offset(cx + 3.dp.toPx(), shoulder.y + 24.dp.toPx())
    head(Offset(cx, shoulder.y - 13.dp.toPx()), body)
    limb(Offset(cx - 6.dp.toPx(), floor), hip, body)
    limb(Offset(cx + 6.dp.toPx(), floor), hip, body)
    limb(hip, shoulder, body, 5f)
    limb(shoulder, elbow, body, 4.5f)

    // Forearm curls from hanging down (+85°) up to shoulder (-55°)
    val deg = 85f - 140f * rep
    val rad = deg * (PI.toFloat() / 180f)
    val hand = Offset(elbow.x + cos(rad) * 26.dp.toPx(), elbow.y + sin(rad) * 26.dp.toPx())
    limb(elbow, hand, accent, 5f)
    joint(hand, equip, 6f)
}

private fun DrawScope.drawTricepAnim(rep: Float, body: Color, accent: Color, equip: Color) {
    val cx = size.width * 0.50f
    val floor = size.height * 0.86f
    val hip = Offset(cx - 8.dp.toPx(), floor - 48.dp.toPx())
    val shoulder = Offset(cx - 4.dp.toPx(), hip.y - 36.dp.toPx())
    val elbow = Offset(cx + 4.dp.toPx(), shoulder.y + 22.dp.toPx())
    head(Offset(shoulder.x + 2.dp.toPx(), shoulder.y - 13.dp.toPx()), body)
    limb(Offset(cx - 10.dp.toPx(), floor), hip, body)
    limb(hip, shoulder, body, 5f)
    limb(shoulder, elbow, body, 4.5f)

    // Pushdown: forearm extends from -45° down to +85°
    val deg = -40f + 125f * rep
    val rad = deg * (PI.toFloat() / 180f)
    val hand = Offset(elbow.x + cos(rad) * 26.dp.toPx(), elbow.y + sin(rad) * 26.dp.toPx())
    limb(Offset(cx + 34.dp.toPx(), size.height * 0.14f), hand, equip.copy(alpha = 0.65f), 2f)
    limb(elbow, hand, accent, 5f)
    joint(hand, accent, 5f)
}

private fun DrawScope.drawLungeAnim(rep: Float, body: Color, accent: Color, equip: Color) {
    val cx = size.width * 0.50f
    val floor = size.height * 0.85f
    val drop = 26f * rep
    val hip = Offset(cx, floor - (64f - drop).dp.toPx())
    val shoulder = Offset(cx + 4.dp.toPx(), hip.y - 34.dp.toPx())
    val frontFoot = Offset(cx + 28.dp.toPx(), floor)
    val frontKnee = Offset(cx + (22f + 10f * rep).dp.toPx(), floor - (34f - 4f * rep).dp.toPx())
    val rearFoot = Offset(cx - 32.dp.toPx(), floor)
    val rearKnee = Offset(cx - 18.dp.toPx(), floor - (32f - 24f * rep).dp.toPx())

    limb(frontFoot, frontKnee, body)
    limb(frontKnee, hip, accent, 5.5f)
    limb(rearFoot, rearKnee, body)
    limb(rearKnee, hip, body)
    limb(hip, shoulder, body, 5f)
    head(Offset(shoulder.x, shoulder.y - 13.dp.toPx()), body)
}

private fun DrawScope.drawHipThrustAnim(rep: Float, body: Color, accent: Color, equip: Color) {
    val cx = size.width * 0.50f
    val floor = size.height * 0.85f
    val benchX = cx - 44.dp.toPx()
    drawRect(equip.copy(alpha = 0.45f), Offset(benchX - 18.dp.toPx(), floor - 34.dp.toPx()), Size(22.dp.toPx(), 34.dp.toPx()))
    val shoulder = Offset(benchX + 4.dp.toPx(), floor - 36.dp.toPx())
    val hip = Offset(cx, floor - (14f + 24f * rep).dp.toPx())
    val knee = Offset(cx + 34.dp.toPx(), floor - 34.dp.toPx())
    val foot = Offset(cx + 36.dp.toPx(), floor)

    head(Offset(shoulder.x - 10.dp.toPx(), shoulder.y - 8.dp.toPx()), body)
    limb(shoulder, hip, accent, 5.5f)
    limb(hip, knee, accent, 5.5f)
    limb(knee, foot, body)
    barbellPlate(hip, accent, equip)
}

private fun DrawScope.drawCoreAnim(rep: Float, body: Color, accent: Color, equip: Color) {
    val cx = size.width * 0.50f
    val floor = size.height * 0.84f
    val foot = Offset(cx - 46.dp.toPx(), floor)
    val hip = Offset(cx - 8.dp.toPx(), floor - (26f + 12f * rep).dp.toPx())
    val shoulder = Offset(cx + (24f + 14f * rep).dp.toPx(), floor - (26f - 6f * rep).dp.toPx())
    val hand = Offset(shoulder.x + (14f + 18f * rep).dp.toPx(), floor)

    limb(foot, hip, body)
    limb(hip, shoulder, accent, 5.5f)
    limb(shoulder, hand, body, 4f)
    head(Offset(shoulder.x + 10.dp.toPx(), shoulder.y - 9.dp.toPx()), body)
    drawCircle(equip, 7.dp.toPx(), hand, style = Stroke(3.dp.toPx()))
}
