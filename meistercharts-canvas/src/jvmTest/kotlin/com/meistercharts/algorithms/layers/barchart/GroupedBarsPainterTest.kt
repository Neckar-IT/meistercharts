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
package com.meistercharts.algorithms.layers.barchart

import assertk.*
import assertk.assertions.*
import com.meistercharts.canvas.mock.MockLayerPaintingContext
import com.meistercharts.canvas.mock.PaintedText
import com.meistercharts.canvas.mock.RectangleRecordingContext
import com.meistercharts.model.category.Category
import com.meistercharts.model.category.CategoryIndex
import com.meistercharts.model.category.DefaultCategorySeriesModel
import com.meistercharts.model.category.DefaultSeries
import com.meistercharts.range.ValueRange
import it.neckar.geometry.AxisOrientationX
import it.neckar.geometry.AxisOrientationY
import it.neckar.geometry.Orientation
import it.neckar.geometry.Rectangle
import it.neckar.geometry.Size
import it.neckar.open.i18n.TextKey
import org.junit.jupiter.api.Test

/**
 * The content area is 100 px wide and high, so a value range of 10 has 10 px for each 1.0. The category is 40 px wide and
 * its center lies at 50 px. A bar is 14 px thick, the gap between two bars is 1 px. A character is 10 px wide, a line 19 px high.
 */
class GroupedBarsPainterTest {
  private val gc = RectangleRecordingContext()
  private val paintingContext = MockLayerPaintingContext().copy(gc = gc)
  private val chartState = paintingContext.chartSupport.rootChartState.also {
    it.contentAreaSize = Size(100.0, 100.0)
    it.windowSize = Size(100.0, 100.0)
    it.axisOrientationX = AxisOrientationX.OriginAtLeft
    it.axisOrientationY = AxisOrientationY.OriginAtBottom
  }

  private var valueRange: ValueRange = ValueRange.linear(0.0, 10.0)
  private val painter = GroupedBarsPainter {
    valueRangeProvider = { this@GroupedBarsPainterTest.valueRange }
    overflowIndicatorPainter = null
  }

  @Test
  fun `the vertical bars of a category stand side by side with their label above`() {
    paintVertical(3.0, 5.0)

    assertThat(gc.filledRectangles).containsExactly(Rectangle(35.5, 70.0, 14.0, 30.0), Rectangle(50.5, 50.0, 14.0, 50.0))
    assertThat(gc.paintedTexts).containsExactly(
      PaintedText("3", Rectangle(37.5, 46.0, 10.0, 19.0)),
      PaintedText("5", Rectangle(52.5, 26.0, 10.0, 19.0)),
    )
  }

  @Test
  fun `a negative vertical bar hangs from zero with its label below`() {
    valueRange = ValueRange.linear(-5.0, 5.0)

    paintVertical(-3.0)

    assertThat(gc.filledRectangles).containsExactly(Rectangle(43.0, 50.0, 14.0, 30.0))
    assertThat(gc.paintedTexts).containsExactly(PaintedText("-3", Rectangle(40.0, 85.0, 20.0, 19.0)))
  }

  @Test
  fun `a horizontal bar has its label above the end of the bar`() {
    paintHorizontal(3.0)

    assertThat(gc.filledRectangles).containsExactly(Rectangle(0.0, 43.0, 30.0, 14.0))
    assertThat(gc.paintedTexts).containsExactly(PaintedText("3", Rectangle(18.0, 19.0, 10.0, 19.0)))
  }

  @Test
  fun `the label of a horizontal bar shorter than the label starts at the end of the bar`() {
    paintHorizontal(1.0)

    assertThat(gc.filledRectangles).containsExactly(Rectangle(0.0, 43.0, 10.0, 14.0))
    assertThat(gc.paintedTexts.single().area.left).isEqualTo(2.0)
  }

  @Test
  fun `a bar ends at the edge of the viewport`() {
    paintVertical(25.0)
    paintHorizontal(25.0)

    assertThat(gc.filledRectangles).containsExactly(Rectangle(43.0, 0.0, 14.0, 100.0), Rectangle(0.0, 43.0, 100.0, 14.0))
  }

  @Test
  fun `a bar starts at the end of the value range next to zero`() {
    valueRange = ValueRange.linear(5.0, 15.0)
    paintVertical(8.0)

    valueRange = ValueRange.linear(-15.0, -5.0)
    paintVertical(-8.0)

    assertThat(gc.filledRectangles).containsExactly(Rectangle(43.0, 70.0, 14.0, 30.0), Rectangle(43.0, 0.0, 14.0, 30.0))
  }

  @Test
  fun `a value beyond the end of the value range next to zero has no bar`() {
    valueRange = ValueRange.linear(5.0, 15.0)
    paintVertical(5.0)
    paintHorizontal(4.0)

    valueRange = ValueRange.linear(-15.0, -5.0)
    paintVertical(-5.0)
    paintHorizontal(-4.0)

    assertThat(gc.filledRectangles).isEmpty()
  }

  @Test
  fun `a missing value has neither bar nor label but keeps its place`() {
    paintVertical(Double.NaN, 5.0)
    paintHorizontal(5.0, Double.NaN)

    assertThat(gc.filledRectangles).containsExactly(Rectangle(50.5, 50.0, 14.0, 50.0), Rectangle(0.0, 35.5, 50.0, 14.0))
    assertThat(gc.paintedTexts.map { it.text }).containsExactly("5", "5")
  }

  @Test
  fun `bars and labels can be hidden`() {
    painter.configuration.showBars = false
    paintVertical(3.0)
    paintHorizontal(3.0)

    assertThat(gc.filledRectangles).isEmpty()
    assertThat(gc.paintedTexts).hasSize(2)

    gc.paintedTexts.clear()
    painter.configuration.showBars = true
    painter.configuration.showValueLabel = false
    paintVertical(3.0)
    paintHorizontal(3.0)

    assertThat(gc.filledRectangles).hasSize(2)
    assertThat(gc.paintedTexts).isEmpty()
  }

  private fun paintVertical(vararg values: Double) {
    val model = oneCategory(*values)
    painter.layout(paintingContext, CategorySize, model, Orientation.Vertical)
    gc.resetTransform()
    gc.translate(50.0, 0.0)
    painter.paintCategoryVertical(paintingContext, CategorySize, CategoryIndex.zero, isLast = true, model)
  }

  private fun paintHorizontal(vararg values: Double) {
    val model = oneCategory(*values)
    painter.layout(paintingContext, CategorySize, model, Orientation.Horizontal)
    gc.resetTransform()
    gc.translate(0.0, 50.0)
    painter.paintCategoryHorizontal(paintingContext, CategorySize, CategoryIndex.zero, isLast = true, model)
  }

  private fun oneCategory(vararg values: Double): DefaultCategorySeriesModel {
    return DefaultCategorySeriesModel(listOf(Category(TextKey.simple("2026"))), values.map { DefaultSeries("series", listOf(it)) })
  }

  private companion object {
    const val CategorySize: Double = 40.0
  }
}
