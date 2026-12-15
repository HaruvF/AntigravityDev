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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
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
import kotlin.math.hypot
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
 * Looping 60fps procedural movement animation featuring a sculpted athletic stickman
 * (bold hollow circular head, triangular trapezius wedge, flexing bicep/quad/calf muscle bellies)
 * demonstrating exercise mechanics below the form cues.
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

    // Smooth sinusoidal rep cycle: 0 = start/lockout, 1 = deepest eccentric / peak contraction
    val rep = (0.5f - 0.5f * cos(rawPhase * 2f * PI.toFloat())).coerceIn(0f, 1f)
    val isConcentric = rawPhase > 0.5f
    val flex = (if (isConcentric) 0.45f + 0.55f * rep else 0.30f * rep).coerceIn(0f, 1f)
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
                .height(168.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(stageBg)
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                // Subtle floor & calibration grid
                drawLine(gridCol, Offset(w * 0.08f, h * 0.87f), Offset(w * 0.92f, h * 0.87f), 2.dp.toPx())
                drawLine(gridCol, Offset(w * 0.50f, h * 0.10f), Offset(w * 0.50f, h * 0.87f), 1.dp.toPx())

                when (pattern) {
                    FormMotionPattern.SQUAT -> drawSquatAnim(rep, flex, bodyCol, accentColor, equipCol, stageBg)
                    FormMotionPattern.DEADLIFT -> drawDeadliftAnim(rep, flex, bodyCol, accentColor, equipCol, stageBg)
                    FormMotionPattern.BENCH_PRESS -> drawBenchAnim(rep, flex, larsen = false, bodyCol, accentColor, equipCol, stageBg)
                    FormMotionPattern.LARSEN_PRESS -> drawBenchAnim(rep, flex, larsen = true, bodyCol, accentColor, equipCol, stageBg)
                    FormMotionPattern.OVERHEAD_PRESS -> drawOverheadPressAnim(rep, flex, bodyCol, accentColor, equipCol, stageBg)
                    FormMotionPattern.ROW -> drawRowAnim(rep, flex, bodyCol, accentColor, equipCol, stageBg)
                    FormMotionPattern.PULL_UP_PULLDOWN -> drawPullUpAnim(rep, flex, bodyCol, accentColor, equipCol, stageBg)
                    FormMotionPattern.CHEST_FLY -> drawChestFlyAnim(rep, flex, bodyCol, accentColor, equipCol, stageBg)
                    FormMotionPattern.LATERAL_RAISE -> drawLateralRaiseAnim(rep, flex, bodyCol, accentColor, equipCol, stageBg)
                    FormMotionPattern.BICEP_CURL -> drawCurlAnim(rep, flex, bodyCol, accentColor, equipCol, stageBg)
                    FormMotionPattern.TRICEP_EXT -> drawTricepAnim(rep, flex, bodyCol, accentColor, equipCol, stageBg)
                    FormMotionPattern.LUNGE -> drawLungeAnim(rep, flex, bodyCol, accentColor, equipCol, stageBg)
                    FormMotionPattern.HIP_THRUST -> drawHipThrustAnim(rep, flex, bodyCol, accentColor, equipCol, stageBg)
                    FormMotionPattern.CORE_CALF -> drawCoreAnim(rep, flex, bodyCol, accentColor, equipCol, stageBg)
                }
            }
        }
    }
}

// =========================================================================
// Sculpted Muscular Athlete Stickman Drawing Primitives
// Inspired by the iconic athletic figure: bold hollow circle head,
// filled triangular trapezius wedge, sculpted almond bicep/quad/calf bellies.
// =========================================================================

private fun lerpOffset(a: Offset, b: Offset, t: Float): Offset =
    Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)

private fun DrawScope.stickBone(a: Offset, b: Offset, color: Color, widthDp: Float = 3.4f) {
    drawLine(color, a, b, strokeWidth = widthDp.dp.toPx(), cap = StrokeCap.Round)
}

/**
 * Draws a crisp stick limb with a sculpted anatomical almond/fusiform muscle belly along it.
 * Supports asymmetric muscle humps (e.g., iconic flexed bicep peak on one side of upper arm)
 * as well as balanced quad/calf spindles, plus an optional active contraction glow.
 */
private fun DrawScope.sculptedMuscleLimb(
    a: Offset,
    b: Offset,
    color: Color,
    coreWidthDp: Float = 3.2f,
    bellyStart: Float = 0.16f,
    bellyEnd: Float = 0.84f,
    bulgePosDp: Float = 3.6f,
    bulgeNegDp: Float = 3.0f,
    glowActive: Boolean = false
) {
    val dx = b.x - a.x
    val dy = b.y - a.y
    val len = hypot(dx.toDouble(), dy.toDouble()).toFloat()
    if (len < 1f) return

    // Perpendicular unit vector (+n is 90deg CCW from a->b)
    val nx = -dy / len
    val ny = dx / len

    val p0 = lerpOffset(a, b, bellyStart)
    val p1 = lerpOffset(a, b, bellyEnd)
    val mid = lerpOffset(a, b, (bellyStart + bellyEnd) * 0.5f)
    val posPx = bulgePosDp.dp.toPx()
    val negPx = bulgeNegDp.dp.toPx()

    // Soft prime-mover aura when actively firing
    if (glowActive) {
        val glowPath = Path().apply {
            moveTo(p0.x, p0.y)
            quadraticTo(mid.x + nx * (posPx + 3.dp.toPx()), mid.y + ny * (posPx + 3.dp.toPx()), p1.x, p1.y)
            quadraticTo(mid.x - nx * (negPx + 3.dp.toPx()), mid.y - ny * (negPx + 3.dp.toPx()), p0.x, p0.y)
            close()
        }
        drawPath(glowPath, color = color.copy(alpha = 0.24f), style = Fill)
    }

    // Crisp core bone line
    stickBone(a, b, color, coreWidthDp)

    // Sculpted muscle belly silhouette
    val bellyPath = Path().apply {
        moveTo(p0.x, p0.y)
        quadraticTo(mid.x + nx * posPx, mid.y + ny * posPx, p1.x, p1.y)
        quadraticTo(mid.x - nx * negPx, mid.y - ny * negPx, p0.x, p0.y)
        close()
    }
    drawPath(bellyPath, color = color, style = Fill)
}

