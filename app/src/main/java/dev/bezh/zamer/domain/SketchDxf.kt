package dev.bezh.zamer.domain

import java.nio.charset.Charset
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

private const val TEXT_MM = 100
private const val TOLERANCE_MM = 2.0

private enum class DxfLayer(val color: Int) {
    WALLS(7),

    /** Drawn by hand and never measured, so the length is only approximate. */
    UNMEASURED(8),

    /** Measured, but a joined side has since moved an end, so the drawn length no longer matches. */
    MISMATCH(1),
    DIMENSIONS(3),
    NOTES(5),
}

/** R12 has no Unicode, so the file names the first code page that holds every note. */
private enum class CodePage(val dxf: String, charset: String) {
    WESTERN("ANSI_1252", "windows-1252"),
    CYRILLIC("ANSI_1251", "windows-1251"),
    CHINESE("ANSI_936", "GBK"),
    ;

    val charset: Charset = Charset.forName(charset)
}

/** A DXF (R12) of a plan in millimetres at 1:1, or null for a photo, which has no scale. */
fun SketchDoc.toDxf(): ByteArray? {
    if (background != Background.Plan) return null
    val notes = sketch.shapes.filterIsInstance<Note>().joinToString("") { it.text }
    val page = CodePage.entries.firstOrNull { it.charset.newEncoder().canEncode(notes) } ?: CodePage.WESTERN
    val out = StringBuilder()
    fun put(code: Int, value: Any) {
        out.append(code).append('\n').append(value).append('\n')
    }
    // The sketch's y axis points down, DXF's points up.
    fun point(p: Pt, offset: Int = 0) {
        put(10 + offset, p.x)
        put(20 + offset, -p.y)
        put(30 + offset, 0)
    }
    fun text(layer: DxfLayer, at: Pt, value: String, angle: Double = 0.0) {
        put(0, "TEXT")
        put(8, layer.name)
        point(at)
        put(40, TEXT_MM)
        put(1, value.dxfText(page.charset))
        put(50, angle)
        put(72, 1)
        point(at, offset = 1)
        put(73, 1)
    }

    put(0, "SECTION")
    put(2, "HEADER")
    put(9, "\$ACADVER")
    put(1, "AC1009")
    put(9, "\$DWGCODEPAGE")
    put(3, page.dxf)
    put(9, "\$INSUNITS")
    put(70, 4)
    put(0, "ENDSEC")

    put(0, "SECTION")
    put(2, "TABLES")
    put(0, "TABLE")
    put(2, "LAYER")
    put(70, DxfLayer.entries.size)
    for (layer in DxfLayer.entries) {
        put(0, "LAYER")
        put(2, layer.name)
        put(70, 0)
        put(62, layer.color)
        put(6, "CONTINUOUS")
    }
    put(0, "ENDTAB")
    put(0, "ENDSEC")

    put(0, "SECTION")
    put(2, "ENTITIES")
    for (shape in sketch.shapes) {
        for (edge in shape.edges) {
            val mm = shape.sides[edge.side]
            put(0, "LINE")
            put(8, edge.layer(mm).name)
            point(edge.a)
            point(edge.b, offset = 1)
        }
        // Opposite sides of a rectangle share one measurement, so it is written once.
        for (edge in shape.edges.distinctBy { it.side }) {
            val mm = shape.sides[edge.side] ?: continue
            text(DxfLayer.DIMENSIONS, Pt((edge.a.x + edge.b.x) / 2, (edge.a.y + edge.b.y) / 2), "$mm", edge.readableAngle())
        }
        if (shape is Note) text(DxfLayer.NOTES, shape.at, shape.text)
    }
    put(0, "ENDSEC")
    put(0, "EOF")
    return out.toString().toByteArray(page.charset)
}

private fun Edge.layer(mm: Int?): DxfLayer = when {
    mm == null -> DxfLayer.UNMEASURED
    abs(hypot((b.x - a.x).toDouble(), (b.y - a.y).toDouble()) - mm) > TOLERANCE_MM -> DxfLayer.MISMATCH
    else -> DxfLayer.WALLS
}

/** Degrees counterclockwise, turned so the text never reads upside down. */
private fun Edge.readableAngle(): Double {
    val angle = Math.toDegrees(atan2((a.y - b.y).toDouble(), (b.x - a.x).toDouble()))
    return when {
        angle > 90 -> angle - 180
        angle <= -90 -> angle + 180
        else -> angle
    }
}

/** One line, since a line break would end the value. Characters outside the code page are escaped. */
private fun String.dxfText(charset: Charset): String {
    val encoder = charset.newEncoder()
    return replace(Regex("[\\s\\p{Cntrl}]+"), " ").trim()
        .map { if (encoder.canEncode(it)) it.toString() else "\\U+%04X".format(it.code) }
        .joinToString("")
}
