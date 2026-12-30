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
import com.meistercharts.algorithms.layers.zoomedPaintingContext
import com.meistercharts.algorithms.layout.BoxIndex
import com.meistercharts.algorithms.layout.BoxLayoutCalculator
import com.meistercharts.algorithms.layout.LayoutDirection
import com.meistercharts.history.ReferenceEntryDataSeriesIndex
import com.meistercharts.model.category.CategoryIndex
import com.meistercharts.time.TimeRange
import it.neckar.geometry.Orientation
import it.neckar.geometry.Side
import org.junit.jupiter.api.Test

/**
 * The chart is zoomed: the centers of the four categories lie at -50, 50, 150 and 250 in the window of 300 px, see [zoomedPaintingContext].
 */
class BalloonTooltipPlacementSupportTest {
  private val paintingContext = zoomedPaintingContext()
  private val layout = BoxLayoutCalculator.layout(400.0, 4, LayoutDirection.LeftToRight)

  private var active: Int? = null

  @Test
  fun `a tooltip stands beside the painted category on the side with more space`() {
    val placement = categories(Orientation.Horizontal)

    active = 1
    assertThat(placement.coordinates.xAt(0, paintingContext)).isEqualTo(60.0)
    assertThat(placement.tooltipSide).isEqualTo(Side.Right)

    active = 3
    assertThat(placement.coordinates.xAt(0, paintingContext)).isEqualTo(240.0)
    assertThat(placement.tooltipSide).isEqualTo(Side.Left)

    //the center of the content area
    assertThat(placement.coordinates.yAt(0, paintingContext)).isEqualTo(100.0)
  }

  @Test
  fun `a tooltip of categories above each other stands below or above the painted category`() {
    val placement = categories(Orientation.Vertical)

    active = 1
    assertThat(placement.coordinates.yAt(0, paintingContext)).isEqualTo(60.0)
    assertThat(placement.tooltipSide).isEqualTo(Side.Bottom)

    active = 3
    assertThat(placement.coordinates.yAt(0, paintingContext)).isEqualTo(240.0)
    assertThat(placement.tooltipSide).isEqualTo(Side.Top)

    //the center of the content area
    assertThat(placement.coordinates.xAt(0, paintingContext)).isEqualTo(100.0)
  }

  @Test
  fun `a tooltip of a discrete data series stands below or above the painted series`() {
    val placement = DiscreteSeriesBalloonTooltipPlacementSupport(
      activeDataSeriesIndexProvider = { active?.let(::ReferenceEntryDataSeriesIndex) },
      tooltipLocationXProvider = { 77.0 },
      referenceEntryDataProvider = { null },
      contentAreaTimeRange = { TimeRange(0.0, 1.0) },
      boxLayout = { layout },
      //the first two series are hidden
      referenceEntryDataSeriesIndex2BoxIndex = { BoxIndex(it.value - 2) },
      dataSeriesHeight = { 20.0 },
    )
    assertThat(placement.coordinates.size(paintingContext)).isEqualTo(0)

    active = 3
    assertThat(placement.coordinates.size(paintingContext)).isEqualTo(1)
    assertThat(placement.coordinates.xAt(0, paintingContext)).isEqualTo(77.0)
    assertThat(placement.coordinates.yAt(0, paintingContext)).isEqualTo(60.0)
    assertThat(placement.tooltipSide).isEqualTo(Side.Bottom)

    active = 5
    assertThat(placement.coordinates.yAt(0, paintingContext)).isEqualTo(240.0)
    assertThat(placement.tooltipSide).isEqualTo(Side.Top)
  }

  @Test
  fun `there is no tooltip without an active category`() {
    val placement = categories(Orientation.Horizontal)
    assertThat(placement.coordinates.size(paintingContext)).isEqualTo(0)

    active = 0
    assertThat(placement.coordinates.size(paintingContext)).isEqualTo(1)
  }

  private fun categories(orientation: Orientation) = CategoryBalloonTooltipPlacementSupport(
    orientation = { orientation },
    activeCategoryIndexProvider = { active?.let(::CategoryIndex) },
    boxLayout = { layout },
    categorySize = { 20.0 },
  )
}