/**
 * Draws the iconic bold hollow circular head ring with clean stage-colored interior.
 */
private fun DrawScope.athleteHead(center: Offset, color: Color, stageBg: Color, radiusDp: Float = 9.5f) {
    val r = radiusDp.dp.toPx()
    drawCircle(stageBg, r, center)
    drawCircle(color, r, center, style = Stroke(width = 3.2.dp.toPx()))
}

/**
 * Front-facing triangular trapezius / neck wedge connecting the base of the hollow head ring
 * down onto a broad athletic shoulder bar.
 */
private fun DrawScope.frontTrapeziusAndShoulders(
    headCenter: Offset,
    shoulderCenter: Offset,
    shoulderHalfWidthDp: Float,
    color: Color,
    headRadiusDp: Float = 9.5f
) {
    val neckTop = Offset(headCenter.x, headCenter.y + headRadiusDp.dp.toPx() - 0.5.dp.toPx())
    val trapHalf = (shoulderHalfWidthDp * 0.52f).dp.toPx()
    val trapPath = Path().apply {
        moveTo(neckTop.x - 1.4.dp.toPx(), neckTop.y)
        lineTo(neckTop.x + 1.4.dp.toPx(), neckTop.y)
        lineTo(shoulderCenter.x + trapHalf, shoulderCenter.y + 1.dp.toPx())
        lineTo(shoulderCenter.x - trapHalf, shoulderCenter.y + 1.dp.toPx())
        close()
    }
    drawPath(trapPath, color = color, style = Fill)

    // Crisp broad shoulder line
    val span = shoulderHalfWidthDp.dp.toPx()
    stickBone(
        Offset(shoulderCenter.x - span, shoulderCenter.y),
        Offset(shoulderCenter.x + span, shoulderCenter.y),
        color,
        widthDp = 4.2f
    )
}

/**
 * Side-profile trapezius / neck wedge tapering smoothly from the base of the head into the shoulder/upper back.
 */
private fun DrawScope.sideTrapezius(
    headCenter: Offset,
    shoulder: Offset,
    hip: Offset,
    color: Color,
    headRadiusDp: Float = 9.5f
) {
    val dx = shoulder.x - headCenter.x
    val dy = shoulder.y - headCenter.y
    val dist = hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
    val ux = dx / dist
    val uy = dy / dist
    val neckStart = Offset(headCenter.x + ux * (headRadiusDp - 0.5f).dp.toPx(), headCenter.y + uy * (headRadiusDp - 0.5f).dp.toPx())

    val tdx = shoulder.x - hip.x
    val tdy = shoulder.y - hip.y
    val tLen = hypot(tdx.toDouble(), tdy.toDouble()).toFloat().coerceAtLeast(1f)
    // Perpendicular to torso to fan out the trap wedge slightly toward upper back & clavicle
    val pnx = -tdy / tLen
    val pny = tdx / tLen

    val trapPath = Path().apply {
        moveTo(neckStart.x, neckStart.y)
        lineTo(shoulder.x + pnx * 4.5.dp.toPx(), shoulder.y + pny * 4.5.dp.toPx())
        lineTo(shoulder.x - pnx * 4.5.dp.toPx(), shoulder.y - pny * 4.5.dp.toPx())
        close()
    }
    drawPath(trapPath, color = color, style = Fill)
}

/**
 * Sculpted front-facing athletic leg: almond quad thigh + knee joint + almond calf belly + grounded foot stub.
 */
private fun DrawScope.frontMuscularLeg(
    hip: Offset,
    knee: Offset,
    ankle: Offset,
    thighColor: Color,
    calfColor: Color,
    flex: Float = 0f,
    thighGlow: Boolean = false,
    calfGlow: Boolean = false
) {
    val quadBulge = 4.2f + 1.0f * flex
    val calfBulge = 3.2f + 0.6f * flex
    sculptedMuscleLimb(
        a = hip,
        b = knee,
        color = thighColor,
        coreWidthDp = 3.2f,
        bellyStart = 0.12f,
        bellyEnd = 0.88f,
        bulgePosDp = quadBulge,
        bulgeNegDp = quadBulge * 0.9f,
        glowActive = thighGlow
    )
    sculptedMuscleLimb(
        a = knee,
        b = ankle,
        color = calfColor,
        coreWidthDp = 3.0f,
        bellyStart = 0.16f,
        bellyEnd = 0.78f,
        bulgePosDp = calfBulge,
        bulgeNegDp = calfBulge * 0.9f,
        glowActive = calfGlow
    )
}

/**
 * Grounded athletic foot stub for side-profile stances.
 */
private fun DrawScope.footStub(ankle: Offset, facingRight: Boolean, color: Color) {
    val dir = if (facingRight) 1f else -1f
    stickBone(
        Offset(ankle.x - dir * 2.dp.toPx(), ankle.y),
        Offset(ankle.x + dir * 7.5.dp.toPx(), ankle.y),
        color,
        widthDp = 3.4f
    )
}

private fun DrawScope.handGrip(p: Offset, color: Color, rDp: Float = 3.6f) {
    drawCircle(color, rDp.dp.toPx(), p)
}

private fun DrawScope.barbellPlate(p: Offset, accent: Color, equip: Color) {
    drawCircle(accent.copy(alpha = 0.22f), 14.5.dp.toPx(), p)
    drawCircle(equip, 9.8.dp.toPx(), p, style = Stroke(width = 3.5.dp.toPx()))
    drawCircle(accent, 3.2.dp.toPx(), p)
}

private fun DrawScope.dumbbellIcon(p: Offset, accent: Color, equip: Color) {
    drawCircle(accent.copy(alpha = 0.22f), 8.5.dp.toPx(), p)
    drawCircle(equip, 5.5.dp.toPx(), p)
    drawCircle(accent, 2.2.dp.toPx(), p)
}

