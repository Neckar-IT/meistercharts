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
package com.meistercharts.algorithms.tooltip.balloon

import assertk.*
import assertk.assertions.*
import com.meistercharts.algorithms.layers.LayerPaintingContext
import com.meistercharts.canvas.CanvasRenderingContext
import com.meistercharts.canvas.mock.MockLayerPaintingContext
import com.meistercharts.canvas.mock.RectangleRecordingContext
import com.meistercharts.canvas.paintable.RectanglePaintable
import com.meistercharts.canvas.saved
import com.meistercharts.color.Color
import com.meistercharts.model.BorderRadius
import com.meistercharts.model.Insets
import com.meistercharts.style.BoxStyle
import it.neckar.geometry.Coordinates
import it.neckar.geometry.Direction
import it.neckar.geometry.Rectangle
import it.neckar.geometry.Side
import it.neckar.geometry.Size
import it.neckar.open.provider.CoordinatesProvider1
import it.neckar.open.provider.MultiProvider1
import org.junit.jupiter.api.Test

/**
 * The content is 60 px wide and 40 px high, the paddings are 1 (top), 2 (right), 3 (bottom) and 4 px (left), so the box is 66 px wide and
 * 44 px high. The nose is 10 px long and 8 px wide; its tip lies at 0/0.
 */
class BalloonTooltipPaintableTest {
  private val gc = PathRecordingContext()
  private val paintingContext = MockLayerPaintingContext().copy(gc = gc)
  private val content = RectanglePaintable(60.0, 40.0, Color.red())

  @Test
  fun `the box lies on the opposite side of the nose with the content within its padding`() {
    expectBox(Side.Left, box = Rectangle(10.0, -21.0, 66.0, 44.0), content = Rectangle(14.0, -20.0, 60.0, 40.0))
    expectBox(Side.Right, box = Rectangle(-76.0, -21.0, 66.0, 44.0), content = Rectangle(-72.0, -20.0, 60.0, 40.0))
    expectBox(Side.Top, box = Rectangle(-34.0, 10.0, 66.0, 44.0), content = Rectangle(-30.0, 11.0, 60.0, 40.0))
    expectBox(Side.Bottom, box = Rectangle(-34.0, -54.0, 66.0, 44.0), content = Rectangle(-30.0, -53.0, 60.0, 40.0))
  }

  private fun expectBox(side: Side, box: Rectangle, content: Rectangle) {
    gc.forgetRecords()
    val tooltip = tooltip { noseSide = { side } }
    paint(tooltip)

    assertThat(gc.box(), "painted box at $side").isEqualTo(box)
    assertThat(gc.contents, "content at $side").containsExactly(content)
    assertThat(tooltip.boundingBox(paintingContext), "bounding box at $side").isEqualTo(box)
  }

  @Test
  fun `the nose has its width at the side of the box`() {
    expectNose(Side.Left, Coordinates(10.0, -4.0), Coordinates(10.0, 4.0))
    expectNose(Side.Right, Coordinates(-10.0, 4.0), Coordinates(-10.0, -4.0))
    expectNose(Side.Top, Coordinates(4.0, 10.0), Coordinates(-4.0, 10.0))
    expectNose(Side.Bottom, Coordinates(-4.0, -10.0), Coordinates(4.0, -10.0))
  }

  private fun expectNose(side: Side, start: Coordinates, end: Coordinates) {
    gc.forgetRecords()
    paint(tooltip { noseSide = { side } })

    assertThat(gc.noses, "nose at $side").containsExactly(Coordinates.origin, start, end)
  }

  @Test
  fun `the tooltip is painted at the given location`() {
    val tooltip = tooltip()

    gc.saved { tooltip.paint(paintingContext, 100.0, 200.0) }

    assertThat(gc.noses.first()).isEqualTo(Coordinates(100.0, 200.0))
    assertThat(gc.box()).isEqualTo(Rectangle(110.0, 179.0, 66.0, 44.0))
    assertThat(gc.contents).containsExactly(Rectangle(114.0, 180.0, 60.0, 40.0))
  }

  @Test
  fun `a radius leaves room for the nose`() {
    //10 px of the content and 1 px of padding above the nose, half of it covers 4 px
    val tooltip = tooltip { absoluteNosePosition(10.0, Direction.TopCenter); boxStyle = box(BorderRadius.of(20.0)) }

    paint(tooltip)

    assertThat(gc.radii()).isEqualTo(BorderRadius(topLeft = 7.0, topRight = 20.0, bottomRight = 20.0, bottomLeft = 20.0))
  }

  @Test
  fun `a radius is at most half of the shorter side`() {
    paint(tooltip { boxStyle = box(BorderRadius.of(500.0)); noseWidth = 0.0; relativeNosePosition(0.5) })

    //44 px high, 21 px of them above the nose
    assertThat(gc.radii()).isEqualTo(BorderRadius(topLeft = 21.0, topRight = 22.0, bottomRight = 22.0, bottomLeft = 22.0))
  }

  @Test
  fun `a nose at the corner has no negative radius`() {
    Side.entries.forEach { side ->
      listOf(0.0, 1.0).forEach { position ->
        gc.forgetRecords()
        paint(tooltip { noseSide = { side }; relativeNosePosition(position); boxStyle = box(BorderRadius.of(5.0)) })

        assertThat(gc.corners.minOf { it.radius }, "$side at $position").isEqualTo(0.0)
      }
    }
  }

