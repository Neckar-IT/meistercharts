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
import com.meistercharts.model.BorderRadius
import com.meistercharts.model.Zoom
import com.meistercharts.range.ValueRange
import it.neckar.geometry.AxisOrientationX
import it.neckar.geometry.AxisOrientationY
import it.neckar.geometry.Orientation
import it.neckar.geometry.Rectangle
import it.neckar.open.provider.DoublesProvider
import org.junit.jupiter.api.Test

/**
 * The bar is 10 px thick and 100 px long, so a value range of 10 has 10 px for each 1.0. A character is 10 px wide, a line 19 px high.
 */
class StackedBarPaintablePaintTest {
  private val gc = RectangleRecordingContext()
  private val paintingContext = MockLayerPaintingContext().copy(gc = gc)
  private val chartState = paintingContext.chartSupport.rootChartState.also {
    it.axisOrientationX = AxisOrientationX.OriginAtLeft
    it.axisOrientationY = AxisOrientationY.OriginAtBottom
  }

  @Test
  fun `the segments of a vertical bar are stacked upwards from the origin at the bottom`() {
    verticalBar(3.0, 2.0).paint(paintingContext, 50.0, 200.0)

    assertThat(gc.filledRectangles).containsExactly(
      Rectangle(45.0, 170.0, 10.0, 30.0),
      Rectangle(45.0, 150.0, 10.0, 20.0),
    )
  }

  @Test
  fun `the segments of a vertical bar are stacked downwards from the origin at the top`() {
    chartState.axisOrientationY = AxisOrientationY.OriginAtTop

    verticalBar(3.0, 2.0).paint(paintingContext, 50.0, 200.0)

    assertThat(gc.filledRectangles).containsExactly(
      Rectangle(45.0, 200.0, 10.0, 30.0),
      Rectangle(45.0, 230.0, 10.0, 20.0),
    )
  }

  @Test
  fun `the segments of a horizontal bar are stacked to the right from the origin at the left`() {
    horizontalBar(3.0, 2.0).paint(paintingContext, 50.0, 200.0)

    assertThat(gc.filledRectangles).containsExactly(
      Rectangle(50.0, 195.0, 30.0, 10.0),
      Rectangle(80.0, 195.0, 20.0, 10.0),
    )
  }

  @Test
  fun `the segments of a horizontal bar are stacked to the left from the origin at the right`() {
    chartState.axisOrientationX = AxisOrientationX.OriginAtRight

    horizontalBar(3.0, 2.0).paint(paintingContext, 150.0, 200.0)

    assertThat(gc.filledRectangles).containsExactly(
      Rectangle(120.0, 195.0, 30.0, 10.0),
      Rectangle(100.0, 195.0, 20.0, 10.0),
    )
  }

  @Test
  fun `negative and positive segments start at zero of the value range`() {
    val bar = verticalBar(-2.0, 3.0)
    bar.configuration.valueRange = ValueRange.linear(-5.0, 5.0)

    bar.paint(paintingContext, 50.0, 200.0)

    assertThat(gc.filledRectangles).containsExactly(
      Rectangle(45.0, 150.0, 10.0, 20.0),
      Rectangle(45.0, 120.0, 10.0, 30.0),
    )
  }

  @Test
  fun `the size of a bar does not depend on the zoom of the chart`() {
    chartState.zoom = Zoom(4.0, 2.0)

    verticalBar(3.0).paint(paintingContext, 50.0, 200.0)
    gc.resetTransform()
    horizontalBar(3.0).paint(paintingContext, 50.0, 200.0)

    assertThat(gc.filledRectangles).containsExactly(
      Rectangle(45.0, 170.0, 10.0, 30.0),
      Rectangle(50.0, 195.0, 30.0, 10.0),
    )
  }

  @Test
  fun `a missing value leaves no space in a vertical bar`() {
    verticalBar(3.0, Double.NaN, 2.0).paint(paintingContext, 50.0, 200.0)

    assertThat(gc.filledRectangles).containsExactly(
      Rectangle(45.0, 170.0, 10.0, 30.0),
      Rectangle(45.0, 150.0, 10.0, 20.0),
    )
  }

  @Test
  fun `a missing value leaves no space in a horizontal bar`() {
    horizontalBar(3.0, Double.NaN, 2.0).paint(paintingContext, 50.0, 200.0)

    assertThat(gc.filledRectangles).containsExactly(
      Rectangle(50.0, 195.0, 30.0, 10.0),
      Rectangle(80.0, 195.0, 20.0, 10.0),
    )
  }

  @Test
  fun `a bar without any value paints neither background nor border`() {
    val bar = verticalBar(0.0, Double.NaN)
    bar.configuration.paintBackground = true
    bar.configuration.showBorder = true

    bar.paint(paintingContext, 50.0, 200.0)

    assertThat(gc.filledRectangles).isEmpty()
    assertThat(gc.strokedRectangles).isEmpty()
  }

  @Test
  fun `the background covers the whole bar and the border surrounds the segments`() {
    val bar = verticalBar(3.0, 2.0)
    bar.configuration.paintBackground = true
    bar.configuration.showBorder = true

    bar.paint(paintingContext, 50.0, 200.0)

    assertThat(gc.filledRectangles.first()).isEqualTo(Rectangle(45.0, 100.0, 10.0, 100.0))
    assertThat(gc.strokedRectangles).containsExactly(
      Rectangle(45.0, 100.0, 10.0, 100.0),
      Rectangle(45.0, 150.0, 10.0, 50.0),
    )
  }