// =========================================================================
// 14 Detailed Movement Animations
// =========================================================================

private fun DrawScope.drawSquatAnim(rep: Float, flex: Float, body: Color, accent: Color, equip: Color, stageBg: Color) {
    val cx = size.width * 0.50f
    val floor = size.height * 0.86f
    val ankle = Offset(cx, floor)
    val knee = Offset(cx + (6f + 24f * rep).dp.toPx(), floor - (39f - 6f * rep).dp.toPx())
    val hip = Offset(cx - (6f + 25f * rep).dp.toPx(), floor - (80f - 39f * rep).dp.toPx())
    val shoulder = Offset(hip.x + (11f + 15f * rep).dp.toPx(), hip.y - (39f - 6f * rep).dp.toPx())
    val hd = Offset(shoulder.x + 5.dp.toPx(), shoulder.y - 16.dp.toPx())
    val elbow = Offset(shoulder.x - 10.dp.toPx(), shoulder.y + 15.dp.toPx())
    val barPos = Offset(shoulder.x - 5.dp.toPx(), shoulder.y - 1.dp.toPx())

    // Calf + foot
    sculptedMuscleLimb(knee, ankle, body, coreWidthDp = 3.2f, bellyStart = 0.16f, bellyEnd = 0.78f, bulgePosDp = 2.6f, bulgeNegDp = 3.6f)
    footStub(ankle, facingRight = true, color = body)

    // Prime mover: sculpted Quad / Glute thigh flexing with rep
    sculptedMuscleLimb(
        hip, knee, accent,
        coreWidthDp = 3.6f,
        bellyStart = 0.10f,
        bellyEnd = 0.88f,
        bulgePosDp = 5.4f + 1.4f * flex,
        bulgeNegDp = 4.2f + 0.8f * flex,
        glowActive = true
    )

    // Athletic torso & side trapezius
    sculptedMuscleLimb(hip, shoulder, body, coreWidthDp = 4.0f, bellyStart = 0.35f, bellyEnd = 0.92f, bulgePosDp = 3.6f, bulgeNegDp = 2.6f)
    sideTrapezius(hd, shoulder, hip, body)

    // Arm gripping barbell on upper back
    sculptedMuscleLimb(shoulder, elbow, body, coreWidthDp = 3.0f, bellyStart = 0.18f, bellyEnd = 0.82f, bulgePosDp = 3.2f, bulgeNegDp = 2.0f)
    stickBone(elbow, barPos, body, 3.0f)

    athleteHead(hd, body, stageBg)
    barbellPlate(barPos, accent, equip)
}

private fun DrawScope.drawDeadliftAnim(rep: Float, flex: Float, body: Color, accent: Color, equip: Color, stageBg: Color) {
    val cx = size.width * 0.50f
    val floor = size.height * 0.86f
    val ankle = Offset(cx, floor)
    val knee = Offset(cx + (4f + 12f * rep).dp.toPx(), floor - (37f - 4f * rep).dp.toPx())
    val hip = Offset(cx - (5f + 26f * rep).dp.toPx(), floor - (78f - 19f * rep).dp.toPx())
    val shoulder = Offset(hip.x + (8f + 35f * rep).dp.toPx(), hip.y - (41f - 23f * rep).dp.toPx())
    val barPos = Offset(cx + 13.dp.toPx(), floor - (56f - 40f * rep).dp.toPx())
    val elbow = lerpOffset(shoulder, barPos, 0.48f)
    val hd = Offset(shoulder.x + (5f + 9f * rep).dp.toPx(), shoulder.y - (15f - 5f * rep).dp.toPx())

    // Calf + foot
    sculptedMuscleLimb(knee, ankle, body, coreWidthDp = 3.2f, bellyStart = 0.16f, bellyEnd = 0.78f, bulgePosDp = 2.4f, bulgeNegDp = 3.6f)
    footStub(ankle, facingRight = true, color = body)

    // Prime mover 1: Hamstrings & Glutes
    sculptedMuscleLimb(
        hip, knee, accent,
        coreWidthDp = 3.6f,
        bellyStart = 0.10f,
        bellyEnd = 0.88f,
        bulgePosDp = 4.6f + 1.0f * flex,
        bulgeNegDp = 5.2f + 1.2f * flex,
        glowActive = true
    )

    // Prime mover 2: Erectors / Posterior Chain / Upper Back
    sculptedMuscleLimb(
        hip, shoulder, accent,
        coreWidthDp = 4.0f,
        bellyStart = 0.20f,
        bellyEnd = 0.90f,
        bulgePosDp = 3.6f + 0.8f * flex,
        bulgeNegDp = 3.8f + 0.8f * flex,
        glowActive = true
    )
    sideTrapezius(hd, shoulder, hip, body)

    // Locked-out pulling arm
    sculptedMuscleLimb(shoulder, elbow, body, coreWidthDp = 3.0f, bellyStart = 0.16f, bellyEnd = 0.84f, bulgePosDp = 3.0f, bulgeNegDp = 2.4f)
    stickBone(elbow, barPos, body, 3.0f)

    athleteHead(hd, body, stageBg)
    barbellPlate(barPos, accent, equip)
}

