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
package com.meistercharts.canvas.slider

import assertk.*
import assertk.assertions.*
import com.meistercharts.canvas.mock.MockLayerPaintingContext
import it.neckar.datetime.minimal.Year
import it.neckar.open.provider.SizedProvider
import org.junit.jupiter.api.Test

class YearSliderTest {
  private val yearSlider = YearSlider(SizedProvider.forValues(Year(2020), Year(2021), Year(2030)))

  @Test
  fun `each year lies at its share of the time span`() {
    val configuration = yearSlider.slider.configuration

    assertThat(List(configuration.tickLocations.size()) { configuration.tickLocations.valueAt(it) }).containsExactly(0.0, 0.1, 1.0)
    assertThat(List(3) { configuration.ticksLabels.valueAt(it) }).containsExactly("2020", "2021", "2030")
  }

  @Test
  fun `a moved handle selects the closest year and snaps to it`() {
    val configuration = yearSlider.slider.configuration

    mapOf(0.0 to 0, 0.04 to 0, 0.06 to 1, 0.54 to 1, 0.56 to 2, 1.0 to 2).forEach { (position, index) ->
      configuration.handlePositionChanged(position)
      assertThat(yearSlider.selectedYearIndex, "position $position").isEqualTo(YearSlider.YearIndex(index))
    }
    assertThat(configuration.handlePosition()).isEqualTo(1.0)
  }

  @Test
  fun `the handle stands at the start while no year is selected`() {
    yearSlider.selectedYearIndex = YearSlider.YearIndex.None

    assertThat(yearSlider.slider.configuration.handlePosition()).isEqualTo(0.0)
  }

  @Test
  fun `a single year lies at the start`() {
    val single = YearSlider(SizedProvider.forValues(Year(2020)))

    assertThat(single.yearToPercentage(Year(2020))).isEqualTo(0.0)
    single.slider.configuration.handlePositionChanged(1.0)
    assertThat(single.selectedYearIndex).isEqualTo(YearSlider.YearIndex(0))
  }

  @Test
  fun `a slider without years can be painted and selects no year`() {
    val empty = YearSlider(SizedProvider.empty())

    empty.slider.paint(MockLayerPaintingContext(), 0.0, 0.0)

    empty.slider.configuration.handlePositionChanged(0.5)
    assertThat(empty.selectedYearIndex).isEqualTo(YearSlider.YearIndex.None)
  }
}
