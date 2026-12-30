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
package com.meistercharts.algorithms.layers

import assertk.*
import assertk.assertions.*
import com.meistercharts.Meistercharts
import com.meistercharts.algorithms.layers.axis.time.RelativeToNowTickFormat
import com.meistercharts.axis.time.DistanceDays
import com.meistercharts.axis.time.DistanceMillis
import com.meistercharts.axis.time.TimeUnits
import it.neckar.open.i18n.I18nConfiguration
import it.neckar.open.unit.si.ms
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test


class RelativeToNowTickFormatTest {
  @BeforeEach
  fun setUp() {
    Meistercharts.renderLoop.setCurrentFrameTimestampForTestsOnly(123.0)
  }

  @Test
  fun testRelativeFormat() {
    //Leading zero-value units are suppressed - only the significant tail is shown
    assertThat(RelativeToNowTickFormat.format(10.0, DistanceDays(DistanceDays.TicksPerMonth.Every5Days), I18nConfiguration.Germany)).isEqualTo("-113 ms")
  }

  @Test
  fun `a tick less than a millisecond away from now has no sign`() {
    assertThat(format(123.0)).isEqualTo("0 ms")
    assertThat(format(123.4)).isEqualTo("0 ms")
    assertThat(format(122.6)).isEqualTo("0 ms")
  }

  @Test
  fun `a later tick has a plus, a unit of zero between others is kept`() {
    assertThat(format(123.0 + 3_600_005.0)).isEqualTo("+1 h 0 min 0 s 5 ms")
  }

  @Test
  fun `a tick billions of years ago names all its years`() {
    assertThat(format(123.0 - 13_000_000_000.0 * TimeUnits.Year.span)).isEqualTo("-13000000000 y 0 M 0 d 0 h 0 min 0 s 0 ms")
  }

  private fun format(tick: @ms Double): String {
    return RelativeToNowTickFormat.format(tick, DistanceMillis.smallest, I18nConfiguration.Germany)
  }
}