private fun DrawScope.drawBenchAnim(rep: Float, flex: Float, larsen: Boolean, body: Color, accent: Color, equip: Color, stageBg: Color) {
    val cx = size.width * 0.50f
    val benchY = size.height * 0.69f
    // Bench pad & legs
    drawRect(equip.copy(alpha = 0.45f), Offset(cx - 58.dp.toPx(), benchY), Size(106.dp.toPx(), 7.dp.toPx()))
    stickBone(Offset(cx - 46.dp.toPx(), benchY + 7.dp.toPx()), Offset(cx - 46.dp.toPx(), size.height * 0.86f), equip, 3.4f)
    stickBone(Offset(cx + 38.dp.toPx(), benchY + 7.dp.toPx()), Offset(cx + 38.dp.toPx(), size.height * 0.86f), equip, 3.4f)

    val hd = Offset(cx - 46.dp.toPx(), benchY - 11.dp.toPx())
    val shoulder = Offset(cx - 24.dp.toPx(), benchY - 6.dp.toPx())
    val hip = Offset(cx + 18.dp.toPx(), benchY - 6.dp.toPx())
    val knee = if (larsen) Offset(cx + 52.dp.toPx(), benchY - 14.dp.toPx()) else Offset(cx + 44.dp.toPx(), benchY + 3.dp.toPx())
    val foot = if (larsen) Offset(cx + 82.dp.toPx(), benchY - 16.dp.toPx()) else Offset(cx + 48.dp.toPx(), size.height * 0.86f)
    val barY = benchY - (52f - 34f * rep).dp.toPx()
    val hand = Offset(shoulder.x + (6f * rep).dp.toPx(), barY)
    val elbow = Offset(shoulder.x + (5f + 11f * rep).dp.toPx(), (shoulder.y + hand.y) * 0.5f + (10f * rep).dp.toPx())

    // Sculpted legs (elevated for Larsen Press, planted for standard Bench)
    sculptedMuscleLimb(hip, knee, body, coreWidthDp = 3.2f, bellyStart = 0.14f, bellyEnd = 0.86f, bulgePosDp = 4.2f, bulgeNegDp = 3.4f)
    sculptedMuscleLimb(knee, foot, body, coreWidthDp = 3.0f, bellyStart = 0.18f, bellyEnd = 0.78f, bulgePosDp = 2.6f, bulgeNegDp = 3.2f)
    if (!larsen) footStub(foot, facingRight = true, color = body)

    // Athletic torso with flexed chest contour
    sculptedMuscleLimb(hip, shoulder, accent, coreWidthDp = 4.0f, bellyStart = 0.45f, bellyEnd = 0.94f, bulgePosDp = 2.0f, bulgeNegDp = 5.2f + 1.2f * flex, glowActive = true)
    sideTrapezius(hd, shoulder, hip, body)

    // Pressing arm (sculpted tricep/bicep + crisp forearm)
    sculptedMuscleLimb(shoulder, elbow, accent, coreWidthDp = 3.2f, bellyStart = 0.16f, bellyEnd = 0.84f, bulgePosDp = 3.8f + 1.0f * flex, bulgeNegDp = 3.4f + 0.8f * flex, glowActive = true)
    stickBone(elbow, hand, accent, 3.4f)

    athleteHead(hd, body, stageBg)
    barbellPlate(hand, accent, equip)
}

private fun DrawScope.drawOverheadPressAnim(rep: Float, flex: Float, body: Color, accent: Color, equip: Color, stageBg: Color) {
    val cx = size.width * 0.50f
    val floor = size.height * 0.87f
    val hip = Offset(cx, floor - 56.dp.toPx())
    val shoulderCenter = Offset(cx, hip.y - 36.dp.toPx())
    val hd = Offset(cx, shoulderCenter.y - 16.dp.toPx())
    val shoulderSpan = 16f

    // Sculpted front-facing muscular legs (quads + calves)
    frontMuscularLeg(hip, Offset(cx - 11.dp.toPx(), floor - 28.dp.toPx()), Offset(cx - 12.dp.toPx(), floor), body, body)
    frontMuscularLeg(hip, Offset(cx + 11.dp.toPx(), floor - 28.dp.toPx()), Offset(cx + 12.dp.toPx(), floor), body, body)

    // Iconic front spine + triangular trap wedge + shoulder bar
    stickBone(hip, shoulderCenter, body, 4.2f)
    frontTrapeziusAndShoulders(hd, shoulderCenter, shoulderSpan, body)

    val pressLift = 1f - rep // 0 = racked, 1 = locked overhead
    val barY = shoulderCenter.y - (5f + 36f * pressLift).dp.toPx()
    val leftShoulder = Offset(cx - shoulderSpan.dp.toPx(), shoulderCenter.y)
    val rightShoulder = Offset(cx + shoulderSpan.dp.toPx(), shoulderCenter.y)
    val leftHand = Offset(cx - 28.dp.toPx(), barY)
    val rightHand = Offset(cx + 28.dp.toPx(), barY)
    val leftElbow = Offset(cx - (30f - 3f * pressLift).dp.toPx(), shoulderCenter.y + (9f - 20f * pressLift).dp.toPx())
    val rightElbow = Offset(cx + (30f - 3f * pressLift).dp.toPx(), shoulderCenter.y + (9f - 20f * pressLift).dp.toPx())

    // Prime movers: sculpted upper arms with flexing bicep/delt bellies + crisp forearms
    sculptedMuscleLimb(leftShoulder, leftElbow, accent, coreWidthDp = 3.2f, bellyStart = 0.14f, bellyEnd = 0.86f, bulgePosDp = 1.6f, bulgeNegDp = 4.6f + 1.2f * flex, glowActive = true)
    sculptedMuscleLimb(rightShoulder, rightElbow, accent, coreWidthDp = 3.2f, bellyStart = 0.14f, bellyEnd = 0.86f, bulgePosDp = 4.6f + 1.2f * flex, bulgeNegDp = 1.6f, glowActive = true)
    stickBone(leftElbow, leftHand, accent, 3.4f)
    stickBone(rightElbow, rightHand, accent, 3.4f)

    // Barbell
    stickBone(Offset(cx - 50.dp.toPx(), barY), Offset(cx + 50.dp.toPx(), barY), equip, 3.4f)
    barbellPlate(Offset(cx - 43.dp.toPx(), barY), accent, equip)
    barbellPlate(Offset(cx + 43.dp.toPx(), barY), accent, equip)

    athleteHead(hd, body, stageBg)
}

