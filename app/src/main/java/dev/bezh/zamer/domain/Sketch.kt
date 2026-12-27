package dev.bezh.zamer.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.roundToInt
import kotlin.math.sign

const val GRID_MM = 500

@Serializable
data class Pt(val x: Int, val y: Int) {
    operator fun plus(o: Pt) = Pt(x + o.x, y + o.y)
    operator fun minus(o: Pt) = Pt(x - o.x, y - o.y)
}

data class Edge(val a: Pt, val b: Pt, val side: Int) {
    val length: Double get() = hypot(b.x.toDouble() - a.x, b.y.toDouble() - a.y)
}

@Serializable
sealed interface SketchShape {
    val id: Long

    val sides: List<Int?>

    val edges: List<Edge>

    val points: List<Pt>

    val extent: List<Pt> get() = points

    fun mapPoints(f: (Pt) -> Pt): SketchShape

    fun measured(side: Int, mm: Int): SketchShape

    fun labelled(side: Int, mm: Int): SketchShape
}

@Serializable
@SerialName("segment")
data class Segment(override val id: Long, val a: Pt, val b: Pt, val mm: Int? = null) : SketchShape {
    override val sides get() = listOf(mm)
    override val edges get() = listOf(Edge(a, b, 0))
    override val points get() = listOf(a, b)
    override fun mapPoints(f: (Pt) -> Pt) = copy(a = f(a), b = f(b))
    override fun labelled(side: Int, mm: Int) = copy(mm = mm)

    fun dragEnd(start: Boolean, to: Pt, toScale: Boolean, length: Int? = mm): Segment {
        val anchor = if (start) b else a
        if (to == anchor || to == (if (start) a else b)) return this
        val point = if (toScale && length != null) copy(a = anchor, b = to).measured(0, length).b else to
        return if (start) copy(a = point) else copy(b = point)
    }

    override fun measured(side: Int, mm: Int): Segment {
        val dx = (b.x - a.x).toDouble()
        val dy = (b.y - a.y).toDouble()
        val length = hypot(dx, dy)
        if (length == 0.0) return copy(mm = mm)
        val k = mm / length
        return copy(b = Pt(a.x + (dx * k).roundToInt(), a.y + (dy * k).roundToInt()), mm = mm)
    }
}

@Serializable
@SerialName("rect")
data class Rect(
    override val id: Long,
    val a: Pt,
    val b: Pt,
    val widthMm: Int? = null,
    val heightMm: Int? = null,
    // a and b stay in the local axes. Only round at the boundary to the drawing.
    val angle: Double = 0.0,
) : SketchShape {
    override val sides get() = listOf(widthMm, heightMm)

    val centerX get() = (a.x.toDouble() + b.x) / 2
    val centerY get() = (a.y.toDouble() + b.y) / 2

    private fun rotate(p: Pt): Pt {
        if (angle == 0.0) return p
        val dx = p.x - centerX
        val dy = p.y - centerY
        return Pt(
            (centerX + dx * cos(angle) - dy * sin(angle)).roundToInt(),
            (centerY + dx * sin(angle) + dy * cos(angle)).roundToInt(),
        )
    }

    fun contains(x: Float, y: Float): Boolean {
        val dx = x - centerX
        val dy = y - centerY
        return abs(dx * cos(angle) + dy * sin(angle)) <= abs(b.x - a.x) / 2.0 &&
            abs(dy * cos(angle) - dx * sin(angle)) <= abs(b.y - a.y) / 2.0
    }

    override val edges: List<Edge>
        get() {
            val left = minOf(a.x, b.x)
            val right = maxOf(a.x, b.x)
            val top = minOf(a.y, b.y)
            val bottom = maxOf(a.y, b.y)
            val tl = rotate(Pt(left, top))
            val tr = rotate(Pt(right, top))
            val bl = rotate(Pt(left, bottom))
            val br = rotate(Pt(right, bottom))
            return listOf(Edge(tl, tr, 0), Edge(bl, br, 0), Edge(tl, bl, 1), Edge(tr, br, 1))
        }

    override val points get() = listOf(a, b, Pt(a.x, b.y), Pt(b.x, a.y)).map(::rotate)
    override fun mapPoints(f: (Pt) -> Pt) = copy(a = f(a), b = f(b))

    val area: Double?
        get() = if (widthMm != null && heightMm != null) widthMm / 1000.0 * (heightMm / 1000.0) else null

    override fun labelled(side: Int, mm: Int) = if (side == 0) copy(widthMm = mm) else copy(heightMm = mm)

    override fun measured(side: Int, mm: Int): Rect {
        val resized = if (side == 0) copy(b = Pt(a.x + mm * (b.x - a.x).sign, b.y), widthMm = mm)
        else copy(b = Pt(b.x, a.y + mm * (b.y - a.y).sign), heightMm = mm)
        val shift = rotate(a) - resized.rotate(a)
        return resized.mapPoints { it + shift }
    }
}

