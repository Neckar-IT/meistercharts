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
package com.meistercharts.calc

import assertk.assertThat
import assertk.assertions.isCloseTo
import assertk.assertions.isEqualTo
import com.meistercharts.model.Zoom
import com.meistercharts.state.DefaultChartState
import com.meistercharts.tile.TileIndex
import com.meistercharts.time.TimeRange
import it.neckar.geometry.AxisOrientationX
import it.neckar.geometry.AxisOrientationY
import it.neckar.geometry.Size
import org.junit.jupiter.api.Test

/**
 * On an inverted axis the time decreases to the right and to the bottom.
 */
class InvertedTimeAxisTest {
  private val timeRange = TimeRange(10_000.0, 20_000.0)

  /**
   * The content area is 2000 x 1000 zoomed pixels large: 5 ms per pixel horizontally, 10 ms per pixel vertically
   */
  private val chartState = DefaultChartState().also {
    it.contentAreaSize = Size(1000.0, 500.0)
    it.zoom = Zoom(2.0, 2.0)
    it.axisOrientationX = AxisOrientationX.OriginAtRight
    it.axisOrientationY = AxisOrientationY.OriginAtBottom
  }

  /**
   * The tile starts at 200/100 zoomed pixels
   */
  private val tileCalculator = TileChartCalculator(chartState, TileIndex(0, 1, 0, 1), Size(200.0, 100.0))

  @Test
  fun `the time decreases within a tile`() {
    assertThat(tileCalculator.tile2timeX(0.0, timeRange)).isCloseTo(19_000.0, 0.0001)
    assertThat(tileCalculator.tile2timeX(50.0, timeRange)).isCloseTo(18_750.0, 0.0001)

    assertThat(tileCalculator.tile2timeY(0.0, timeRange)).isCloseTo(19_000.0, 0.0001)
    assertThat(tileCalculator.tile2timeY(50.0, timeRange)).isCloseTo(18_500.0, 0.0001)
  }

  @Test
  fun `a time converted to a tile location and back is the same time`() {
    assertThat(tileCalculator.tile2timeX(tileCalculator.time2tileX(18_300.0, timeRange), timeRange)).isCloseTo(18_300.0, 0.0001)
    assertThat(tileCalculator.tile2timeY(tileCalculator.time2tileY(18_300.0, timeRange), timeRange)).isCloseTo(18_300.0, 0.0001)
  }

  @Test
  fun `the visible time range of a tile ends at its origin`() {
    val visibleX = tileCalculator.visibleTimeRangeXinTile(timeRange)
    assertThat(visibleX.start).isCloseTo(18_000.0, 0.0001)
    assertThat(visibleX.end).isCloseTo(19_000.0, 0.0001)

    val visibleY = tileCalculator.visibleTimeRangeYinTile(timeRange)
    assertThat(visibleY.start).isCloseTo(18_000.0, 0.0001)
    assertThat(visibleY.end).isCloseTo(19_000.0, 0.0001)
  }

  @Test
  fun `a duration is a negative distance`() {
    assertThat(tileCalculator.timeDuration2zoomedX(0.0, timeRange)).isEqualTo(0.0)
    assertThat(tileCalculator.timeDuration2zoomedX(1_000.0, timeRange)).isCloseTo(-200.0, 0.0001)

    assertThat(tileCalculator.timeDuration2zoomedY(0.0, timeRange)).isEqualTo(0.0)
    assertThat(tileCalculator.timeDuration2zoomedY(1_000.0, timeRange)).isCloseTo(-100.0, 0.0001)
  }

  @Test
  fun `a duration is a positive distance on an axis that is not inverted`() {
    chartState.axisOrientationX = AxisOrientationX.OriginAtLeft
    chartState.axisOrientationY = AxisOrientationY.OriginAtTop

    assertThat(tileCalculator.timeDuration2zoomedX(1_000.0, timeRange)).isCloseTo(200.0, 0.0001)
    assertThat(tileCalculator.timeDuration2zoomedY(1_000.0, timeRange)).isCloseTo(100.0, 0.0001)
  }
}