private fun DrawScope.drawRowAnim(rep: Float, flex: Float, body: Color, accent: Color, equip: Color, stageBg: Color) {
    val cx = size.width * 0.50f
    val floor = size.height * 0.86f
    val ankle = Offset(cx - 12.dp.toPx(), floor)
    val knee = Offset(cx - 2.dp.toPx(), floor - 35.dp.toPx())
    val hip = Offset(cx - 22.dp.toPx(), floor - 68.dp.toPx())
    val shoulder = Offset(cx + 20.dp.toPx(), floor - 76.dp.toPx())
    val hd = Offset(shoulder.x + 15.dp.toPx(), shoulder.y - 7.dp.toPx())

    val pull = rep // 0 = hanging, 1 = rowed to torso
    val hand = Offset(shoulder.x - (11f * pull).dp.toPx(), shoulder.y + (46f - 29f * pull).dp.toPx())
    val elbow = Offset(shoulder.x - (22f * pull).dp.toPx(), shoulder.y + (23f - 28f * pull).dp.toPx())

    // Sculpted athletic stance leg
    sculptedMuscleLimb(knee, ankle, body, coreWidthDp = 3.2f, bellyStart = 0.16f, bellyEnd = 0.78f, bulgePosDp = 2.4f, bulgeNegDp = 3.5f)
    footStub(ankle, facingRight = true, color = body)
    sculptedMuscleLimb(hip, knee, body, coreWidthDp = 3.4f, bellyStart = 0.12f, bellyEnd = 0.88f, bulgePosDp = 4.4f, bulgeNegDp = 3.8f)

    // Prime mover: sculpted upper back / lats + side trap wedge
    sculptedMuscleLimb(hip, shoulder, accent, coreWidthDp = 4.2f, bellyStart = 0.22f, bellyEnd = 0.92f, bulgePosDp = 4.8f + 1.2f * flex, bulgeNegDp = 2.8f, glowActive = true)
    sideTrapezius(hd, shoulder, hip, body)

    // Sculpted pulling arm (flexing bicep + forearm)
    sculptedMuscleLimb(shoulder, elbow, accent, coreWidthDp = 3.2f, bellyStart = 0.16f, bellyEnd = 0.84f, bulgePosDp = 4.2f + 1.0f * flex, bulgeNegDp = 2.2f, glowActive = true)
    stickBone(elbow, hand, body, 3.2f)

    athleteHead(hd, body, stageBg)
    barbellPlate(hand, accent, equip)
}

private fun DrawScope.drawPullUpAnim(rep: Float, flex: Float, body: Color, accent: Color, equip: Color, stageBg: Color) {
    val cx = size.width * 0.50f
    val barY = size.height * 0.14f
    stickBone(Offset(cx - 64.dp.toPx(), barY), Offset(cx + 64.dp.toPx(), barY), equip, 4.0f)

    val pull = rep // 0 = dead hang, 1 = chin above bar
    val shoulderY = barY + (46f - 28f * pull).dp.toPx()
    val hipY = shoulderY + 35.dp.toPx()
    val shoulderCenter = Offset(cx, shoulderY)
    val hip = Offset(cx, hipY)
    val hd = Offset(cx, shoulderY - 15.dp.toPx())
    val shoulderSpan = 16f

    val leftShoulder = Offset(cx - shoulderSpan.dp.toPx(), shoulderY)
    val rightShoulder = Offset(cx + shoulderSpan.dp.toPx(), shoulderY)
    val leftHand = Offset(cx - 34.dp.toPx(), barY)
    val rightHand = Offset(cx + 34.dp.toPx(), barY)
    val leftElbow = Offset(cx - (32f + 11f * pull).dp.toPx(), (barY + shoulderY) * 0.5f + (10f * pull).dp.toPx())
    val rightElbow = Offset(cx + (32f + 11f * pull).dp.toPx(), (barY + shoulderY) * 0.5f + (10f * pull).dp.toPx())

    // Sculpted hanging legs (quads + calves)
    frontMuscularLeg(hip, Offset(cx - 9.dp.toPx(), hipY + 22.dp.toPx()), Offset(cx - 8.dp.toPx(), hipY + 42.dp.toPx()), body, body)
    frontMuscularLeg(hip, Offset(cx + 9.dp.toPx(), hipY + 22.dp.toPx()), Offset(cx + 8.dp.toPx(), hipY + 42.dp.toPx()), body, body)

    // Prime mover: V-taper lats / spine + trap wedge
    sculptedMuscleLimb(hip, shoulderCenter, accent, coreWidthDp = 4.2f, bellyStart = 0.25f, bellyEnd = 0.92f, bulgePosDp = 5.0f + 1.2f * flex, bulgeNegDp = 5.0f + 1.2f * flex, glowActive = true)
    frontTrapeziusAndShoulders(hd, shoulderCenter, shoulderSpan, accent)

    // Sculpted flexing biceps + forearms gripping bar
    sculptedMuscleLimb(leftShoulder, leftElbow, accent, coreWidthDp = 3.2f, bellyStart = 0.14f, bellyEnd = 0.86f, bulgePosDp = 1.6f, bulgeNegDp = 4.6f + 1.2f * flex, glowActive = true)
    sculptedMuscleLimb(rightShoulder, rightElbow, accent, coreWidthDp = 3.2f, bellyStart = 0.14f, bellyEnd = 0.86f, bulgePosDp = 4.6f + 1.2f * flex, bulgeNegDp = 1.6f, glowActive = true)
    stickBone(leftElbow, leftHand, body, 3.2f)
    stickBone(rightElbow, rightHand, body, 3.2f)
    handGrip(leftHand, accent, 3.6f)
    handGrip(rightHand, accent, 3.6f)

    athleteHead(hd, body, stageBg)
}

