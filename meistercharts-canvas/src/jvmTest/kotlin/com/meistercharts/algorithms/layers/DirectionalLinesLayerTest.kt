/*
 * Copyright 2023 Neckar IT GmbH, Mössingen, Germany
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.meistercharts.algorithms.layers

import assertk.*
import assertk.assertions.*
import com.meistercharts.algorithms.layers.axis.ValueAxisLayer
import com.meistercharts.algorithms.layers.axis.hudLayer
import com.meistercharts.algorithms.layers.linechart.LineStyle
import com.meistercharts.canvas.CanvasRenderingContext
import com.meistercharts.canvas.mock.MockCanvasRenderingContext
import com.meistercharts.canvas.mock.MockLayerPaintingContext
import com.meistercharts.events.EventConsumption
import com.meistercharts.model.Insets
import com.meistercharts.model.Vicinity
import com.meistercharts.range.ValueRange
import it.neckar.events.MouseMoveEvent
import it.neckar.geometry.AxisOrientationX
import it.neckar.geometry.AxisOrientationY
import it.neckar.geometry.Coordinates
import it.neckar.geometry.Direction
import it.neckar.geometry.Distance
import it.neckar.geometry.Side
import it.neckar.geometry.Size
import it.neckar.open.provider.CoordinatesProvider1
import it.neckar.open.provider.DoublesProvider
import it.neckar.open.provider.MultiDoublesProvider
import it.neckar.open.provider.MultiProvider
import org.junit.jupiter.api.Test

/**
 * The window is 200 px wide and 100 px high. The content viewport leaves out 10 px at the top, 20 px on the right, 30 px at the
 * bottom and 40 px on the left, the content area covers 50..150 px horizontally and 20..60 px vertically.
 */
class DirectionalLinesLayerTest {
  private val gc = LineRecordingContext()
  private val paintingContext = MockLayerPaintingContext().copy(gc = gc)
  private val chartSupport = paintingContext.chartSupport
  private val chartState = chartSupport.rootChartState.also {
    it.windowSize = Size(200.0, 100.0)
    it.contentAreaSize = Size(100.0, 40.0)
    it.windowTranslation = Distance.of(50.0, 20.0)
    it.contentViewportMargin = Insets.of(10.0, 20.0, 30.0, 40.0)
    it.axisOrientationX = AxisOrientationX.OriginAtLeft
    it.axisOrientationY = AxisOrientationY.OriginAtBottom
  }

  @Test
  fun `a line ends at the edge of the content viewport its direction points to`() {
    assertThat(linesFrom(Coordinates(100.0, 50.0))).containsExactly(
      Direction.CenterLeft to Line(100.0, 50.0, 40.0, 50.0),
      Direction.CenterRight to Line(100.0, 50.0, 180.0, 50.0),
      Direction.TopCenter to Line(100.0, 50.0, 100.0, 10.0),
      Direction.BottomCenter to Line(100.0, 50.0, 100.0, 70.0),
      Direction.TopLeft to Line(100.0, 50.0, 40.0, 10.0),
      Direction.BottomRight to Line(100.0, 50.0, 180.0, 70.0),
    )
  }

  @Test
  fun `a line can end at the edge of the window or of the content area`() {
    assertThat(linesFrom(Coordinates(100.0, 50.0), DirectionalLinesLayer.LineEndsAtMode.Window)).containsExactly(
      Direction.CenterLeft to Line(100.0, 50.0, 0.0, 50.0),
      Direction.CenterRight to Line(100.0, 50.0, 200.0, 50.0),
      Direction.TopCenter to Line(100.0, 50.0, 100.0, 0.0),
      Direction.BottomCenter to Line(100.0, 50.0, 100.0, 100.0),
      Direction.TopLeft to Line(100.0, 50.0, 0.0, 0.0),
      Direction.BottomRight to Line(100.0, 50.0, 200.0, 100.0),
    )
    assertThat(linesFrom(Coordinates(100.0, 50.0), DirectionalLinesLayer.LineEndsAtMode.WithinContentArea)).containsExactly(
      Direction.CenterLeft to Line(100.0, 50.0, 50.0, 50.0),
      Direction.CenterRight to Line(100.0, 50.0, 150.0, 50.0),
      Direction.TopCenter to Line(100.0, 50.0, 100.0, 20.0),
      Direction.BottomCenter to Line(100.0, 50.0, 100.0, 60.0),
      Direction.TopLeft to Line(100.0, 50.0, 50.0, 20.0),
      Direction.BottomRight to Line(100.0, 50.0, 150.0, 60.0),
    )
  }

