package dev.bezh.zamer

import dev.bezh.zamer.domain.Background
import dev.bezh.zamer.domain.Note
import dev.bezh.zamer.domain.Pt
import dev.bezh.zamer.domain.Rect
import dev.bezh.zamer.domain.Segment
import dev.bezh.zamer.domain.Sketch
import dev.bezh.zamer.domain.SketchDoc
import dev.bezh.zamer.domain.SketchShape
import dev.bezh.zamer.domain.toDxf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import java.nio.charset.Charset

class SketchDxfTest {
    private fun doc(vararg shapes: SketchShape) = SketchDoc(1, 1, sketch = Sketch(shapes.toList()))

    /** The entities as maps from group code to value. */
    private fun entities(dxf: String): List<Map<Int, String>> {
        val pairs = dxf.trimEnd('\n').split('\n').chunked(2).map { (code, value) -> code.toInt() to value }
        val start = pairs.indexOf(2 to "ENTITIES") + 1
        val out = mutableListOf<MutableMap<Int, String>>()
        for ((code, value) in pairs.drop(start)) {
            if (code == 0 && value == "ENDSEC") break
            if (code == 0) out += mutableMapOf()
            out.last()[code] = value
        }
        return out
    }

    private fun lines(dxf: String) = entities(dxf).filter { it[0] == "LINE" }
        .map { e -> listOf(e[8], e[10], e[20], e[11], e[21]) }

    @Test
    fun aMeasuredRoomIsDrawnInMillimetresWithYUp() {
        val dxf = doc(Rect(1, Pt(0, 0), Pt(4000, 2500), 4000, 2500)).toDxf()!!.toString(Charsets.US_ASCII)
        assertEquals(
            listOf(
                listOf("WALLS", "0", "0", "4000", "0"),
                listOf("WALLS", "0", "-2500", "4000", "-2500"),
                listOf("WALLS", "0", "0", "0", "-2500"),
                listOf("WALLS", "4000", "0", "4000", "-2500"),
            ),
            lines(dxf),
        )
        assertEquals(listOf("4000", "2500"), entities(dxf).filter { it[8] == "DIMENSIONS" }.map { it[1] })
    }

    @Test
    fun unmeasuredAndMismatchedSidesHaveTheirOwnLayers() {
        val dxf = doc(
            Segment(1, Pt(0, 0), Pt(3000, 4000), mm = 5000),
            Segment(2, Pt(0, 0), Pt(1000, 0)),
            Segment(3, Pt(0, 0), Pt(1000, 0), mm = 1200),
        ).toDxf()!!.toString(Charsets.US_ASCII)
        assertEquals(listOf("WALLS", "UNMEASURED", "MISMATCH"), lines(dxf).map { it[0] })
    }

    private fun note(text: String, charset: String): String {
        val dxf = doc(Note(1, Pt(100, 200), text)).toDxf()!!.toString(Charset.forName(charset))
        return entities(dxf).single().also { assertEquals("NOTES", it[8]) }.getValue(1)
    }

    @Test
    fun aNoteStaysOneLine() {
        assertEquals("Tür 0 EOF", note("Tür\n0\nEOF", "windows-1252"))
    }

    @Test
    fun theCodePageFollowsTheNotes() {
        assertEquals("Кухня", note("Кухня", "windows-1251"))
        assertEquals("厨房", note("厨房", "GBK"))
        assertEquals("what no page holds is escaped", "K\\U+0E01", note("K\u0E01", "windows-1252"))
    }

    @Test
    fun aPhotoHasNoScaleSoNoDxf() {
        assertNull(SketchDoc(1, 1, background = Background.Photo("p.jpg", 10, 10)).toDxf())
    }

    @Test
    fun writesSamplesForCheckingInCad() {
        val dir = File("build/outputs/dxf").apply { mkdirs() }
        for ((name, text) in mapOf("sample" to "Küche", "sample-ru" to "Кухня", "sample-zh" to "厨房")) {
            val sample = doc(
                Rect(1, Pt(0, 0), Pt(4000, 2500), 4000, 2500),
                Segment(2, Pt(4000, 0), Pt(5200, 900), mm = 1500),
                Segment(3, Pt(5200, 900), Pt(5200, 2500)),
                Note(4, Pt(2000, 1200), text),
            ).toDxf()!!
            dir.resolve("$name.dxf").writeBytes(sample)
            assertEquals(6, lines(sample.toString(Charsets.ISO_8859_1)).size)
        }
    }
}