private fun DrawScope.drawChestFlyAnim(rep: Float, flex: Float, body: Color, accent: Color, equip: Color, stageBg: Color) {
    val cx = size.width * 0.50f
    val floor = size.height * 0.87f
    // Cable towers on left & right
    stickBone(Offset(size.width * 0.11f, size.height * 0.12f), Offset(size.width * 0.11f, floor), equip, 3.6f)
    stickBone(Offset(size.width * 0.89f, size.height * 0.12f), Offset(size.width * 0.89f, floor), equip, 3.6f)

    // Iconic front-view muscular athlete
    val hip = Offset(cx, floor - 54.dp.toPx())
    val shoulderY = hip.y - 36.dp.toPx()
    val shoulderCenter = Offset(cx, shoulderY)
    val hd = Offset(cx, shoulderY - 16.dp.toPx())
    val shoulderSpan = 16f

    frontMuscularLeg(hip, Offset(cx - 12.dp.toPx(), floor - 27.dp.toPx()), Offset(cx - 13.dp.toPx(), floor), body, body)
    frontMuscularLeg(hip, Offset(cx + 12.dp.toPx(), floor - 27.dp.toPx()), Offset(cx + 13.dp.toPx(), floor), body, body)

    // Sculpted chest / spine + triangular trap wedge
    sculptedMuscleLimb(hip, shoulderCenter, accent, coreWidthDp = 4.2f, bellyStart = 0.45f, bellyEnd = 0.94f, bulgePosDp = 5.4f + 1.4f * flex, bulgeNegDp = 5.4f + 1.4f * flex, glowActive = true)
    frontTrapeziusAndShoulders(hd, shoulderCenter, shoulderSpan, body)

    val squeeze = rep // 0 = wide stretch, 1 = hands meet at center
    val reach = (54f - 44f * squeeze).dp.toPx()
    val leftShoulder = Offset(cx - shoulderSpan.dp.toPx(), shoulderY)
    val rightShoulder = Offset(cx + shoulderSpan.dp.toPx(), shoulderY)
    val leftHand = Offset(cx - reach, shoulderY + (6f + 12f * squeeze).dp.toPx())
    val rightHand = Offset(cx + reach, shoulderY + (6f + 12f * squeeze).dp.toPx())
    val leftElbow = lerpOffset(leftShoulder, leftHand, 0.52f) + Offset(-4.dp.toPx(), 4.dp.toPx())
    val rightElbow = lerpOffset(rightShoulder, rightHand, 0.52f) + Offset(4.dp.toPx(), 4.dp.toPx())

    // Cables from towers to handles
    stickBone(Offset(size.width * 0.11f, shoulderY), leftHand, equip.copy(alpha = 0.65f), 2.0f)
    stickBone(Offset(size.width * 0.89f, shoulderY), rightHand, equip.copy(alpha = 0.65f), 2.0f)

    // Sculpted upper arms + forearms sweeping inward
    sculptedMuscleLimb(leftShoulder, leftElbow, accent, coreWidthDp = 3.2f, bellyStart = 0.14f, bellyEnd = 0.86f, bulgePosDp = 1.4f, bulgeNegDp = 4.2f + 1.0f * flex, glowActive = true)
    sculptedMuscleLimb(rightShoulder, rightElbow, accent, coreWidthDp = 3.2f, bellyStart = 0.14f, bellyEnd = 0.86f, bulgePosDp = 4.2f + 1.0f * flex, bulgeNegDp = 1.4f, glowActive = true)
    stickBone(leftElbow, leftHand, accent, 3.2f)
    stickBone(rightElbow, rightHand, accent, 3.2f)
    handGrip(leftHand, accent, 4.2f)
    handGrip(rightHand, accent, 4.2f)

    athleteHead(hd, body, stageBg)
}

private fun DrawScope.drawLateralRaiseAnim(rep: Float, flex: Float, body: Color, accent: Color, equip: Color, stageBg: Color) {
    val cx = size.width * 0.50f
    val floor = size.height * 0.87f
    val hip = Offset(cx, floor - 54.dp.toPx())
    val shoulderY = hip.y - 36.dp.toPx()
    val shoulderCenter = Offset(cx, shoulderY)
    val hd = Offset(cx, shoulderY - 16.dp.toPx())
    val shoulderSpan = 16f

    frontMuscularLeg(hip, Offset(cx - 11.dp.toPx(), floor - 27.dp.toPx()), Offset(cx - 12.dp.toPx(), floor), body, body)
    frontMuscularLeg(hip, Offset(cx + 11.dp.toPx(), floor - 27.dp.toPx()), Offset(cx + 12.dp.toPx(), floor), body, body)
    stickBone(hip, shoulderCenter, body, 4.2f)
    frontTrapeziusAndShoulders(hd, shoulderCenter, shoulderSpan, accent)

    val angle = (12f + 78f * rep) * (PI.toFloat() / 180f)
    val upperLen = 22.dp.toPx()
    val foreLen = 20.dp.toPx()
    val leftShoulder = Offset(cx - shoulderSpan.dp.toPx(), shoulderY)
    val rightShoulder = Offset(cx + shoulderSpan.dp.toPx(), shoulderY)
    val lElbow = Offset(leftShoulder.x - sin(angle) * upperLen, leftShoulder.y + cos(angle) * upperLen)
    val rElbow = Offset(rightShoulder.x + sin(angle) * upperLen, rightShoulder.y + cos(angle) * upperLen)
    val lHand = Offset(lElbow.x - sin(angle - 0.12f) * foreLen, lElbow.y + cos(angle - 0.12f) * foreLen)
    val rHand = Offset(rElbow.x + sin(angle - 0.12f) * foreLen, rElbow.y + cos(angle - 0.12f) * foreLen)

    // Sculpted delts/upper arms raising outward
    sculptedMuscleLimb(leftShoulder, lElbow, accent, coreWidthDp = 3.2f, bellyStart = 0.08f, bellyEnd = 0.84f, bulgePosDp = 1.6f, bulgeNegDp = 4.6f + 1.2f * flex, glowActive = true)
    sculptedMuscleLimb(rightShoulder, rElbow, accent, coreWidthDp = 3.2f, bellyStart = 0.08f, bellyEnd = 0.84f, bulgePosDp = 4.6f + 1.2f * flex, bulgeNegDp = 1.6f, glowActive = true)
    stickBone(lElbow, lHand, accent, 3.2f)
    stickBone(rElbow, rHand, accent, 3.2f)
    dumbbellIcon(lHand, accent, equip)
    dumbbellIcon(rHand, accent, equip)

    athleteHead(hd, body, stageBg)
}

