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
package com.meistercharts.state

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import com.meistercharts.model.Insets
import com.meistercharts.model.Zoom
import it.neckar.geometry.Axis
import it.neckar.geometry.AxisOrientationX
import it.neckar.geometry.AxisOrientationY
import it.neckar.geometry.Coordinates
import it.neckar.geometry.Distance
import it.neckar.geometry.Size
import org.junit.jupiter.api.Test

/**
 * A chart state with one overridden value answers every other question with that value, too.
 */
class ChartStateOverrideTest {
  private val chartState = DefaultChartState().also {
    it.windowSize = Size(800.0, 600.0)
    it.contentAreaSize = Size(700.0, 500.0)
    it.zoom = Zoom(2.0, 3.0)
    it.windowTranslation = Distance(30.0, 40.0)
    it.contentViewportMargin = Insets.of(10.0, 20.0, 30.0, 40.0)
  }

  @Test
  fun `the window center follows an overridden window size`() {
    val overridden = chartState.withWindowSize(Size(200.0, 100.0))

    assertThat(overridden.windowCenter).isEqualTo(Coordinates(100.0, 50.0))
  }

  @Test
  fun `a location is inside the window only up to the overridden window size`() {
    val overridden = chartState.withWindowSize(Size(200.0, 100.0))

    assertThat(overridden.isInWindowX(199.0)).isTrue()
    assertThat(overridden.isInWindowX(200.0)).isFalse()
    assertThat(overridden.isInWindowY(99.0)).isTrue()
    assertThat(overridden.isInWindowY(100.0)).isFalse()
  }

  @Test
  fun `an overridden size of zero is reported as zero size`() {
    assertThat(chartState.hasAnyZeroSize).isFalse()

    assertThat(chartState.withWindowSize(Size(0.0, 100.0)).hasAnyZeroSize).isTrue()
    assertThat(chartState.withContentAreaSize(Size(100.0, 0.0)).hasAnyZeroSize).isTrue()
  }

  @Test
  fun `an overridden size replaces a size of zero`() {
    val withoutContentArea = DefaultChartState().also {
      it.windowSize = Size(800.0, 600.0)
    }

    assertThat(withoutContentArea.hasAnyZeroSize).isTrue()
    assertThat(withoutContentArea.withContentAreaSize(Size(100.0, 50.0)).hasAnyZeroSize).isFalse()
  }

  @Test
  fun `a second override keeps the values of the first one`() {
    val overridden = chartState
      .withWindowSize(Size(200.0, 100.0))
      .withZoom(Zoom(4.0, 5.0))

    assertThat(overridden.windowCenter).isEqualTo(Coordinates(100.0, 50.0))
    assertThat(overridden.zoomX).isEqualTo(4.0)
    assertThat(overridden.zoomY).isEqualTo(5.0)
  }

  @Test
  fun `an additional translation is added to the translation of the chart state`() {
    val overridden = chartState.withAdditionalTranslation(Distance(1.0, 2.0))

    assertThat(overridden.windowTranslationX).isEqualTo(31.0)
    assertThat(overridden.windowTranslationY).isEqualTo(42.0)
    assertThat(overridden.windowTranslation).isEqualTo(Distance(31.0, 42.0))
  }

  @Test
  fun `the content viewport shrinks by an overridden margin`() {
    val overridden = chartState.withContentViewportMargin(Insets.of(1.0, 2.0, 3.0, 4.0))

    assertThat(overridden.contentViewportMarginTop).isEqualTo(1.0)
    assertThat(overridden.contentViewportMarginRight).isEqualTo(2.0)
    assertThat(overridden.contentViewportMarginBottom).isEqualTo(3.0)
    assertThat(overridden.contentViewportMarginLeft).isEqualTo(4.0)
    assertThat(overridden.contentViewportWidth).isEqualTo(794.0)
    assertThat(overridden.contentViewportHeight).isEqualTo(596.0)
  }

  @Test
  fun `an axis without an overridden orientation keeps the one of the chart state`() {
    val overridden = chartState.withAxisOrientation(axisOrientationXOverride = AxisOrientationX.OriginAtRight)

    assertThat(overridden.axisOrientation(Axis.X)).isEqualTo(AxisOrientationX.OriginAtRight)
    assertThat(overridden.axisOrientation(Axis.Y)).isEqualTo(AxisOrientationY.OriginAtBottom)
  }
}
