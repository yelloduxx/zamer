package dev.bezh.zamer.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect as Bounds
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bezh.zamer.domain.Formatter
import dev.bezh.zamer.domain.Note
import dev.bezh.zamer.domain.Pt
import dev.bezh.zamer.domain.Rect
import dev.bezh.zamer.domain.Segment
import dev.bezh.zamer.domain.SideRef
import dev.bezh.zamer.domain.SketchShape
import kotlin.math.atan2

internal data class SketchView(val originX: Float, val originY: Float, val pxPerUnit: Float) {
    fun at(p: Pt) = Offset(originX + p.x * pxPerUnit, originY + p.y * pxPerUnit)
}

// Keep the finger clear of the lens, and leave space for the controls at the top.
internal fun loupeCenter(finger: Offset, size: Size, radius: Float, gap: Float, topInset: Float): Offset {
    val inset = radius + gap / 4
    val x = finger.x.coerceIn(inset, size.width - inset)
    val y = finger.y - radius - gap
    if (y >= inset + topInset) return Offset(x, y.coerceAtMost(size.height - inset))
    // Near the top, prefer the side with more space so the user's palm won't cover the lens.
    val side = if (finger.x < size.width / 2) finger.x + radius + gap else finger.x - radius - gap
    val top = (inset + topInset).coerceAtMost(size.height - inset)
    if (side in inset..(size.width - inset)) return Offset(side, finger.y.coerceIn(top, size.height - inset))
    return Offset(x, (finger.y + radius + gap).coerceIn(top, size.height - inset))
}

internal val JointColor = Color(0xFF62F6AD)

internal fun DrawScope.drawEndpointLoupe(
    finger: Offset,
    focus: Offset,
    background: Color,
    joined: Boolean = false,
    scene: DrawScope.() -> Unit,
) {
    val gap = 36.dp.toPx()
    val radius = minOf(48.dp.toPx(), size.minDimension / 2 - gap / 4)
    if (radius < 20.dp.toPx()) return
    val lens = loupeCenter(finger, size, radius, gap, 56.dp.toPx())
    val circle = Path().apply { addOval(Bounds(lens, radius)) }
    val shadow = Color.Black.copy(alpha = 0.65f)
    drawCircle(shadow, radius + 3.dp.toPx(), lens)
    clipPath(circle) {
        drawRect(background)
        // Repaint directly from the photo or grid, without the finger handles or measurement labels.
        withTransform({
            translate(lens.x - focus.x, lens.y - focus.y)
            scale(2.5f, 2.5f, pivot = focus)
        }) { scene() }
    }
    val accent = if (joined) JointColor else Color.White
    drawCircle(accent, radius, lens, style = Stroke(2.dp.toPx()))
    // A hollow reticle keeps the exact placement visible on light and dark backgrounds.
    fun reticle(color: Color, width: Float) {
        drawCircle(color, 5.dp.toPx(), lens, style = Stroke(width))
        for (axis in listOf(Offset(1f, 0f), Offset(0f, 1f), Offset(-1f, 0f), Offset(0f, -1f))) {
            drawLine(color, lens + axis * 6.dp.toPx(), lens + axis * 13.dp.toPx(), width, StrokeCap.Round)
        }
    }
    reticle(shadow, 3.dp.toPx())
    reticle(accent, 1.5.dp.toPx())
}

internal fun fitView(
    points: List<Pt>,
    width: Float,
    height: Float,
    padding: Float,
    zoom: ClosedFloatingPointRange<Float> = 0f..Float.MAX_VALUE,
    boxes: List<Pair<Pt, Size>> = emptyList(),
): SketchView? {
    val k = fitZoom(points, boxes, width - 2 * padding, height - 2 * padding, zoom) ?: return null
    val reach = reach(points, boxes, k)
    return SketchView(width / 2f - reach.center.x, height / 2f - reach.center.y, k)
}