private fun DrawScope.drawCurlAnim(rep: Float, flex: Float, body: Color, accent: Color, equip: Color, stageBg: Color) {
    val cx = size.width * 0.50f
    val floor = size.height * 0.87f
    val hip = Offset(cx, floor - 55.dp.toPx())
    val shoulder = Offset(cx, hip.y - 37.dp.toPx())
    val elbow = Offset(cx + 3.dp.toPx(), shoulder.y + 24.dp.toPx())
    val hd = Offset(cx, shoulder.y - 16.dp.toPx())

    // Standing sculpted side-view legs (quads + calves)
    frontMuscularLeg(hip, Offset(cx - 5.dp.toPx(), floor - 27.dp.toPx()), Offset(cx - 6.dp.toPx(), floor), body, body)
    frontMuscularLeg(hip, Offset(cx + 5.dp.toPx(), floor - 27.dp.toPx()), Offset(cx + 6.dp.toPx(), floor), body, body)
    footStub(Offset(cx + 6.dp.toPx(), floor), facingRight = true, color = body)

    // Athletic torso + side trapezius
    sculptedMuscleLimb(hip, shoulder, body, coreWidthDp = 4.0f, bellyStart = 0.35f, bellyEnd = 0.92f, bulgePosDp = 3.4f, bulgeNegDp = 2.6f)
    sideTrapezius(hd, shoulder, hip, body)

    // Prime mover: ICONIC FLEXING BICEP PEAK bulging forward as rep approaches peak contraction!
    sculptedMuscleLimb(
        shoulder, elbow, accent,
        coreWidthDp = 3.2f,
        bellyStart = 0.14f,
        bellyEnd = 0.86f,
        bulgePosDp = 4.4f + 2.4f * flex,
        bulgeNegDp = 1.8f,
        glowActive = true
    )

    // Forearm curls from hanging down (+85°) up to shoulder (-55°)
    val deg = 85f - 140f * rep
    val rad = deg * (PI.toFloat() / 180f)
    val hand = Offset(elbow.x + cos(rad) * 26.dp.toPx(), elbow.y + sin(rad) * 26.dp.toPx())
    sculptedMuscleLimb(elbow, hand, accent, coreWidthDp = 3.2f, bellyStart = 0.10f, bellyEnd = 0.65f, bulgePosDp = 2.6f, bulgeNegDp = 2.2f, glowActive = true)
    dumbbellIcon(hand, accent, equip)

    athleteHead(hd, body, stageBg)
}

private fun DrawScope.drawTricepAnim(rep: Float, flex: Float, body: Color, accent: Color, equip: Color, stageBg: Color) {
    val cx = size.width * 0.50f
    val floor = size.height * 0.87f
    val hip = Offset(cx - 8.dp.toPx(), floor - 54.dp.toPx())
    val shoulder = Offset(cx - 4.dp.toPx(), hip.y - 36.dp.toPx())
    val elbow = Offset(cx + 4.dp.toPx(), shoulder.y + 23.dp.toPx())
    val hd = Offset(shoulder.x + 2.dp.toPx(), shoulder.y - 16.dp.toPx())

    // Standing sculpted legs
    frontMuscularLeg(hip, Offset(cx - 10.dp.toPx(), floor - 27.dp.toPx()), Offset(cx - 11.dp.toPx(), floor), body, body)
    footStub(Offset(cx - 11.dp.toPx(), floor), facingRight = true, color = body)

    // Torso & side trapezius
    sculptedMuscleLimb(hip, shoulder, body, coreWidthDp = 4.0f, bellyStart = 0.35f, bellyEnd = 0.92f, bulgePosDp = 3.4f, bulgeNegDp = 2.6f)
    sideTrapezius(hd, shoulder, hip, body)

    // Prime mover: posterior tricep horseshoe belly flexing on back of upper arm
    sculptedMuscleLimb(
        shoulder, elbow, accent,
        coreWidthDp = 3.2f,
        bellyStart = 0.14f,
        bellyEnd = 0.84f,
        bulgePosDp = 2.0f,
        bulgeNegDp = 4.6f + 2.2f * flex,
        glowActive = true
    )

    // Cable pushdown: forearm extends from -40° down to +85°
    val deg = -40f + 125f * rep
    val rad = deg * (PI.toFloat() / 180f)
    val hand = Offset(elbow.x + cos(rad) * 26.dp.toPx(), elbow.y + sin(rad) * 26.dp.toPx())
    stickBone(Offset(cx + 36.dp.toPx(), size.height * 0.12f), hand, equip.copy(alpha = 0.65f), 2.0f)
    stickBone(elbow, hand, accent, 3.4f)
    handGrip(hand, accent, 4.2f)

    athleteHead(hd, body, stageBg)
}