  @Test
  fun `the remainders of a vertical bar fill the value range`() {
    val bar = verticalBar(-2.0, 3.0)
    bar.configuration.valueRange = ValueRange.linear(-5.0, 5.0)
    bar.configuration.showRemainderAsSegment = true

    bar.paint(paintingContext, 50.0, 200.0)

    val remainders = arrayOf(Rectangle(45.0, 100.0, 10.0, 20.0), Rectangle(45.0, 170.0, 10.0, 30.0))
    assertThat(gc.strokedRectangles).containsExactly(*remainders)
    assertThat(gc.filledRectangles.drop(2)).containsExactly(*remainders)
  }

  @Test
  fun `the remainders of a horizontal bar without a background color are only stroked`() {
    val bar = horizontalBar(-2.0, 3.0)
    bar.configuration.valueRange = ValueRange.linear(-5.0, 5.0)
    bar.configuration.showRemainderAsSegment = true
    bar.configuration.remainderSegmentBackgroundColor = { null }

    bar.paint(paintingContext, 50.0, 200.0)

    assertThat(gc.strokedRectangles).containsExactly(Rectangle(130.0, 195.0, 20.0, 10.0), Rectangle(50.0, 195.0, 30.0, 10.0))
    assertThat(gc.filledRectangles).hasSize(2)
  }

  @Test
  fun `a label stands beside the center of its segment`() {
    val bar = verticalBar(3.0, 4.0)
    bar.showLabels()

    bar.paint(paintingContext, 50.0, 200.0)

    //right aligned, 5 px beside the bar
    assertThat(gc.paintedTexts).containsExactly(
      PaintedText("3", Rectangle(30.0, 175.5, 10.0, 19.0)),
      PaintedText("4", Rectangle(30.0, 140.5, 10.0, 19.0)),
    )
  }

  @Test
  fun `a label that would overlap the label before is left out`() {
    val bar = verticalBar(3.0, 0.5, 4.0)
    bar.showLabels()

    bar.paint(paintingContext, 50.0, 200.0)

    assertThat(gc.paintedTexts.map { it.text }).containsExactly("3", "4")
  }

  @Test
  fun `a label that would cover zero is left out`() {
    val bar = verticalBar(1.0, 4.0)
    bar.showLabels()

    bar.paint(paintingContext, 50.0, 200.0)

    assertThat(gc.paintedTexts.map { it.text }).containsExactly("4")
  }

  @Test
  fun `the label of a segment that exceeds the value range stands at its visible part`() {
    val bar = verticalBar(4.0, 20.0)
    bar.showLabels()

    bar.paint(paintingContext, 50.0, 200.0)

    //40 to 100 px are visible, the center of the segment lies at 140 px
    assertThat(gc.paintedTexts.last()).isEqualTo(PaintedText("20", Rectangle(20.0, 120.5, 20.0, 19.0)))
  }

  @Test
  fun `the label of a segment that exceeds the value range downwards stands at its visible part`() {
    chartState.axisOrientationY = AxisOrientationY.OriginAtTop
    val bar = verticalBar(4.0, 20.0)
    bar.showLabels()

    bar.paint(paintingContext, 50.0, 200.0)

    assertThat(gc.paintedTexts.last()).isEqualTo(PaintedText("20", Rectangle(20.0, 260.5, 20.0, 19.0)))
  }

  @Test
  fun `the label of a horizontal segment that exceeds the value range stands at its visible part`() {
    val bar = horizontalBar(4.0, 20.0)
    bar.showLabels()

    bar.paint(paintingContext, 50.0, 200.0)
    gc.resetTransform()
    chartState.axisOrientationX = AxisOrientationX.OriginAtRight
    bar.paint(paintingContext, 150.0, 200.0)

    assertThat(gc.paintedTexts.filter { it.text == "20" }.map { it.area.center().x }).containsExactly(120.0, 80.0)
  }

  @Test
  fun `the label of a horizontal segment stands below its center`() {
    val bar = horizontalBar(3.0, 0.5, 4.0)
    bar.showLabels()

    bar.paint(paintingContext, 50.0, 200.0)

    assertThat(gc.paintedTexts.map { it.text }).containsExactly("3", "4")
    assertThat(gc.paintedTexts.map { it.area.center().x }).containsExactly(65.0, 105.0)
  }

  private fun verticalBar(vararg values: Double): StackedBarPaintable = StackedBarPaintable(10.0, 100.0) {
    applyOrientation(Orientation.Vertical)
    onlySegments(*values)
  }

  private fun horizontalBar(vararg values: Double): StackedBarPaintable = StackedBarPaintable(100.0, 10.0) {
    applyOrientation(Orientation.Horizontal)
    onlySegments(*values)
  }

  /**
   * Segments without gaps and rounded corners, no remainder, no label
   */
  private fun StackedBarPaintable.Configuration.onlySegments(vararg values: Double) {
    valuesProvider = DoublesProvider.forDoubles(*values)
    valueRange = ValueRange.linear(0.0, 10.0)
    segmentsGap = 0.0
    segmentRadii = BorderRadius.none
    showRemainderAsSegment = false
    showValueLabels = false
  }

  private fun StackedBarPaintable.showLabels() {
    configuration.showValueLabels = true
    configuration.maxValueLabelWidth = 100.0
  }
}