@Serializable
@SerialName("note")
data class Note(override val id: Long, val at: Pt, val text: String) : SketchShape {
    override val sides get() = emptyList<Int?>()
    override val edges get() = emptyList<Edge>()
    override val points get() = emptyList<Pt>()
    override val extent get() = listOf(at)
    override fun mapPoints(f: (Pt) -> Pt) = copy(at = f(at))
    override fun measured(side: Int, mm: Int) = this
    override fun labelled(side: Int, mm: Int) = this
}

data class Guide(val through: Pt, val vertical: Boolean)

data class Snap(val at: Pt, val guides: List<Guide> = emptyList(), val joined: Boolean = false)

@Serializable
data class SideRef(val shapeId: Long, val side: Int)

private const val UNDO_DEPTH = 30

@Serializable
data class Sketch(
    val shapes: List<SketchShape> = emptyList(),
    val target: SideRef? = null,
    val past: List<List<SketchShape>> = emptyList(),
) {
    init {
        require(target == null || shapes.has(target)) { "the target is a side of a shape in the sketch" }
    }

    fun add(shape: SketchShape): Sketch =
        if (shape.edges.any { it.a == it.b } || (shape is Note && shape.text.isBlank()) || shapes.any { it.id == shape.id }) this
        else changed(shapes + shape, if (shape.sides.isEmpty()) target else SideRef(shape.id, 0))

    fun write(id: Long, text: String): Sketch =
        if (text.isBlank()) this
        else changed(shapes.map { if (it.id == id && it is Note) it.copy(text = text.trim()) else it }, target)

    fun put(mm: Int, toScale: Boolean = true, unitsPerMm: Double = 1.0): Sketch {
        val t = target ?: return this
        val before = shapes.first { it.id == t.shapeId }
        val length = (mm * unitsPerMm).roundToInt().coerceAtLeast(1)
        val resized = if (toScale) before.measured(t.side, length) else before
        val shape = resized.labelled(t.side, mm)
        val next = shape.sides.indexOfFirst { it == null }.takeIf { it >= 0 }?.let { SideRef(shape.id, it) }
        return changed(follow(before, shape), next)
    }

    fun select(ref: SideRef) = if (shapes.has(ref)) copy(target = ref) else this

    fun rotate(id: Long, angle: Double): Sketch {
        if (!angle.isFinite()) return this
        return changed(shapes.map { if (it.id == id && it is Rect) it.copy(angle = angle) else it }, target)
    }

    fun adjustedLine(line: Segment, start: Boolean, to: Pt, toScale: Boolean, photo: Boolean, join: Boolean): Segment {
        val length = if (photo && line.mm != null) line.edges.first().length.roundToInt() else line.mm
        val rotated = line.dragEnd(start, to, toScale, length)
        val anchor = if (start) line.b else line.a
        if (!join || to == anchor || !toScale || length == null) return rotated
        // Keep a free, measured line at its length when docking. Never pull an existing joint apart.
        if (shapes.any { it.id != line.id && anchor in it.points }) return line.dragEnd(start, to, false)
        val offset = to - if (start) rotated.a else rotated.b
        return rotated.mapPoints { it + offset }
    }

    fun dragEnd(id: Long, start: Boolean, to: Pt, toScale: Boolean, photo: Boolean = false, join: Boolean = false): Sketch {
        val line = shapes.firstOrNull { it.id == id } as? Segment ?: return this
        val next = adjustedLine(line, start, to, toScale, photo, join)
        if (next == line) return this
        return changed(shapes.map { if (it.id == id) next else it }, target)
    }

    fun delete(id: Long) = changed(shapes.filterNot { it.id == id }, target?.takeIf { it.shapeId != id })

    fun move(id: Long, d: Pt) = changed(shapes.map { if (it.id == id) it.mapPoints { p -> p + d } else it }, target)

    fun undo(): Sketch {
        val previous = past.lastOrNull() ?: shapes.dropLast(1)
        return Sketch(previous, target?.takeIf { previous.has(it) }, past.dropLast(1))
    }

    fun clear() = changed(emptyList(), null)

    private fun changed(next: List<SketchShape>, target: SideRef?) =
        if (next == shapes) copy(target = target) else Sketch(next, target, (past + listOf(shapes)).takeLast(UNDO_DEPTH))

    val totalArea: Double?
        get() = shapes.mapNotNull { (it as? Rect)?.area }.takeIf { it.isNotEmpty() }?.sum()

    fun snap(
        x: Float, y: Float, reach: Float, align: Float, step: Int?,
        from: Pt? = null, exclude: Long? = null, join: Boolean = true, alignToDrawing: Boolean = true,
    ): Snap {
        val candidates = if (exclude == null) shapes else shapes.filterNot { it.id == exclude }
        val points = candidates.flatMap { it.points }
        val free = Snap(Pt(x.roundToInt(), y.roundToInt()))
        if (join) {
            points.asSequence().filter { it != from }
                .minByOrNull { hypot(it.x - x, it.y - y) }
                ?.takeIf { hypot(it.x - x, it.y - y) <= reach }
                ?.let { return Snap(it, joined = true) }
        }
        if (!alignToDrawing) return free
        val aligned = alignPoint(x, y, reach, align, step, from, candidates, points)
        // The intersection of two guides, or a grid dot, can also be a corner.
        if (aligned.at !in points) return aligned
        return if (join && aligned.at != from) aligned.copy(joined = true) else free
    }

    private fun alignPoint(
        x: Float, y: Float, reach: Float, align: Float, step: Int?, from: Pt?,
        candidates: List<SketchShape>, points: List<Pt>,
    ): Snap {
        fun lineUp(value: Float, vertical: Boolean): Guide? {
            fun gap(p: Pt) = abs((if (vertical) p.x else p.y) - value)
            val start = from?.takeIf { gap(it) <= align }
            return (start ?: points.filter { gap(it) <= align }.minByOrNull(::gap))?.let { Guide(it, vertical) }
        }
        val gx = lineUp(x, vertical = true)
        val gy = lineUp(y, vertical = false)
        val guides = listOfNotNull(gx, gy)
        val lx = gx?.through?.x
        val ly = gy?.through?.y
        if (lx != null && ly != null) return Snap(Pt(lx, ly), guides)

        val junction = candidates.asSequence()
            .flatMap { it.edges }
            .mapNotNull { e ->
                when {
                    lx != null -> e.crossing(lx.toFloat(), vertical = true)
                    ly != null -> e.crossing(ly.toFloat(), vertical = false)
                    else -> e.nearest(x, y)
                }
            }
            .map { it to hypot(it.first - x, it.second - y) }
            .filter { it.second <= reach }
            .minByOrNull { it.second }
            ?.first
        if (junction != null) {
            return Snap(Pt(lx ?: junction.first.roundToInt(), ly ?: junction.second.roundToInt()), guides)
        }
        fun dot(v: Float) = if (step == null) v.roundToInt() else (v / step).roundToInt() * step
        return Snap(Pt(lx ?: dot(x), ly ?: dot(y)), guides)
    }

    fun dropShift(id: Long, dx: Float, dy: Float, reach: Float, step: Int? = GRID_MM, joinEnds: Boolean = true): Pt {
        val moved = shapes.firstOrNull { it.id == id } ?: return Pt(0, 0)
        val others = shapes.filter { it.id != id }.flatMap { it.points }
        fun gap(from: Pt, to: Pt) = hypot(to.x - (from.x + dx), to.y - (from.y + dy))
        val join = if (!joinEnds) null else moved.extent
            .flatMap { p -> others.map { p to it } }
            .filter { (p, q) -> gap(p, q) <= reach }
            .minByOrNull { (p, q) -> gap(p, q) }
        val (from, to) = join ?: run {
            val s = step?.takeIf { moved !is Note } ?: return Pt(dx.roundToInt(), dy.roundToInt())
            moved.extent
                .map { p -> p to Pt(((p.x + dx) / s).roundToInt() * s, ((p.y + dy) / s).roundToInt() * s) }
                .minBy { (p, q) -> gap(p, q) }
        }
        val shift = to - from
        if (!joinEnds && moved.points.any { it + shift in others }) return Pt(dx.roundToInt(), dy.roundToInt())
        return shift
    }

    fun shapeAt(x: Float, y: Float, tolerance: Float): Long? =
        sideAt(x, y, tolerance)?.shapeId ?: shapes.lastOrNull {
            it is Rect && it.contains(x, y)
        }?.id

    fun sideAt(x: Float, y: Float, tolerance: Float): SideRef? = shapes
        .flatMap { s -> s.edges.map { SideRef(s.id, it.side) to distance(x, y, it) } }
        .filter { it.second <= tolerance }
        .minByOrNull { it.second }
        ?.first

    private fun follow(before: SketchShape, after: SketchShape): List<SketchShape> {
        if (before.points == after.points) return shapes.map { if (it.id == before.id) after else it }
        // One destination per shared vertex. Translate open branches and stretch only the
        // closing edge of a loop. Rotated corners can differ by a pixel after rounding.
        val destinations = before.points.zip(after.points).toMap().toMutableMap()
        val queue = ArrayDeque(destinations.filter { it.key != it.value }.keys)
        val anchors = destinations.filter { it.key == it.value }.keys
        val others = shapes.filter { it.id != before.id }
        for (shape in others) {
            if (shape.points.any { it in anchors } && shape.points.none { it in queue }) {
                for (p in shape.points) destinations.putIfAbsent(p, p)
            }
        }
        val adjacent = others.flatMap { shape -> shape.points.map { it to shape } }.groupBy({ it.first }, { it.second })
        while (queue.isNotEmpty()) {
            val p = queue.removeFirst()
            val delta = destinations.getValue(p) - p
            for (shape in adjacent[p].orEmpty()) {
                for (q in shape.points) {
                    if (destinations.putIfAbsent(q, q + delta) == null) queue.addLast(q)
                }
            }
        }
        return shapes.map { shape ->
            when {
                shape.id == before.id -> after
                shape is Segment -> shape.mapPoints { destinations[it] ?: it }
                shape is Rect -> {
                    val shift = shape.points.map { (destinations[it] ?: it) - it }.distinct().singleOrNull()
                    if (shift == null) shape else shape.mapPoints { it + shift }
                }
                else -> shape
            }
        }
    }

    private fun distance(x: Float, y: Float, e: Edge): Float = e.nearest(x, y).let { (px, py) -> hypot(x - px, y - py) }
}

private fun Edge.nearest(x: Float, y: Float): Pair<Float, Float> {
    val dx = (b.x - a.x).toFloat()
    val dy = (b.y - a.y).toFloat()
    val len2 = dx * dx + dy * dy
    val t = if (len2 == 0f) 0f else (((x - a.x) * dx + (y - a.y) * dy) / len2).coerceIn(0f, 1f)
    return a.x + t * dx to a.y + t * dy
}

private fun Edge.crossing(at: Float, vertical: Boolean): Pair<Float, Float>? {
    val (u0, u1) = if (vertical) a.x to b.x else a.y to b.y
    if (u0 == u1 || at < minOf(u0, u1) || at > maxOf(u0, u1)) return null
    val t = (at - u0) / (u1 - u0)
    return if (vertical) at to a.y + t * (b.y - a.y) else a.x + t * (b.x - a.x) to at
}

private fun List<SketchShape>.has(ref: SideRef) = any { it.id == ref.shapeId && ref.side in it.sides.indices }