private fun DrawScope.drawLungeAnim(rep: Float, flex: Float, body: Color, accent: Color, equip: Color, stageBg: Color) {
    val cx = size.width * 0.50f
    val floor = size.height * 0.86f
    val drop = 27f * rep
    val hip = Offset(cx, floor - (68f - drop).dp.toPx())
    val shoulder = Offset(cx + 4.dp.toPx(), hip.y - 36.dp.toPx())
    val hd = Offset(shoulder.x + 1.dp.toPx(), shoulder.y - 16.dp.toPx())
    val frontFoot = Offset(cx + 30.dp.toPx(), floor)
    val frontKnee = Offset(cx + (23f + 10f * rep).dp.toPx(), floor - (36f - 4f * rep).dp.toPx())
    val rearFoot = Offset(cx - 34.dp.toPx(), floor)
    val rearKnee = Offset(cx - 19.dp.toPx(), floor - (34f - 25f * rep).dp.toPx())
    val hand = Offset(shoulder.x + 2.dp.toPx(), hip.y + 12.dp.toPx())
    val elbow = lerpOffset(shoulder, hand, 0.50f)

    // Rear leg (sculpted quad + calf)
    sculptedMuscleLimb(hip, rearKnee, body, coreWidthDp = 3.2f, bellyStart = 0.12f, bellyEnd = 0.88f, bulgePosDp = 4.2f, bulgeNegDp = 3.4f)
    sculptedMuscleLimb(rearKnee, rearFoot, body, coreWidthDp = 3.0f, bellyStart = 0.16f, bellyEnd = 0.78f, bulgePosDp = 2.4f, bulgeNegDp = 3.2f)
    footStub(rearFoot, facingRight = true, color = body)

    // Prime mover: Front driving quad & glute + sculpted calf
    sculptedMuscleLimb(
        hip, frontKnee, accent,
        coreWidthDp = 3.6f,
        bellyStart = 0.10f,
        bellyEnd = 0.88f,
        bulgePosDp = 5.4f + 1.4f * flex,
        bulgeNegDp = 4.2f + 0.8f * flex,
        glowActive = true
    )
    sculptedMuscleLimb(frontKnee, frontFoot, body, coreWidthDp = 3.2f, bellyStart = 0.16f, bellyEnd = 0.78f, bulgePosDp = 2.6f, bulgeNegDp = 3.5f)
    footStub(frontFoot, facingRight = true, color = body)

    // Athletic torso, trap wedge, and dumbbell-holding arm
    sculptedMuscleLimb(hip, shoulder, body, coreWidthDp = 4.0f, bellyStart = 0.35f, bellyEnd = 0.92f, bulgePosDp = 3.4f, bulgeNegDp = 2.6f)
    sideTrapezius(hd, shoulder, hip, body)
    sculptedMuscleLimb(shoulder, elbow, body, coreWidthDp = 3.0f, bellyStart = 0.16f, bellyEnd = 0.84f, bulgePosDp = 3.2f, bulgeNegDp = 2.2f)
    stickBone(elbow, hand, body, 3.0f)
    dumbbellIcon(hand, accent, equip)

    athleteHead(hd, body, stageBg)
}

private fun DrawScope.drawHipThrustAnim(rep: Float, flex: Float, body: Color, accent: Color, equip: Color, stageBg: Color) {
    val cx = size.width * 0.50f
    val floor = size.height * 0.86f
    val benchX = cx - 46.dp.toPx()
    drawRect(equip.copy(alpha = 0.45f), Offset(benchX - 18.dp.toPx(), floor - 36.dp.toPx()), Size(22.dp.toPx(), 36.dp.toPx()))
    val shoulder = Offset(benchX + 5.dp.toPx(), floor - 38.dp.toPx())
    val hip = Offset(cx, floor - (15f + 26f * rep).dp.toPx())
    val knee = Offset(cx + 36.dp.toPx(), floor - 36.dp.toPx())
    val foot = Offset(cx + 38.dp.toPx(), floor)
    val hd = Offset(shoulder.x - 13.dp.toPx(), shoulder.y - 10.dp.toPx())

    // Sculpted calf + foot
    sculptedMuscleLimb(knee, foot, body, coreWidthDp = 3.2f, bellyStart = 0.16f, bellyEnd = 0.78f, bulgePosDp = 2.4f, bulgeNegDp = 3.5f)
    footStub(foot, facingRight = true, color = body)

    // Prime mover: sculpted glute / posterior chain & thigh driving upward
    sculptedMuscleLimb(
        shoulder, hip, accent,
        coreWidthDp = 4.0f,
        bellyStart = 0.25f,
        bellyEnd = 0.94f,
        bulgePosDp = 3.2f,
        bulgeNegDp = 5.4f + 1.4f * flex,
        glowActive = true
    )
    sculptedMuscleLimb(
        hip, knee, accent,
        coreWidthDp = 3.6f,
        bellyStart = 0.10f,
        bellyEnd = 0.88f,
        bulgePosDp = 4.8f + 1.2f * flex,
        bulgeNegDp = 4.6f + 1.0f * flex,
        glowActive = true
    )
    sideTrapezius(hd, shoulder, hip, body)

    athleteHead(hd, body, stageBg)
    barbellPlate(hip, accent, equip)
}

private fun DrawScope.drawCoreAnim(rep: Float, flex: Float, body: Color, accent: Color, equip: Color, stageBg: Color) {
    val cx = size.width * 0.50f
    val floor = size.height * 0.85f
    val foot = Offset(cx - 50.dp.toPx(), floor)
    val knee = Offset(cx - 28.dp.toPx(), floor - 14.dp.toPx())
    val hip = Offset(cx - 8.dp.toPx(), floor - (28f + 12f * rep).dp.toPx())
    val shoulder = Offset(cx + (25f + 14f * rep).dp.toPx(), floor - (28f - 6f * rep).dp.toPx())
    val hand = Offset(shoulder.x + (15f + 18f * rep).dp.toPx(), floor)
    val elbow = lerpOffset(shoulder, hand, 0.48f)
    val hd = Offset(shoulder.x + 12.dp.toPx(), shoulder.y - 12.dp.toPx())

    // Sculpted lower body
    sculptedMuscleLimb(knee, foot, body, coreWidthDp = 3.0f, bellyStart = 0.16f, bellyEnd = 0.78f, bulgePosDp = 2.8f, bulgeNegDp = 2.4f)
    sculptedMuscleLimb(hip, knee, body, coreWidthDp = 3.2f, bellyStart = 0.14f, bellyEnd = 0.86f, bulgePosDp = 4.0f, bulgeNegDp = 3.2f)

    // Prime mover: sculpted core / abdominal wall
    sculptedMuscleLimb(
        hip, shoulder, accent,
        coreWidthDp = 4.2f,
        bellyStart = 0.14f,
        bellyEnd = 0.88f,
        bulgePosDp = 4.2f + 1.2f * flex,
        bulgeNegDp = 4.0f + 1.0f * flex,
        glowActive = true
    )
    sideTrapezius(hd, shoulder, hip, body)

    // Extended arm rolling wheel
    sculptedMuscleLimb(shoulder, elbow, body, coreWidthDp = 3.0f, bellyStart = 0.16f, bellyEnd = 0.84f, bulgePosDp = 3.2f, bulgeNegDp = 2.2f)
    stickBone(elbow, hand, body, 3.0f)

    athleteHead(hd, body, stageBg)
    drawCircle(equip, 7.5.dp.toPx(), hand, style = Stroke(3.2.dp.toPx()))
    drawCircle(accent, 2.5.dp.toPx(), hand)
}