internal fun fitZoom(points: List<Pt>, boxes: List<Pair<Pt, Size>>, width: Float, height: Float, zoom: ClosedFloatingPointRange<Float>): Float? {
    val spots = points + boxes.map { it.first }
    if (spots.isEmpty()) return null
    val across = width / (spots.maxOf { it.x } - spots.minOf { it.x }).coerceAtLeast(1)
    val down = height / (spots.maxOf { it.y } - spots.minOf { it.y }).coerceAtLeast(1)
    var most = minOf(across, down).coerceIn(zoom)
    fun fits(k: Float) = reach(points, boxes, k).let { it.width <= width && it.height <= height }
    if (fits(most)) return most
    var least = zoom.start
    if (!fits(least)) return least
    repeat(32) {
        val k = (least + most) / 2
        if (fits(k)) least = k else most = k
    }
    return least
}

internal fun reach(points: List<Pt>, boxes: List<Pair<Pt, Size>>, k: Float): Bounds {
    val all = points.map { Bounds(Offset(it.x * k, it.y * k), Size.Zero) } +
        boxes.map { (p, size) -> Bounds(Offset(p.x * k - size.width / 2, p.y * k - size.height / 2), size) }
    return all.reduce { a, b -> Bounds(minOf(a.left, b.left), minOf(a.top, b.top), maxOf(a.right, b.right), maxOf(a.bottom, b.bottom)) }
}

internal data class SketchColors(
    val line: Color,
    val raised: Color,
    val label: Color,
    val onLabel: Color,
    val selected: Color,
    val onSelected: Color,
    val area: Color,
    val onArea: Color,
    val halo: Color? = null,
)

internal fun planColors(scheme: ColorScheme) = SketchColors(
    line = scheme.onSurface,
    raised = scheme.primary,
    label = scheme.surfaceContainerHigh,
    onLabel = scheme.onSurface,
    selected = scheme.primary,
    onSelected = scheme.onPrimary,
    area = scheme.secondaryContainer,
    onArea = scheme.onSecondaryContainer,
)

internal fun photoColors(scheme: ColorScheme) = SketchColors(
    line = Color.White,
    raised = scheme.primary,
    label = Color(0xD9201A19),
    onLabel = Color.White,
    selected = scheme.primary,
    onSelected = scheme.onPrimary,
    area = Color(0xF2FFFFFF),
    onArea = Color(0xFF231918),
    halo = Color(0x8C000000),
)

internal class SketchLabels(val measurer: TextMeasurer, val style: TextStyle, val formatter: Formatter)

private val MinLabelSize = 9.sp

internal fun DrawScope.drawShapes(
    shapes: List<SketchShape>,
    view: SketchView,
    colors: SketchColors,
    labels: SketchLabels?,
    target: SideRef? = null,
    picked: Long? = null,
    carried: Long? = null,
    stroke: Float = 3.dp.toPx(),
) {
    val dash = PathEffect.dashPathEffect(floatArrayOf(stroke * 10 / 3, stroke * 7 / 3))
    val lines = shapes
        .flatMap { s -> s.edges.map { e -> Triple(e, SideRef(s.id, e.side) == target || s.id == carried, s.sides[e.side] != null) } }
        .sortedBy { it.second }
    colors.halo?.let { halo ->
        lines.forEach { (e, raised, _) ->
            val w = if (raised) stroke * 5 / 3 else stroke
            drawLine(halo, view.at(e.a), view.at(e.b), w + 2.dp.toPx(), StrokeCap.Round)
        }
    }
    lines.forEach { (e, raised, measured) ->
        drawLine(
            color = if (raised) colors.raised else colors.line,
            start = view.at(e.a),
            end = view.at(e.b),
            strokeWidth = if (raised) stroke * 5 / 3 else stroke,
            cap = StrokeCap.Round,
            pathEffect = if (measured) null else dash,
        )
    }
    if (labels != null) {
        drawLabels(shapes, view, colors, labels, target)
        drawNotes(shapes.filterIsInstance<Note>(), view, colors, labels, raised = setOfNotNull(picked, carried))
    }
}

