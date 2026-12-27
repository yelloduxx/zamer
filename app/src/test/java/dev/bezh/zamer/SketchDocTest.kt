package dev.bezh.zamer

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import dev.bezh.zamer.data.SKETCH
import dev.bezh.zamer.data.SKETCHES
import dev.bezh.zamer.data.SketchListMigration
import dev.bezh.zamer.data.StoreJson
import dev.bezh.zamer.data.migratedSketches
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.io.File
import dev.bezh.zamer.domain.Background
import dev.bezh.zamer.domain.Pt
import dev.bezh.zamer.domain.Rect
import dev.bezh.zamer.domain.Segment
import dev.bezh.zamer.domain.SideRef
import dev.bezh.zamer.domain.Sketch
import dev.bezh.zamer.domain.SketchDoc
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SketchDocTest {
    private val oldMm = """{"shapes":[""" +
        """{"type":"segment","id":1,"a":{"x":0,"y":0},"b":{"x":2345,"y":0},"mm":2345},""" +
        """{"type":"rect","id":2,"a":{"x":0,"y":0},"b":{"x":4000,"y":1500},"widthMm":4000}""" +
        """],"target":{"shapeId":2,"side":1},"past":[[""" +
        """{"type":"segment","id":1,"a":{"x":0,"y":0},"b":{"x":2000,"y":0}}""" +
        """]]}"""

    @Test
    fun photoUsesTheFirstMeasurementForLaterLinesAndRectangles() {
        val first = Segment(1, Pt(100, 100), Pt(300, 100))
        val second = Segment(2, first.b, Pt(300, 600))
        val box = Rect(3, second.b, Pt(700, 800))
        val photo = SketchDoc(1, 1, background = Background.Photo("p", 900, 900),
            sketch = Sketch().add(first).add(second).add(box).select(SideRef(1, 0)))
        val reference = photo.put(1000, toScale = true)
        val measured = reference.copy(sketch = reference.sketch.select(SideRef(2, 0))).put(500, toScale = true)
        val (a, b, c) = measured.sketch.shapes
        assertEquals(200.0, a.edges.first().length, 0.01)
        assertEquals(100.0, b.edges.first().length, 0.01)
        assertEquals(a.points.last(), b.points.first())
        assertEquals(b.points.last(), c.points.first())
        val sized = measured.copy(sketch = measured.sketch.select(SideRef(3, 0))).put(750, true).put(250, true)
        assertEquals(Rect(3, Pt(300, 200), Pt(450, 250), 750, 250), sized.sketch.shapes.last())
        assertEquals(reference.sketch.shapes, measured.sketch.undo().shapes)
        val labels = photo.put(1000, false)
        assertEquals(first.points, labels.sketch.shapes.first().points)
        val plan = photo.copy(background = Background.Plan).put(1000, false)
        assertEquals(first.points, plan.sketch.shapes.first().points)
    }

    @Test
    fun aRotatedRectangleStaysSquareAtTheCornersAndDragsItsJoinedLineOnRemeasurement() {
        val box = Rect(1, Pt(0, 0), Pt(400, 100), 400, 100)
        val rotated = Sketch().add(box).rotate(1, Math.PI / 2)
        val vertical = rotated.shapes.first() as Rect
        assertEquals(Pt(250, -150), vertical.points.first())
        assertEquals(Pt(150, 250), vertical.points[1])
        assertTrue(vertical.contains(200f, 188f))
        assertNull(rotated.shapeAt(40f, 50f, 3f))
        assertEquals(SideRef(1, 0), rotated.sideAt(250f, 80f, 1f))
        val wall = Segment(2, vertical.points[1], Pt(130, 260))
        val joined = rotated.add(wall).select(SideRef(1, 0)).put(800)
        val updated = joined.shapes.first() as Rect
        assertEquals(vertical.points.first(), updated.points.first())
        assertEquals(updated.points[1], joined.shapes.last().points.first())
        assertEquals(listOf(800.0, 800.0, 100.0, 100.0), updated.edges.map { it.length })
        assertEquals(joined, StoreJson.decodeFromString<Sketch>(StoreJson.encodeToString(joined)))
        assertEquals(box, rotated.undo().shapes.single())
        val angled = rotated.rotate(1, 0.617).put(780).shapes.first() as Rect
        assertEquals(780.0, angled.edges[0].length, 1.5)
        assertEquals(100.0, angled.edges[2].length, 1.5)
    }

    @Test
    fun dockingAndRemeasuringKeepTheJunctionShared() {
        val line = Segment(1, Pt(0, 0), Pt(400, 0), 400)
        val other = Segment(2, Pt(450, 35), Pt(700, 310))
        val sketch = Sketch().add(other).add(line)
        assertEquals(other.a, sketch.snap(454f, 33f, 8f, 0f, null, line.a, 1).at)
        assertEquals(false, sketch.snap(400f, 0f, 8f, 0f, null, line.a, 1).joined)
        val joined = sketch.dragEnd(1, false, other.a, toScale = true, join = true)
        assertEquals(other.a, joined.shapes.last().points.last())
        assertEquals(400.0, joined.shapes.last().edges.first().length, 0.8)
        val changed = joined.put(1050)
        assertEquals(changed.shapes.first().points.first(), changed.shapes.last().points.last())
        assertEquals(joined.shapes, changed.undo().shapes)
    }

    @Test
    fun theOneSketchOfAnEarlierVersionBecomesTheFirstOfTheList() {
        val segment = Segment(1, Pt(0, 0), Pt(2345, 0), mm = 2345)
        val expected = SketchDoc(
            id = 1_700_000_000_000,
            created = 1_700_000_000_000,
            name = null,
            background = Background.Plan,
            sketch = Sketch(
                shapes = listOf(segment, Rect(2, Pt(0, 0), Pt(4000, 1500), widthMm = 4000)),
                target = SideRef(2, 1),
                past = listOf(listOf(Segment(1, Pt(0, 0), Pt(2000, 0)))),
            ),
        )
        assertEquals(listOf(expected), migratedSketches(oldMm, grid = null, now = 1_700_000_000_000))

        val grid = """{"shapes":[{"type":"segment","id":1,"a":{"x":1,"y":2},"b":{"x":5,"y":2}}]}"""
        assertEquals(
            "one counted in dot spacings is scaled to millimetres",
            listOf(Segment(1, Pt(500, 1000), Pt(2500, 1000))),
            migratedSketches(null, grid, now = 5).single().sketch.shapes,
        )
        assertEquals("nothing drawn leaves the list empty", emptyList<SketchDoc>(), migratedSketches("""{"shapes":[]}""", null, 5))
        assertEquals(emptyList<SketchDoc>(), migratedSketches(null, null, 5))
        assertEquals("unreadable data is dropped", emptyList<SketchDoc>(), migratedSketches("{not json", null, 5))
    }

    @Test
    fun theStoreMovesTheOldSketchIntoTheListBeforeAnythingReadsIt() = runBlocking {
        val file = File.createTempFile("zamer", ".preferences_pb").apply { delete() }
        val oldScope = CoroutineScope(Dispatchers.IO + Job())
        val old = PreferenceDataStoreFactory.create(scope = oldScope) { file }
        old.edit { it[SKETCH] = oldMm }
        oldScope.coroutineContext[Job]!!.cancelAndJoin()

        val scope = CoroutineScope(Dispatchers.IO + Job())
        val store = PreferenceDataStoreFactory.create(migrations = listOf(SketchListMigration), scope = scope) { file }
        val p = store.data.first()
        val docs = StoreJson.decodeFromString<List<SketchDoc>>(p[SKETCHES]!!)
        assertEquals(2, docs.single().sketch.shapes.size)
        assertNull("the old key is gone, so it migrates once", p[SKETCH])
        scope.coroutineContext[Job]!!.cancelAndJoin()
        file.delete()
        Unit
    }

    @Test
    fun sketchesSurviveAJsonRoundTrip() {
        val docs = listOf(
            SketchDoc(2, 200, "Kitchen", Background.Photo("a.jpg", 2560, 1920), Sketch().add(Segment(5, Pt(10, 10), Pt(900, 10)))),
            SketchDoc(1, 100),
        )
        assertEquals(docs, StoreJson.decodeFromString<List<SketchDoc>>(StoreJson.encodeToString(docs)))
    }

    @Test
    fun aMeasuredSideOnAPlanIsRedrawnButOnAPhotoOnlyLabelled() {
        val wall = Segment(1, Pt(100, 100), Pt(600, 100))
        val next = Segment(2, Pt(600, 100), Pt(600, 400))
        val plan = SketchDoc(1, 1, sketch = Sketch().add(next).add(wall)).put(3000)
        assertEquals(Segment(1, Pt(100, 100), Pt(3100, 100), mm = 3000), plan.sketch.shapes[1])
        assertEquals("the joined wall follows on a plan", Pt(3100, 100), (plan.sketch.shapes[0] as Segment).a)

        val photo = SketchDoc(1, 1, background = Background.Photo("p.jpg", 4000, 3000), sketch = Sketch().add(next).add(wall)).put(3000)
        assertEquals(listOf(next, wall.copy(mm = 3000)), photo.sketch.shapes)

        val room = Rect(3, Pt(0, 0), Pt(800, 600))
        val labelled = SketchDoc(1, 1, background = Background.Photo("p.jpg", 4000, 3000), sketch = Sketch().add(room)).put(4000).put(2500)
        assertEquals(room.copy(widthMm = 4000, heightMm = 2500), labelled.sketch.shapes.single())
        assertEquals("a photo still adds up the area", 10.0, labelled.sketch.totalArea!!, 1e-9)
        assertEquals("labelling can be undone", listOf(room.copy(widthMm = 4000)), labelled.sketch.undo().shapes)
    }

    @Test
    fun aPhotoHasNoGridSoAShapeDropsWhereItIsLeft() {
        val s = Sketch().add(Segment(1, Pt(100, 0), Pt(1100, 0)))
        assertEquals(Pt(380, 7), s.dropShift(1, 380.2f, 6.9f, reach = 0f, step = null))
        assertNull(SketchDoc(1, 1, background = Background.Photo("p.jpg", 10, 10)).grid)
    }

    @Test
    fun aBlankNameRemovesIt() {
        val doc = SketchDoc(1, 1)
        assertEquals("Hall", doc.renamed("  Hall ").name)
        assertNull(doc.renamed("Hall").renamed("   ").name)
    }
}