  @Test
  fun `a line within the content area ends at the edge of the window when the content area reaches beyond it`() {
    chartState.windowTranslation = Distance.of(-10.0, -5.0)
    chartState.contentAreaSize = Size(300.0, 200.0)

    assertThat(linesFrom(Coordinates(100.0, 50.0), DirectionalLinesLayer.LineEndsAtMode.WithinContentArea)).contains(
      Direction.TopLeft to Line(100.0, 50.0, 0.0, 0.0),
    )
    assertThat(linesFrom(Coordinates(100.0, 50.0), DirectionalLinesLayer.LineEndsAtMode.WithinContentArea)).contains(
      Direction.BottomRight to Line(100.0, 50.0, 200.0, 100.0),
    )
  }

  @Test
  fun `the gap moves the start of the line into its direction`() {
    val lines = linesFrom(Coordinates(100.0, 50.0)) {
      anchorGapHorizontal = MultiDoublesProvider.always(5.0)
      anchorGapVertical = MultiDoublesProvider.always(7.0)
    }

    assertThat(lines).containsExactly(
      Direction.CenterLeft to Line(95.0, 50.0, 40.0, 50.0),
      Direction.CenterRight to Line(105.0, 50.0, 180.0, 50.0),
      Direction.TopCenter to Line(100.0, 43.0, 100.0, 10.0),
      Direction.BottomCenter to Line(100.0, 57.0, 100.0, 70.0),
      Direction.TopLeft to Line(95.0, 43.0, 40.0, 10.0),
      Direction.BottomRight to Line(105.0, 57.0, 180.0, 70.0),
    )
  }

  @Test
  fun `a line that starts outside the content viewport enters it`() {
    assertThat(linesFrom(Coordinates(190.0, 50.0))).contains(Direction.CenterLeft to Line(190.0, 50.0, 40.0, 50.0))
    assertThat(linesFrom(Coordinates(30.0, 50.0))).contains(Direction.CenterRight to Line(30.0, 50.0, 180.0, 50.0))
  }

  @Test
  fun `a line that starts beyond the edge its direction points to is not painted`() {
    assertThat(linesFrom(Coordinates(190.0, 50.0)).map { it.first }).containsExactly(Direction.CenterLeft, Direction.TopCenter, Direction.BottomCenter, Direction.TopLeft)
    assertThat(linesFrom(Coordinates(30.0, 50.0)).map { it.first }).containsExactly(Direction.CenterRight, Direction.TopCenter, Direction.BottomCenter, Direction.BottomRight)
    assertThat(linesFrom(Coordinates(100.0, 80.0)).map { it.first }).containsExactly(Direction.CenterLeft, Direction.CenterRight, Direction.TopCenter, Direction.TopLeft)
    assertThat(linesFrom(Coordinates(100.0, 5.0)).map { it.first }).containsExactly(Direction.CenterLeft, Direction.CenterRight, Direction.BottomCenter, Direction.BottomRight)
  }

  @Test
  fun `a gap that reaches beyond the edge leaves no line`() {
    val directions = linesFrom(Coordinates(175.0, 50.0)) { anchorGapHorizontal = MultiDoublesProvider.always(10.0) }.map { it.first }

    assertThat(directions).containsExactly(Direction.CenterLeft, Direction.TopCenter, Direction.BottomCenter, Direction.TopLeft)
  }

  @Test
  fun `a line without a location is not painted`() {
    assertThat(linesFrom(Coordinates(Double.NaN, 50.0))).isEmpty()
    assertThat(linesFrom(Coordinates(100.0, Double.NaN))).isEmpty()
  }

  @Test
  fun `the mouse activates the nearest line within 10 px and only that line has the active style`() {
    val layer = DirectionalLinesLayer(DirectionalLinesLayer.Configuration(locations(Coordinates(100.0, 20.0), Coordinates(100.0, 32.0)))) {
      lineStyles = MultiProvider.always(LineStyle(lineWidth = 1.0))
      activeLineStyles = MultiProvider.always(LineStyle(lineWidth = 3.0))
    }
    val interactions = layer.mouseOverInteractions()

    paint(layer)
    assertThat(gc.lineWidths).containsExactly(1.0, 1.0)

    interactions.moveMouseTo(Coordinates(120.0, 27.0))
    paint(layer)
    assertThat(gc.lineWidths).containsExactly(1.0, 3.0)

    interactions.moveMouseTo(Coordinates(120.0, 43.0))
    assertThat(layer.configuration.activeLineIndex).isEqualTo(DirectionalLinesLayer.LineIndex.None)

    interactions.moveMouseTo(Coordinates(120.0, 20.0))
    assertThat(layer.configuration.activeLineIndex).isEqualTo(0)

    interactions.moveMouseTo(null)
    assertThat(layer.configuration.activeLineIndex).isEqualTo(DirectionalLinesLayer.LineIndex.None)
  }