private fun DrawScope.drawNotes(notes: List<Note>, view: SketchView, colors: SketchColors, labels: SketchLabels, raised: Set<Long>) {
    notes.sortedBy { it.id in raised }.forEach { note ->
        val up = note.id in raised
        val text = noteText(note, labels, if (up) colors.onSelected else colors.onLabel)
        val box = noteBox(note, view, text)
        drawRoundRect(if (up) colors.selected else colors.label, box.topLeft, box.size, CornerRadius(NoteCorner.toPx()))
        drawText(text, topLeft = Offset(box.center.x - text.size.width / 2f, box.center.y - text.size.height / 2f))
    }
}

private val NoteWidth = 200.dp
private const val NOTE_LINES = 3
private val NoteCorner = 8.dp

internal fun Density.noteText(note: Note, labels: SketchLabels, color: Color = Color.Unspecified): TextLayoutResult =
    labels.measurer.measure(
        note.text,
        labels.style.copy(color = color, textAlign = TextAlign.Center),
        overflow = TextOverflow.Ellipsis,
        maxLines = NOTE_LINES,
        constraints = Constraints(maxWidth = NoteWidth.roundToPx()),
        density = this,
    )

internal fun Density.noteSize(text: TextLayoutResult) = Size(text.size.width + 16.dp.toPx(), text.size.height + 8.dp.toPx())

internal fun Density.noteBox(note: Note, view: SketchView, text: TextLayoutResult): Bounds {
    val size = noteSize(text)
    return Bounds(view.at(note.at) - Offset(size.width / 2, size.height / 2), size)
}

internal fun Density.noteBoxes(shapes: List<SketchShape>, labels: SketchLabels): List<Pair<Pt, Size>> =
    shapes.filterIsInstance<Note>().map { it.at to noteSize(noteText(it, labels)) }

private fun DrawScope.drawLabels(shapes: List<SketchShape>, view: SketchView, colors: SketchColors, labels: SketchLabels, target: SideRef?) {
    shapes.forEach { s ->
        s.sides.forEachIndexed { side, mm ->
            val e = s.edges.first { it.side == side }
            val a = view.at(e.a)
            val b = view.at(e.b)
            val selected = SideRef(s.id, side) == target
            val text = mm?.let { labels.formatter.length(it).toString() } ?: "?"
            val room = (b - a).getDistance() - if (selected && s is Segment) 2 * (HandleRadius + 2.dp).toPx() else 0f
            var style = labels.style.copy(color = if (selected) colors.onSelected else colors.onLabel)
            var layout = labels.measurer.measure(text, style, density = this)
            while (pillWidth(layout) > room && style.fontSize > MinLabelSize) {
                style = style.copy(fontSize = maxOf(style.fontSize.value - 1f, MinLabelSize.value).sp)
                layout = labels.measurer.measure(text, style, density = this)
            }
            pill(
                text = layout,
                center = (a + b) / 2f,
                degrees = upright(Math.toDegrees(atan2(b.y - a.y, b.x - a.x).toDouble()).toFloat()),
                background = if (selected) colors.selected else colors.label,
                beside = pillWidth(layout) > room,
            )
        }
        if (s is Rect) {
            s.area?.let { area ->
                val text = labels.measurer.measure(labels.formatter.area(area).toString(), labels.style.copy(color = colors.onArea), density = this)
                pill(text, (view.at(s.a) + view.at(s.b)) / 2f, 0f, colors.area)
            }
        }
    }
}

private fun upright(degrees: Float) = when {
    degrees >= 90f -> degrees - 180f
    degrees < -90f -> degrees + 180f
    else -> degrees
}

private fun DrawScope.pillWidth(text: TextLayoutResult) = text.size.width + 12.dp.toPx()

internal fun DrawScope.pill(text: TextLayoutResult, center: Offset, degrees: Float, background: Color, beside: Boolean = false) {
    val w = pillWidth(text)
    val h = text.size.height + 4.dp.toPx()
    val c = if (beside) center - Offset(0f, h / 2 + 5.dp.toPx()) else center
    rotate(degrees, pivot = center) {
        drawRoundRect(background, Offset(c.x - w / 2, c.y - h / 2), Size(w, h), CornerRadius(h / 2))
        drawText(text, topLeft = Offset(c.x - text.size.width / 2f, c.y - text.size.height / 2f))
    }
}
