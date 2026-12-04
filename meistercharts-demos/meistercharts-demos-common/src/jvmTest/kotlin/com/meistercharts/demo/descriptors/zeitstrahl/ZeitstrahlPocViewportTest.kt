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
package com.meistercharts.demo.descriptors.zeitstrahl

import assertk.assertThat
import assertk.assertions.isCloseTo
import assertk.assertions.isEqualTo
import com.meistercharts.time.TimeViewport
import it.neckar.datetime.minimal.LocalDate
import org.junit.jupiter.api.Test

class ZeitstrahlPocViewportTest {
  private val canvasWidth: Double = 1500.0 + ZeitstrahlPocLayout.TreeWidth

  @Test
  fun `x counts from the left of the lanes region`() {
    val viewport = ZeitstrahlPocViewport(presentMillis = 1.8e12)
    viewport.timeViewport.updateWindowWidth(canvasWidth, ZeitstrahlPocLayout.TreeWidth)
    viewport.showWindow(0.0, 1_500_000.0)

    assertThat(viewport.windowWidth).isEqualTo(1500.0)
    assertThat(viewport.xOf(0.0)).isCloseTo(0.0, 1e-9)
    assertThat(viewport.xOf(1_500_000.0)).isCloseTo(1500.0, 1e-9)
    assertThat(viewport.millisAt(750.0)).isCloseTo(750_000.0, 1e-6)
    assertThat(viewport.centerMillis).isCloseTo(750_000.0, 1e-6)
    assertThat(viewport.timeViewport.time2windowX(0.0)).isCloseTo(ZeitstrahlPocLayout.TreeWidth, 1e-9)
  }

  @Test
  fun `the zoom level is the binary logarithm of the milliseconds per pixel within 11 to 58`() {
    val viewport = ZeitstrahlPocViewport(presentMillis = 1.8e12)
    viewport.timeViewport.updateWindowWidth(canvasWidth, ZeitstrahlPocLayout.TreeWidth)

    // 2^30 ms per pixel
    viewport.showWindow(0.0, 1500.0 * 1_073_741_824.0)
    assertThat(viewport.zoomLevel).isEqualTo(ZoomLevel(30))

    // 1,000 ms per pixel lies below the finest level
    viewport.showWindow(0.0, 1_500_000.0)
    assertThat(viewport.zoomLevel).isEqualTo(ZoomLevel(ZoomLevel.MinValue))

    // The Big Bang to the present on 1500 px: 2.9e17 ms per pixel, the coarsest level
    viewport.showWindow(TimeViewport.BigBangMillis, 1.8e12)
    assertThat(viewport.zoomLevel).isEqualTo(ZoomLevel(58))

    // The whole range of LocalDate: 6.3e17 ms per pixel lies beyond the coarsest level
    viewport.showWindow(LocalDate.MinMillis, LocalDate.MaxMillis)
    assertThat(viewport.zoomLevel).isEqualTo(ZoomLevel(ZoomLevel.MaxValue))

    assertThat(ZoomLevel.MinValue).isEqualTo(11)
    assertThat(ZoomLevel.MaxValue).isEqualTo(58)
  }

  @Test
  fun `the window before the first width applies once the width is known`() {
    val viewport = ZeitstrahlPocViewport(presentMillis = 1.8e12)
    viewport.applyPendingWindow()
    assertThat(viewport.windowWidth).isEqualTo(0.0)

    viewport.timeViewport.updateWindowWidth(canvasWidth, ZeitstrahlPocLayout.TreeWidth)
    viewport.applyPendingWindow()

    assertThat(viewport.visibleFrom).isCloseTo(TimeViewport.BigBangMillis, 1e9)
    assertThat(viewport.visibleTo).isCloseTo(1.8e12, 1e9)
  }

  @Test
  fun `a window set before the first width replaces the initial window`() {
    val viewport = ZeitstrahlPocViewport(presentMillis = 1.8e12)
    viewport.showWindow(1_000_000.0, 2_000_000.0)
    viewport.timeViewport.updateWindowWidth(canvasWidth, ZeitstrahlPocLayout.TreeWidth)
    viewport.applyPendingWindow()

    assertThat(viewport.visibleFrom).isCloseTo(1_000_000.0, 1e-3)
    assertThat(viewport.visibleTo).isCloseTo(2_000_000.0, 1e-3)
  }
}