  @Test
  fun `an absolute nose position counts from its direction`() {
    val size = Size(60.0, 40.0)

    fun distances(direction: Direction): Pair<Double, Double> = AbsoluteNosePositionCalculator(5.0, direction).let {
      it.calculateDistanceFromLeft(size) to it.calculateDistanceFromTop(size)
    }

    assertThat(distances(Direction.TopLeft)).isEqualTo(5.0 to 5.0)
    assertThat(distances(Direction.Center)).isEqualTo(35.0 to 25.0)
    assertThat(distances(Direction.BaseLineCenter)).isEqualTo(35.0 to 25.0)
    assertThat(distances(Direction.BottomRight)).isEqualTo(55.0 to 35.0)
  }

  @Test
  fun `a box without fill and border paints only its content`() {
    paint(tooltip { boxStyle = BoxStyle(fill = null, borderColor = null) })
    assertThat(gc.fills to gc.strokes).isEqualTo(0 to 0)
    assertThat(gc.contents).hasSize(1)

    paint(tooltip())
    assertThat(gc.fills to gc.strokes).isEqualTo(1 to 1)
  }

  @Test
  fun `each tooltip of the layer has its own content`() {
    val contents = listOf(RectanglePaintable(60.0, 40.0, Color.red()), RectanglePaintable(30.0, 20.0, Color.red()), RectanglePaintable(10.0, 10.0, Color.red()))
    val layer = BalloonTooltipLayer(
      BalloonTooltipLayer.Configuration(
        coordinates = coordinates(Coordinates(100.0, 100.0), Coordinates(200.0, 200.0), Coordinates(Double.NaN, 300.0)),
        tooltipContent = MultiProvider1 { index, _ -> contents[index] },
      )
    )
    layer.tooltipPainter.style.boxStyle = box()

    layer.layout(paintingContext)
    layer.paint(paintingContext)

    //the third one has no location
    assertThat(gc.contents).containsExactly(Rectangle(114.0, 80.0, 60.0, 40.0), Rectangle(214.0, 190.0, 30.0, 20.0))
  }

  private fun coordinates(vararg coordinates: Coordinates): CoordinatesProvider1<LayerPaintingContext> {
    return object : CoordinatesProvider1<LayerPaintingContext> {
      override fun size(param1: LayerPaintingContext): Int = coordinates.size
      override fun xAt(index: Int, param1: LayerPaintingContext): Double = coordinates[index].x
      override fun yAt(index: Int, param1: LayerPaintingContext): Double = coordinates[index].y
    }
  }

  private fun box(radii: BorderRadius? = null): BoxStyle {
    return BoxStyle(fill = Color.white, borderColor = Color.black, padding = Insets.of(1.0, 2.0, 3.0, 4.0), radii = radii)
  }

  private fun tooltip(configure: BalloonTooltipPaintable.Style.() -> Unit = {}): BalloonTooltipPaintable {
    return BalloonTooltipPaintable(content) {
      boxStyle = box()
      noseWidth = 8.0
      noseLength = 10.0
      configure()
    }
  }

  private fun paint(tooltip: BalloonTooltipPaintable) {
    gc.saved {
      tooltip.paint(paintingContext)
    }
  }

  /**
   * A rounded corner; the control point of the arc is the corner itself
   */
  private data class Corner(val location: Coordinates, val radius: Double)

  /**
   * Records the corners of the path in clockwise order, the points of the nose and the painted contents
   */
  private class PathRecordingContext(
    private val rectangles: RectangleRecordingContext = RectangleRecordingContext(),
  ) : CanvasRenderingContext by rectangles {
    val corners: MutableList<Corner> = mutableListOf()
    val noses: MutableList<Coordinates> = mutableListOf()
    val contents: MutableList<Rectangle> by rectangles::filledRectangles
    var fills: Int = 0
    var strokes: Int = 0

    fun forgetRecords() {
      corners.clear()
      noses.clear()
      contents.clear()
    }

    fun box(): Rectangle {
      val x = corners.map { it.location.x }
      val y = corners.map { it.location.y }
      return Rectangle(x.min(), y.min(), x.max() - x.min(), y.max() - y.min())
    }

    fun radii(): BorderRadius {
      val box = box()
      fun radius(x: Double, y: Double) = corners.single { it.location == Coordinates(x, y) }.radius
      return BorderRadius(radius(box.left, box.top), radius(box.right, box.top), radius(box.right, box.bottom), radius(box.left, box.bottom))
    }

    override fun moveTo(x: Double, y: Double) {
      noses.add(Coordinates(translationX + x, translationY + y))
    }

    override fun lineTo(x: Double, y: Double) {
      noses.add(Coordinates(translationX + x, translationY + y))
    }

    override fun arcTo(controlX: Double, controlY: Double, x: Double, y: Double, radius: Double) {
      corners.add(Corner(Coordinates(translationX + controlX, translationY + controlY), radius))
    }

    override fun fill() {
      fills++
    }

    override fun stroke() {
      strokes++
    }
  }
}
