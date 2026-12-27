package dev.bezh.zamer.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.bezh.zamer.R
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private const val LiftStart = 3.6f

@Composable
internal fun HeightGuideDialog(hidden: Boolean, onDismiss: (hide: Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val time = remember { Animatable(0f) }
    var replay by remember { mutableIntStateOf(0) }
    val lifting by remember { derivedStateOf { time.value >= LiftStart } }
    LaunchedEffect(replay) {
        time.snapTo(0f)
        time.animateTo(8f, tween(8000, easing = LinearEasing))
    }
    Dialog(onDismissRequest = { onDismiss(false) }) {
        Surface(
            modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
            shape = RoundedCornerShape(32.dp),
            color = colors.surfaceContainerHigh,
        ) {
            Column(Modifier.padding(20.dp)) {
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    Text(stringResource(R.string.height_guide), style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(16.dp))
                    Canvas(Modifier.fillMaxWidth().aspectRatio(360f / 220f).clip(RoundedCornerShape(24.dp))) {
                        scale(size.width / 360f, pivot = Offset.Zero) { scene(time.value, colors) }
                    }
                    GuideStep(1, stringResource(R.string.height_floor_step), !lifting)
                    GuideStep(2, stringResource(R.string.height_top_step), lifting)
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { replay++ }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        FitText(stringResource(R.string.height_replay), style = MaterialTheme.typography.labelLarge)
                    }
                    Button(onClick = { onDismiss(false) }, modifier = Modifier.weight(1f)) {
                        FitText(stringResource(R.string.height_done), style = MaterialTheme.typography.labelLarge)
                    }
                }
                if (!hidden) {
                    TextButton(onClick = { onDismiss(true) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.height_hide))
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideStep(number: Int, text: String, active: Boolean) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier.size(28.dp).background(if (active) colors.primary else colors.surfaceContainerHighest, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(number.toString(), color = if (active) colors.onPrimary else colors.onSurface)
        }
        Text(text, style = MaterialTheme.typography.bodyMedium, color = if (active) colors.onSurface else colors.onSurfaceVariant)
    }
}

private fun Float.phase(from: Float, to: Float) =
    FastOutSlowInEasing.transform(((this - from) / (to - from)).coerceIn(0f, 1f))

private val origin = Offset(146f, 184f)
private val wall = Offset(299f, 184f)
private val target = Offset(299f, 37f)

private fun DrawScope.scene(t: Float, c: ColorScheme) {
    val lower = 1f - t.phase(0f, 1.1f)
    val tilt = t.phase(LiftStart, 5.5f)
    val finish = t.phase(5.8f, 6.8f)
    val laser = if (c.surface.luminance() < .3f) Color(0xFFFF8175) else Color(0xFFDC3026)
    val pivot = origin - Offset(7f, 23f) * lower
    val angle = atan2(target.y - origin.y, target.x - origin.x) * tilt
    val direction = Offset(cos(angle), sin(angle))
    val up = Offset(direction.y, -direction.x)
    val hit = origin + direction * ((wall.x - origin.x) / direction.x)
    drawRect(c.secondaryContainer, size = Size(360f, 220f))
    drawCircle(c.surface.copy(alpha = .42f), 104f, Offset(63f, 98f))
    drawRect(c.surface, Offset(0f, wall.y), Size(360f, 36f))
    drawRoundRect(c.secondary, target, Size(16f, 157f), CornerRadius(5f))
    drawLine(c.secondary, Offset(0f, 186f), Offset(315f, 186f), 4f)
    drawOval(c.onSurface.copy(alpha = .12f), Offset(15f, 182f), Size(158f, 8f))
    val guide = c.onSecondaryContainer.copy(alpha = .44f)
    drawLine(guide, origin, target, 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 6f)))
    drawCircle(guide, 6f, target, style = Stroke(2.5f))
    if (tilt > 0f) {
        drawLine(c.primary, origin, wall, 3f)
        drawCircle(c.primary, 5f, wall)
    }
    val beam = t.phase(1.1f, 1.85f)
    if (beam > 0f) {
        val dot = origin + (hit - origin) * beam
        val pulse = if (t < LiftStart) t.phase(1.85f, 2.8f) else t.phase(5.5f, 6.45f)
        drawLine(laser, origin, dot, 3.3f, StrokeCap.Round)
        drawCircle(laser, 5f, dot)
        if (pulse > 0f) drawCircle(laser, 6f + 12f * pulse, dot, 1f - pulse, Stroke(3f))
    }
    if (finish > 0f) {
        val top = Offset(333f, wall.y + (target.y - wall.y) * finish)
        val bottom = Offset(333f, wall.y)
        drawLine(c.onSecondaryContainer, top, bottom, 3f)
        val tips = t.phase(6.35f, 6.95f)
        if (tips > 0f) {
            for (x in listOf(-6f, 6f)) {
                drawLine(c.onSecondaryContainer, top, top + Offset(x, 7f) * tips, 3f, StrokeCap.Round)
                drawLine(c.onSecondaryContainer, bottom, bottom + Offset(x, -7f) * tips, 3f, StrokeCap.Round)
            }
        }
    }

    // The hand and meter rotate around the same rear corner throughout the second reading.
    rotate(angle * 180f / PI.toFloat(), pivot) {
        drawRoundRect(Color(0xFF22232A), pivot - Offset(0f, 16f), Size(43f, 16f), CornerRadius(4f))
        drawCircle(Color(0xFFFF963B), 5f, pivot + Offset(8f, -8f), style = Stroke(2.7f))
        drawLine(Color.White, pivot + Offset(31f, -8f), pivot + Offset(37f, -8f), 2f)
    }
    val wrist = pivot + direction * 19f + up * 16f
    person(c, lower, tilt, wrist)
}

