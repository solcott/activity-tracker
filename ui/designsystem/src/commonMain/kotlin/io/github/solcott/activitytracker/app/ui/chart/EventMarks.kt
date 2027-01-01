package io.github.solcott.activitytracker.app.ui.chart

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.dp
import com.patrykandpatrick.vico.multiplatform.cartesian.CartesianDrawingContext
import com.patrykandpatrick.vico.multiplatform.cartesian.decoration.Decoration
import com.patrykandpatrick.vico.multiplatform.common.Position
import com.patrykandpatrick.vico.multiplatform.common.component.LineComponent
import com.patrykandpatrick.vico.multiplatform.common.component.TextComponent
import io.github.solcott.activitytracker.data.chart.ChartMarkLabels
import io.github.solcott.activitytracker.data.chart.MarkLabel

/**
 * A vertical line across the chart at each of the [groups]' marks, its text beside it at the top (or the bottom), on the text's own backing
 * and clear of the other marks' lines and texts ([ChartMarkLabels]). Every line is drawn before any text, so none crosses one.
 */
internal data class EventMarks(private val groups: List<EventMarkGroup>) : Decoration {
    override fun drawOverLayers(context: CartesianDrawingContext) {
        with(context) {
            val start = if (isLtr) layerBounds.left else layerBounds.right
            val marks = groups.flatMap { group ->
                group.marks.map { mark ->
                    val offset = (mark.x - ranges.minX) / ranges.xStep * layerDimensions.xSpacing + layerDimensions.startPadding - scroll
                    val x = start + layoutDirectionMultiplier * offset.toFloat()
                    group.line.drawVertical(this, x, layerBounds.top, layerBounds.bottom)
                    Placed(group, mark.text, MarkLabel(x, group.style.getWidth(this, mark.text), group.atBottom, group.early))
                }
            }
            val places = ChartMarkLabels.place(marks.map { it.label }, layerBounds.left, layerBounds.right, LABEL_GAP.pixels)
            marks.zip(places) { mark, place ->
                val style = mark.group.style
                val inset = place.row * style.getHeight(this, mark.text)
                style.draw(
                    this,
                    mark.text,
                    x = place.left,
                    y = if (mark.group.atBottom) layerBounds.bottom - inset else layerBounds.top + inset,
                    horizontalPosition = Position.Horizontal.End,
                    verticalPosition = if (mark.group.atBottom) Position.Vertical.Top else Position.Vertical.Bottom,
                )
            }
        }
    }

    private class Placed(val group: EventMarkGroup, val text: String, val label: MarkLabel)

    private companion object {
        val LABEL_GAP = 2.dp
    }
}

/** Marks drawn alike: their [line] and text [style], the text at the bottom with [atBottom], and before its line sooner when [early]. */
internal data class EventMarkGroup(
    val marks: List<EventMark>,
    val line: LineComponent,
    val style: TextComponent,
    val atBottom: Boolean = false,
    val early: Boolean = false,
)

/** [text] marked at [x], in data units. */
@Immutable internal data class EventMark(val x: Double, val text: String)
