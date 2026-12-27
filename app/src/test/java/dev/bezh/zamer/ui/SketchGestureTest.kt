package dev.bezh.zamer.ui

import android.graphics.Bitmap
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.bezh.zamer.data.Settings
import dev.bezh.zamer.domain.Background
import dev.bezh.zamer.domain.Pt
import dev.bezh.zamer.domain.Rect
import dev.bezh.zamer.domain.Segment
import dev.bezh.zamer.domain.SideRef
import dev.bezh.zamer.domain.Sketch
import dev.bezh.zamer.domain.SketchDoc
import dev.bezh.zamer.domain.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "ru-w360dp-h800dp-mdpi")
class SketchGestureTest : ComposeHostTest() {
    @Test
    fun lensTracksTheActualEndpointEvenWhenTheFingerIsElsewhere() {
        val size = Size(320f, 360f)
        val focus = Offset(93f, 175f)
        for (finger in listOf(Offset(190f, 292f), Offset(12f, 24f), Offset(304f, 40f))) {
            val lens = loupeCenter(finger, size, 48f, 36f, 56f)
            assertTrue((lens - finger).getDistance() > 75f)
            assertTrue(lens.x in 48f..272f && lens.y in 104f..312f)
            val bitmap = Bitmap.createBitmap(320, 360, Bitmap.Config.ARGB_8888)
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap.asImageBitmap()), size) {
                drawEndpointLoupe(finger, focus, Color.Black) {
                    drawCircle(Color.Green, 1.5f, focus)
                    drawCircle(Color.Red, 1.5f, focus + Offset(10f, 0f))
                }
            }
            val x = lens.x.toInt()
            val y = lens.y.toInt()
            assertEquals(Color.Green.toArgb(), bitmap.getPixel(x, y))
            assertEquals(Color.Red.toArgb(), bitmap.getPixel(x + 25, y))
            assertEquals(Color.Transparent.toArgb(), bitmap.getPixel(x + 42, y + 42))
        }
    }

    @Test
    fun rotateAndMoveWhileTheStoreStillReportsTheOldRectangle() {
        val box = Rect(5, Pt(70, 100), Pt(230, 200), 1600, 1000)
        val editor = SketchEditor()
        val original = SketchDoc(1, 1, sketch = Sketch(listOf(box)))
        var saved by mutableStateOf(original)
        fun visible() = editor.display(saved).sketch
        compose.setContent {
            SketchCanvas(
                sketch = visible(), background = Background.Photo("test", 300, 300), photo = null,
                tool = SketchTool.RECT, formatter = rememberFormatter(UnitSystem.METRIC, 3),
                fits = 0, settings = Settings(), picked = null, marker = null,
                onDraw = { _, _ -> error("Dragging the rectangle must not create a shape") },
                onSelect = { side -> editor.apply(saved) { it.sketch.copy(target = side) } },
                onEdit = {}, onPick = {}, onPlace = {}, onWrite = {},
                onMove = { id, shift -> editor.apply(saved) { it.sketch.move(id, shift) } },
                onRotate = { id, angle -> editor.apply(saved) { it.sketch.rotate(id, angle) } },
                onDragEnd = { _, _, _, _ -> error("Wrong handle") },
                onPickUp = {}, onTouch = {}, modifier = Modifier.size(300.dp).testTag("box"),
            )
        }
        val canvas = compose.onNodeWithTag("box")
        canvas.performTouchInput { click(Offset(150f, 150f)) }
        compose.runOnIdle { assertEquals(SideRef(5, 0), visible().target) }
        canvas.performTouchInput { swipe(Offset(230f, 200f), Offset(100f, 230f)) }
        compose.runOnIdle {
            val rotated = visible().shapes.single() as Rect
            assertEquals(Math.PI / 2, rotated.angle, 1e-5)
            assertEquals(box.sides, rotated.sides)
            assertEquals(box.centerX, rotated.centerX, 0.01)
        }
        canvas.performTouchInput { swipe(Offset(150f, 150f), Offset(170f, 120f)) }
        compose.runOnIdle {
            val moved = visible().shapes.single() as Rect
            assertEquals(170.0, moved.centerX, 0.01)
            assertEquals(120.0, moved.centerY, 0.01)
            assertEquals(Math.PI / 2, moved.angle, 1e-5)
            assertEquals(original, saved)
            assertEquals(box, visible().undo().undo().shapes.single())
            // Only the rotation has reached disk. A late emission must not undo the move.
            saved = saved.copy(name = "Stairs", sketch = visible().undo())
        }
        compose.runOnIdle {
            assertEquals("Stairs", editor.display(saved).name)
            assertEquals(170.0, (visible().shapes.single() as Rect).centerX, 0.01)
            assertEquals(original.sketch, editor.display(original.copy(id = 2)).sketch)
        }
    }

    @Test
    fun drawSelectAdjustEitherEndAndDeselect() {
        var sketch by mutableStateOf(Sketch())
        var snapping by mutableStateOf(false)
        var edited: SideRef? = null
        compose.setContent {
            SketchCanvas(
                sketch = sketch,
                background = Background.Photo("test", 300, 300),
                photo = null,
                tool = SketchTool.LINE,
                formatter = rememberFormatter(UnitSystem.CENTIMETRES, 3),
                fits = 0,
                settings = Settings(sketchSnapping = snapping),
                picked = null,
                marker = null,
                onDraw = { a, b -> sketch = sketch.add(Segment(1, a, b)) },
                onSelect = { sketch = sketch.copy(target = it) },
                onEdit = { edited = it },
                onPick = {}, onPlace = {}, onWrite = {},
                onMove = { id, shift -> sketch = sketch.move(id, shift) },
                onRotate = { _, _ -> },
                onDragEnd = { id, start, to, _ -> sketch = sketch.dragEnd(id, start, to, toScale = false) },
                onPickUp = { error("A selected segment should move without a long press") }, onTouch = {},
                modifier = Modifier.size(300.dp).testTag("drawing"),
            )
        }
        val canvas = compose.onNodeWithTag("drawing")
        canvas.performTouchInput { swipe(Offset(50f, 100f), Offset(230f, 106f)) }
        val drawn = Segment(1, Pt(50, 100), Pt(230, 106))
        compose.runOnIdle {
            assertEquals(drawn, sketch.shapes.single())
            sketch = sketch.put(1592, toScale = false)
        }
        canvas.performTouchInput { click(Offset(140f, 103f)) }
        compose.runOnIdle { assertEquals(SideRef(1, 0), sketch.target) }
        canvas.performTouchInput { swipe(Offset(230f, 106f), Offset(225f, 160f)) }
        val moved = drawn.copy(b = Pt(225, 160), mm = 1592)
        compose.runOnIdle {
            assertEquals(moved, sketch.shapes.single())
            assertEquals(drawn.copy(mm = 1592), sketch.undo().shapes.single())
            snapping = true
        }
        canvas.performTouchInput { swipe(Offset(50f, 100f), Offset(70f, 154f)) }
        val horizontal = moved.copy(a = Pt(70, 160))
        compose.runOnIdle {
            assertEquals(horizontal, sketch.shapes.single())
            snapping = false
        }
        canvas.performTouchInput {
            down(Offset(145f, 160f))
            moveTo(Offset(155f, 138f), delayMillis = 60)
            // No further move event before the finger lifts.
            updatePointerTo(0, Offset(162f, 127f))
            up()
        }
        compose.runOnIdle {
            assertEquals(horizontal.copy(a = Pt(87, 127), b = Pt(242, 127)), sketch.shapes.single())
            assertEquals(horizontal, sketch.undo().shapes.single())
            assertEquals(SideRef(1, 0), sketch.target)
        }
        canvas.performTouchInput { click(Offset(130f, 230f)) }
        compose.runOnIdle { assertNull(sketch.target) }
        canvas.performTouchInput { doubleClick(Offset(162f, 127f)) }
        compose.runOnIdle { assertEquals(SideRef(1, 0), edited) }
    }
}