  @Test
  fun `the line of a HUD element runs from the value axis into the chart`() {
    assertThat(thresholdLine(Side.Left, Vicinity.Outside)).isEqualTo(Line(40.0, 40.0, 180.0, 40.0))
    assertThat(thresholdLine(Side.Right, Vicinity.Outside)).isEqualTo(Line(180.0, 40.0, 40.0, 40.0))
    assertThat(thresholdLine(Side.Top, Vicinity.Outside)).isEqualTo(Line(100.0, 10.0, 100.0, 70.0))
    assertThat(thresholdLine(Side.Bottom, Vicinity.Outside)).isEqualTo(Line(100.0, 70.0, 100.0, 10.0))
  }

  @Test
  fun `the line starts behind the arrow head when the HUD element lies inside the chart`() {
    assertThat(thresholdLine(Side.Left, Vicinity.Inside)).isEqualTo(Line(48.0, 40.0, 180.0, 40.0))
    assertThat(thresholdLine(Side.Right, Vicinity.Inside)).isEqualTo(Line(172.0, 40.0, 40.0, 40.0))
    assertThat(thresholdLine(Side.Top, Vicinity.Inside)).isEqualTo(Line(100.0, 18.0, 100.0, 70.0))
    assertThat(thresholdLine(Side.Bottom, Vicinity.Inside)).isEqualTo(Line(100.0, 62.0, 100.0, 10.0))
  }

  /**
   * The line of the threshold 5 on an axis from 0 to 10 whose line lies on the edge of the content viewport
   */
  private fun thresholdLine(side: Side, tickOrientation: Vicinity): Line {
    val axis = ValueAxisLayer("", ValueRange.linear(0.0, 10.0)) {
      this.side = side
      this.tickOrientation = tickOrientation
      axisLineWidth = 0.0
      //The axis line lies at the outer end of an axis with its ticks inside, and at the inner end otherwise
      size = 10.0
      margin = when (tickOrientation) {
        Vicinity.Inside -> Insets.of(10.0, 20.0, 30.0, 40.0)
        Vicinity.Outside -> Insets.of(0.0, 10.0, 20.0, 30.0)
      }
    }
    val hud = axis.hudLayer(DoublesProvider.forValues(5.0)).also { it.configuration.arrowHeadLength = MultiDoublesProvider.always(8.0) }
    axis.layout(paintingContext)
    hud.layout(paintingContext)

    paint(DirectionalLinesLayer.createForValueAxisAndHud(axis, hud))
    return gc.lines.single()
  }

  /**
   * One line for each direction from [location], without the ones that are not painted
   */
  private fun linesFrom(
    location: Coordinates,
    lineEndsAtMode: DirectionalLinesLayer.LineEndsAtMode = DirectionalLinesLayer.LineEndsAtMode.WithinContentViewport,
    configure: DirectionalLinesLayer.Configuration.() -> Unit = {},
  ): List<Pair<Direction, Line>> {
    return directions.flatMap { direction ->
      paint(
        DirectionalLinesLayer(DirectionalLinesLayer.Configuration(locations(location), MultiProvider.always(direction))) {
          this.lineEndsAtMode = { lineEndsAtMode }
          configure()
        },
      )
      gc.lines.map { direction to it }
    }
  }

  private fun DirectionalLinesInteractionLayer.moveMouseTo(location: Coordinates?) {
    assertThat(handle(MouseMoveEvent(1.0, location), chartSupport)).isEqualTo(EventConsumption.Ignored)
  }

  private fun paint(layer: DirectionalLinesLayer) {
    gc.lines.clear()
    gc.lineWidths.clear()
    layer.layout(paintingContext)
    layer.paint(paintingContext)
  }

  private fun locations(vararg locations: Coordinates): CoordinatesProvider1<LayerPaintingContext> = object : CoordinatesProvider1<LayerPaintingContext> {
    override fun size(param1: LayerPaintingContext): Int = locations.size
    override fun xAt(index: Int, param1: LayerPaintingContext): Double = locations[index].x
    override fun yAt(index: Int, param1: LayerPaintingContext): Double = locations[index].y
  }

  private data class Line(val startX: Double, val startY: Double, val endX: Double, val endY: Double)

  private class LineRecordingContext(
    private val delegate: MockCanvasRenderingContext = MockCanvasRenderingContext().also { it.canvasSize = Size(200.0, 100.0) },
  ) : CanvasRenderingContext by delegate {
    val lines: MutableList<Line> = mutableListOf()
    val lineWidths: MutableList<Double> = mutableListOf()

    override fun strokeLine(startX: Double, startY: Double, endX: Double, endY: Double) {
      lines.add(Line(startX, startY, endX, endY))
      lineWidths.add(lineWidth)
    }
  }

  private companion object {
    val directions: List<Direction> = listOf(
      Direction.CenterLeft,
      Direction.CenterRight,
      Direction.TopCenter,
      Direction.BottomCenter,
      Direction.TopLeft,
      Direction.BottomRight,
    )
  }
}
