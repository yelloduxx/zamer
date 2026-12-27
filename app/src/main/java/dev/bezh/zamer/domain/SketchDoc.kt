package dev.bezh.zamer.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
sealed interface Background {
    @Serializable
    @SerialName("plan")
    data object Plan : Background

    @Serializable
    @SerialName("photo")
    data class Photo(val file: String, val width: Int, val height: Int) : Background
}

@Serializable
data class SketchDoc(
    val id: Long,
    val created: Long,
    val name: String? = null,
    val background: Background = Background.Plan,
    val sketch: Sketch = Sketch(),
) {
    val grid: Int? get() = if (background == Background.Plan) GRID_MM else null

    fun put(mm: Int, toScale: Boolean = background == Background.Plan): SketchDoc {
        // On a photo the first dimension calibrates the drawing. Reuse the measured
        // geometry itself so undo, saving and reopening keep the same reference.
        val scale = when {
            !toScale -> null
            background == Background.Plan -> 1.0
            else -> sketch.shapes.firstNotNullOfOrNull { shape ->
                shape.edges.firstNotNullOfOrNull { edge ->
                    shape.sides[edge.side]?.takeIf { it > 0 }?.let { edge.length / it }
                }
            }
        }
        return copy(sketch = sketch.put(mm, toScale = scale != null, unitsPerMm = scale ?: 1.0))
    }

    fun renamed(title: String) = copy(name = title.trim().ifEmpty { null })
}
