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
import assertk.assertions.isEqualTo
import com.meistercharts.model.Insets
import com.meistercharts.state.DefaultChartState
import it.neckar.geometry.Size
import org.junit.jupiter.api.Test

/**
 * The content viewport is the window without its margin.
 */
class ContentViewportCalculatorTest {
  /**
   * The content viewport spans 40..780 horizontally and 10..570 vertically
   */
  private val chartState = DefaultChartState().also {
    it.windowSize = Size(800.0, 600.0)
    it.contentAreaSize = Size(1000.0, 1000.0)
    it.contentViewportMargin = Insets.of(10.0, 20.0, 30.0, 40.0)
  }

  private val calculator = ChartCalculator(chartState)

  @Test
  fun `a location outside the content viewport moves to its nearest edge`() {
    assertThat(listOf(39.0, 40.0, 500.0, 780.0, 781.0).map(calculator::coerceInViewportX)).isEqualTo(listOf(40.0, 40.0, 500.0, 780.0, 780.0))
    assertThat(listOf(9.0, 10.0, 500.0, 570.0, 571.0).map(calculator::coerceInViewportY)).isEqualTo(listOf(10.0, 10.0, 500.0, 570.0, 570.0))
  }

  @Test
  fun `a relative location outside the content viewport moves to its nearest edge`() {
    assertThat(listOf(0.0, 0.5, 1.0).map(calculator::contentAreaRelative2windowXInViewport)).isEqualTo(listOf(40.0, 500.0, 780.0))
    assertThat(listOf(0.0, 0.5, 1.0).map(calculator::contentAreaRelative2windowYInViewport)).isEqualTo(listOf(10.0, 500.0, 570.0))
  }

  @Test
  fun `a missing location stays missing`() {
    assertThat(calculator.coerceInViewportX(Double.NaN)).isEqualTo(Double.NaN)
    assertThat(calculator.coerceInViewportY(Double.NaN)).isEqualTo(Double.NaN)
  }

  @Test
  fun `every location moves to the left and top margin if the margin is larger than the window`() {
    chartState.windowSize = Size(50.0, 30.0)

    assertThat(listOf(0.0, 35.0, 100.0).map(calculator::coerceInViewportX)).isEqualTo(listOf(40.0, 40.0, 40.0))
    assertThat(listOf(0.0, 5.0, 100.0).map(calculator::coerceInViewportY)).isEqualTo(listOf(10.0, 10.0, 10.0))
    assertThat(listOf(0.0, 1.0).map(calculator::contentAreaRelative2windowXInViewport)).isEqualTo(listOf(40.0, 40.0))
    assertThat(listOf(0.0, 1.0).map(calculator::contentAreaRelative2windowYInViewport)).isEqualTo(listOf(10.0, 10.0))
  }
}