private fun DrawScope.person(c: ColorScheme, lower: Float, tilt: Float, wrist: Offset) {
    val ink = Color(0xFF292339)
    val skin = Color(0xFFE99A62)
    val jacket = c.primary
    val trousers = c.onSecondaryContainer
    fun limb(a: Offset, b: Offset, width: Float, color: Color) =
        drawLine(color, a, b, width, StrokeCap.Round)

    // One knee on the ground, the other leg braced in front.
    val hip = Offset(64f, 130f)
    val knee = Offset(111f, 125f)
    val ankle = Offset(107f, 169f)
    limb(hip, knee, 23f, c.secondary)
    limb(knee, ankle, 18f, c.secondary)
    limb(ankle, Offset(108f, 178f), 16f, ink)
    limb(Offset(106f, 178f), Offset(129f, 178f), 12f, ink)

    // Back toes stay on the floor, heel lifted. Keep the shin clear of the thigh.
    val backKnee = Offset(80f, 171f)
    limb(Offset(26f, 161f), Offset(42f, 165f), 13f, c.tertiaryContainer)
    drawPath(
        Path().apply {
            moveTo(30f, 156f)
            quadraticTo(22f, 151f, 18f, 158f)
            lineTo(11f, 175f)
            quadraticTo(8f, 184f, 16f, 184f)
            lineTo(29f, 184f)
            quadraticTo(33f, 178f, 25f, 174f)
            close()
        },
        ink,
    )
    limb(Offset(40f, 165f), backKnee, 18f, trousers)
    limb(hip, backKnee, 25f, trousers)

    val shoulder = Offset(93f - lower * 9f - tilt * 6f, 94f - lower * 16f - tilt * 5f)
    val head = shoulder + Offset(13f, -29f)
    limb(shoulder, knee - Offset(0f, 8f), 14f, skin)
    limb(shoulder, head, 16f, skin)
    limb(hip - Offset(0f, 7f), shoulder, 41f, jacket)
    rotate(24f - tilt * 39f - lower * 9f, head) {
        drawCircle(skin, 18f, head)
        drawCircle(skin, 4f, head + Offset(17f, 1f))
        drawCircle(ink, 2.2f, head + Offset(10f, -2f))
        drawArc(ink, 25f, 78f, false, head + Offset(6f, 3f), Size(10f, 8f), style = Stroke(1.6f))
        drawCircle(ink, 13f, head - Offset(13f, 5f))
        drawCircle(ink, 11f, head - Offset(6f, 14f))
        drawCircle(ink, 10f, head + Offset(6f, -17f))
        drawCircle(skin, 5f, head - Offset(5f, 0f))
    }

    // Two equal arm segments meet at the lower intersection of the shoulder and wrist circles.
    val reach = wrist - shoulder
    val length = reach.getDistance()
    val bend = sqrt((55f * 55f - length * length / 4f).coerceAtLeast(0f))
    val elbow = shoulder + reach * .5f + Offset(-reach.y, reach.x) * (bend / length)
    limb(elbow, wrist, 13f, skin)
    limb(shoulder, elbow, 19f, jacket)
    limb(elbow, elbow + (shoulder - elbow) * .12f, 19f, c.onPrimary.copy(alpha = .24f))
    drawCircle(skin, 8f, wrist)
}
