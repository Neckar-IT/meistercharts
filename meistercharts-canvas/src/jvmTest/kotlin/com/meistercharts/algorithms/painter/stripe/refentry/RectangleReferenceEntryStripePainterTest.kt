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
package com.meistercharts.algorithms.painter.stripe.refentry

import assertk.*
import assertk.assertions.*
import com.meistercharts.canvas.CanvasRenderingContext
import com.meistercharts.canvas.SnapConfiguration
import com.meistercharts.canvas.mock.MockLayerPaintingContext
import com.meistercharts.canvas.mock.PaintedText
import com.meistercharts.canvas.mock.RectangleRecordingContext
import com.meistercharts.color.Color
import com.meistercharts.history.DataSeriesId
import com.meistercharts.history.HistoryEnumSet
import com.meistercharts.history.ReferenceEntryData
import com.meistercharts.history.ReferenceEntryDataSeriesIndex
import com.meistercharts.history.ReferenceEntryDifferentIdsCount
import com.meistercharts.history.ReferenceEntryId
import com.meistercharts.history.historyConfiguration
import com.meistercharts.model.Insets
import it.neckar.geometry.AxisOrientationX
import it.neckar.geometry.Rectangle
import it.neckar.geometry.Size
import org.junit.jupiter.api.Test

/**
 * The window is 200 px wide, the content viewport covers 50..150 px. The stripe is 20 px high. A character is 10 px wide, a line
 * 19 px high.
 */
class RectangleReferenceEntryStripePainterTest {
  private val gc = StripeRecordingContext()
  private var paintingContext = MockLayerPaintingContext().copy(gc = gc).also {
    with(it.chartSupport.rootChartState) {
      windowSize = Size(200.0, 100.0)
      contentAreaSize = Size(200.0, 100.0)
      contentViewportMargin = Insets.of(0.0, 50.0, 0.0, 50.0)
    }
  }
  private val dataSeriesIndex = ReferenceEntryDataSeriesIndex.zero
  private val historyConfiguration = historyConfiguration {
    referenceEntryDataSeries(DataSeriesId(23), "RefEntry", null)
  }
  private val painter = RectangleReferenceEntryStripePainter {
    snapConfiguration = { SnapConfiguration.None }
  }

  @Test
  fun `an entry is a rectangle with a separator on both sides and its label in the center`() {
    paint(Entry(60.0, 100.0))

    assertThat(gc.rectangles).containsExactly(Rectangle(60.0, 0.0, 40.0, 20.0))
    assertThat(gc.separators).containsExactly(60.0, 100.0)
    assertThat(gc.texts).containsExactly(PaintedText("E1", Rectangle(70.0, 0.5, 20.0, 19.0)))
  }

  @Test
  fun `an entry ends at the edge of the content viewport`() {
    paint(Entry(20.0, 90.0), Entry(90.0, 180.0, id = 2))

    assertThat(gc.rectangles).containsExactly(Rectangle(50.0, 0.0, 40.0, 20.0), Rectangle(90.0, 0.0, 60.0, 20.0))
  }

  @Test
  fun `an entry outside the content viewport is not painted`() {
    paint(Entry(10.0, 40.0))
    paint(Entry(160.0, 190.0))
    paint(Entry(10.0, 40.0, count = 2))
    paint(Entry(160.0, 190.0, count = 2))

    assertThat(gc.rectangles).isEmpty()
    assertThat(gc.separators).isEmpty()
    assertThat(gc.texts).isEmpty()
  }

  @Test
  fun `several entries are one rectangle with their number and a gap of 2 px to the next one`() {
    paint(Entry(60.0, 100.0, count = 7))

    assertThat(gc.rectangles).containsExactly(Rectangle(60.0, 0.0, 38.0, 20.0))
    assertThat(gc.separators).isEmpty()
    assertThat(gc.texts).containsExactly(PaintedText("7", Rectangle(75.0, 0.5, 10.0, 19.0)))
  }

  @Test
  fun `an inverted axis paints the same rectangles`() {
    paintingContext.chartSupport.rootChartState.axisOrientationX = AxisOrientationX.OriginAtRight

    paint(Entry(100.0, 60.0), Entry(60.0, 20.0, count = 7))

    assertThat(gc.rectangles).containsExactly(Rectangle(60.0, 0.0, 40.0, 20.0), Rectangle(50.0, 0.0, 8.0, 20.0))
    assertThat(gc.separators).containsExactly(60.0, 100.0)
  }

  @Test
  fun `several entries on less than 3 px keep up to 1 px`() {
    paint(Entry(60.0, 62.5, count = 7))
    paint(Entry(60.0, 61.5, count = 7))
    paint(Entry(60.0, 60.5, count = 7))

    assertThat(gc.rectangles).containsExactly(Rectangle(60.0, 0.0, 1.0, 20.0), Rectangle(60.0, 0.0, 1.0, 20.0), Rectangle(60.0, 0.0, 0.5, 20.0))
  }

  @Test
  fun `separators can be hidden by color and by size`() {
    painter.configuration.separatorStroke = { null }
    paint(Entry(60.0, 100.0))
    painter.configuration.separatorStroke = Color.white
    painter.configuration.separatorSize = 0.0
    paint(Entry(60.0, 100.0))

    assertThat(gc.rectangles).hasSize(2)
    assertThat(gc.separators).isEmpty()
  }

  @Test
  fun `neither a missing nor a pending value nor an entry without ids is painted`() {
    paint(Entry(60.0, 70.0, id = ReferenceEntryId.NoValue.id), Entry(70.0, 80.0, id = ReferenceEntryId.Pending.id), Entry(80.0, 90.0, count = 0))

    assertThat(gc.rectangles).isEmpty()
    assertThat(gc.separators).isEmpty()
    assertThat(gc.texts).isEmpty()
  }

  /**
   * Lays out and paints one segment for each entry in a new frame
   */
  private fun paint(vararg entries: Entry) {
    paintingContext = paintingContext.copy(loopIndex = paintingContext.loopIndex.next())
    painter.layoutBegin(paintingContext, height = 20.0, dataSeriesIndex = dataSeriesIndex, historyConfiguration = historyConfiguration)
    val centers = entries.map {
      painter.layoutValueChange(
        paintingContext, dataSeriesIndex, it.startX, it.endX, it.startX * 100.0, it.endX * 100.0, Double.NaN,
        ReferenceEntryId(it.id), ReferenceEntryDifferentIdsCount(it.count), HistoryEnumSet.first, ReferenceEntryData.create(it.id, "E${it.id}"),
      )
    } + painter.layoutFinish(paintingContext, dataSeriesIndex)
    //No timestamp is active
    assertThat(centers.filterNot { it.isNaN() }).isEmpty()

    painter.paint(paintingContext, dataSeriesIndex)
  }

  private data class Entry(val startX: Double, val endX: Double, val id: Int = 1, val count: Int = 1)

  /**
   * Also records the x coordinate of every line. Each separator is as high as the stripe.
   */
  private class StripeRecordingContext(
    private val delegate: RectangleRecordingContext = RectangleRecordingContext(),
  ) : CanvasRenderingContext by delegate {
    val rectangles: MutableList<Rectangle> by delegate::filledRectangles
    val texts: MutableList<PaintedText> by delegate::paintedTexts
    val separators: MutableList<Double> = mutableListOf()

    override fun strokeLine(startX: Double, startY: Double, endX: Double, endY: Double) {
      assertThat(listOf(startX, startY, endY)).containsExactly(endX, 0.0, 20.0)
      separators.add(startX)
    }
  }
}
