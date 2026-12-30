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
package com.meistercharts.charts

import assertk.*
import assertk.assertions.*
import com.meistercharts.algorithms.layers.LayerPaintingContext
import com.meistercharts.canvas.mock.MockLayerPaintingContext
import com.meistercharts.canvas.paintable.Paintable
import com.meistercharts.color.Color
import com.meistercharts.color.get
import com.meistercharts.model.Insets
import com.meistercharts.resources.svg.PathPaintable
import it.neckar.geometry.Coordinates
import it.neckar.geometry.Rectangle
import it.neckar.geometry.Size
import it.neckar.open.unit.other.px
import org.junit.jupiter.api.Test

/**
 * The window has 800 x 600 px and the content viewport the margins top 10, right 20, bottom 30 and left 40.
 */
class OverflowIndicatorPainterTest {
  private val paintingContext = MockLayerPaintingContext().also {
    with(it.chartSupport.rootChartState) {
      windowSize = Size(800.0, 600.0)
      contentViewportMargin = Insets.of(10.0, 20.0, 30.0, 40.0)
    }
  }

  private val painted = mutableListOf<Pair<String, Coordinates>>()

  private val painter = OverflowIndicatorPainter {
    topIndicator = TranslatingPaintable("top")
    rightIndicator = TranslatingPaintable("right")
    bottomIndicator = TranslatingPaintable("bottom")
    leftIndicator = TranslatingPaintable("left")
  }

  @Test
  fun `paints each indicator at its edge of the content viewport`() {
    painter.paintIndicators(top = true, right = true, bottom = true, left = true, paintingContext)

    assertThat(painted).containsExactlyInAnyOrder(
      "top" to Coordinates(0.0, 10.0),
      "right" to Coordinates(780.0, 0.0),
      "bottom" to Coordinates(0.0, 570.0),
      "left" to Coordinates(40.0, 0.0),
    )
  }

  @Test
  fun `leaves the translation as it was`() {
    painter.paintIndicators(top = true, right = true, bottom = true, left = true, paintingContext)

    assertThat(paintingContext.gc.translationX).isEqualTo(0.0)
    assertThat(paintingContext.gc.translationY).isEqualTo(0.0)
  }

  @Test
  fun `paints only the selected indicators`() {
    val selection = OverflowIndicatorPainter.MutableOverflowIndicatorsSelection()
    painter.paintIndicators(selection, paintingContext)
    assertThat(painted).isEmpty()

    selection.updateVertical(9.0, paintingContext.chartCalculator)
    selection.updateHorizontal(781.0, paintingContext.chartCalculator)
    painter.paintIndicators(selection, paintingContext)
    assertThat(painted.map { it.first }).containsExactlyInAnyOrder("top", "right")
  }

  @Test
  fun `selects a side only for a value beyond the edge of the content viewport`() {
    val calculator = paintingContext.chartCalculator

    fun sidesOf(x: @px Double, y: @px Double): List<String> {
      val selection = OverflowIndicatorPainter.MutableOverflowIndicatorsSelection()
      selection.updateHorizontal(x, calculator)
      selection.updateVertical(y, calculator)
      return selection.sides()
    }

    assertThat(sidesOf(40.0, 10.0)).isEmpty()
    assertThat(sidesOf(780.0, 570.0)).isEmpty()
    assertThat(sidesOf(39.0, 9.0)).containsExactly("top", "left")
    assertThat(sidesOf(781.0, 571.0)).containsExactly("right", "bottom")
    assertThat(sidesOf(Double.NaN, Double.NaN)).isEmpty()
  }

  @Test
  fun `collects the sides of several values until the reset`() {
    val calculator = paintingContext.chartCalculator
    val selection = OverflowIndicatorPainter.MutableOverflowIndicatorsSelection()

    listOf(39.0, 400.0, 781.0).forEach { selection.updateHorizontal(it, calculator) }
    listOf(9.0, 300.0, 571.0).forEach { selection.updateVertical(it, calculator) }
    assertThat(selection.sides()).containsExactly("top", "right", "bottom", "left")

    selection.reset()
    assertThat(selection.sides()).isEmpty()
  }

  @Test
  fun `the default triangles lie inside the viewport with their tip at the edge`() {
    val style = OverflowIndicatorPainter().style

    assertThat(style.topIndicator.boundingBox(paintingContext)).isEqualTo(Rectangle(-7.5, 0.0, 15.0, 10.0))
    assertThat(style.bottomIndicator.boundingBox(paintingContext)).isEqualTo(Rectangle(-7.5, -10.0, 15.0, 10.0))
    assertThat(style.leftIndicator.boundingBox(paintingContext)).isEqualTo(Rectangle(0.0, -7.5, 10.0, 15.0))
    assertThat(style.rightIndicator.boundingBox(paintingContext)).isEqualTo(Rectangle(-10.0, -7.5, 10.0, 15.0))

    //The tip is the origin of the path: alignment point and offset cancel each other out
    listOf(style.topIndicator, style.bottomIndicator, style.leftIndicator, style.rightIndicator).forEach {
      val triangle = it as PathPaintable
      assertThat(triangle.offset.x + triangle.alignmentPoint.x).isEqualTo(0.0)
      assertThat(triangle.offset.y + triangle.alignmentPoint.y).isEqualTo(0.0)
    }
  }

  @Test
  fun `applies color, stroke and size to all four default triangles`() {
    val style = OverflowIndicatorPainter {
      applyDefaultIndicators(fill = Color.red, stroke = Color.blue, strokeWidth = 3.0, arrowHeadLength = 4.0, arrowHeadWidth = 6.0)
    }.style

    val triangles = listOf(style.topIndicator, style.rightIndicator, style.bottomIndicator, style.leftIndicator).map { it as PathPaintable }

    assertThat(triangles.map { it.size }).containsExactly(Size(6.0, 4.0), Size(4.0, 6.0), Size(6.0, 4.0), Size(4.0, 6.0))
    triangles.forEach {
      assertThat(it.fill.get()).isEqualTo(Color.red.get())
      assertThat(it.stroke.get()).isEqualTo(Color.blue.get())
      assertThat(it.strokeWidth).isEqualTo(3.0)
    }
  }

  private fun OverflowIndicatorPainter.MutableOverflowIndicatorsSelection.sides(): List<String> = buildList {
    if (top) add("top")
    if (right) add("right")
    if (bottom) add("bottom")
    if (left) add("left")
  }

  /**
   * Translates to its location without restoring it, as [PathPaintable] does, and records where that is on the canvas
   */
  private inner class TranslatingPaintable(private val name: String) : Paintable {
    override fun boundingBox(paintingContext: LayerPaintingContext): Rectangle = Rectangle.zero

    override fun paint(paintingContext: LayerPaintingContext, x: Double, y: Double) {
      val gc = paintingContext.gc
      gc.translate(x, y)
      painted.add(name to Coordinates(gc.translationX, gc.translationY))
    }
  }
}
