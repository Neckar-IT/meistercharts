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
package com.meistercharts.math

import assertk.*
import assertk.assertions.*
import com.meistercharts.animation.Easing
import org.junit.jupiter.api.Test
import kotlin.math.abs
import kotlin.math.sqrt

class EasingTest {
  @Test
  fun testLinear() {
    assertThat(Easing.linear(0.0)).isEqualTo(0.0)
    assertThat(Easing.linear(1.0)).isEqualTo(1.0)
    assertThat(Easing.linear(0.9)).isEqualTo(0.9)
  }

  @Test
  fun testSin() {
    assertThat(Easing.sin(0.0)).isCloseTo(0.0, 0.000000001)
    assertThat(Easing.sin(0.5)).isCloseTo(0.7071067811865476, 0.000000001)
    assertThat(Easing.sin(0.9)).isCloseTo(0.9876883405951378, 0.000000001)
    assertThat(Easing.sin(1.0)).isCloseTo(1.0, 0.000000001)
  }

  @Test
  fun testSmooth() {
    assertThat(Easing.smooth(0.0)).isEqualTo(0.0)
    assertThat(Easing.smooth(1.0)).isEqualTo(1.0)

    assertThat(Easing.smooth(0.1)).isCloseTo(0.028, 0.000000001)
    assertThat(Easing.smooth(0.5)).isEqualTo(0.5)
    assertThat(Easing.smooth(0.9)).isEqualTo(0.972)
  }

  @Test
  fun `every easing starts at 0 and ends at 1`() {
    val startsElsewhere = Easing.availableEasings.indices.filter { abs(Easing.availableEasings[it](0.0)) > 1e-9 }
    val endsElsewhere = Easing.availableEasings.indices.filter { abs(Easing.availableEasings[it](1.0) - 1.0) > 1e-9 }

    assertThat(startsElsewhere).isEmpty()
    assertThat(endsElsewhere).isEmpty()
  }

  /**
   * The expected values are easeInElastic and easeOutElastic of https://easings.net.
   */
  @Test
  fun `elastic easings swing with the period of the reference curves`() {
    assertThat(Easing.inElastic(0.5)).isCloseTo(-0.015625, 1e-9)
    assertThat(Easing.inElastic(0.9)).isCloseTo(-0.25, 1e-9)
    assertThat(Easing.inElastic(0.95)).isCloseTo(sqrt(2.0) / 4.0, 1e-9)

    assertThat(Easing.outElastic(0.5)).isCloseTo(1.015625, 1e-9)
    assertThat(Easing.outElastic(0.1)).isCloseTo(1.25, 1e-9)
    assertThat(Easing.outElastic(0.05)).isCloseTo(1.0 - sqrt(2.0) / 4.0, 1e-9)
  }

  @Test
  fun `elastic easings reach their ends without a jump`() {
    assertThat(Easing.inElastic(1.0 - 1e-6)).isCloseTo(1.0, 1e-3)
    assertThat(Easing.outElastic(1e-6)).isCloseTo(0.0, 1e-3)
  }

  @Test
  fun `outBounce touches the end three times before it rests`() {
    assertThat(Easing.outBounce(1.0 / 2.75)).isCloseTo(1.0, 1e-9)
    assertThat(Easing.outBounce(1.5 / 2.75)).isCloseTo(0.75, 1e-9)
    assertThat(Easing.outBounce(2.0 / 2.75)).isCloseTo(1.0, 1e-9)
    assertThat(Easing.outBounce(2.25 / 2.75)).isCloseTo(0.9375, 1e-9)
    assertThat(Easing.outBounce(2.5 / 2.75)).isCloseTo(1.0, 1e-9)
    assertThat(Easing.outBounce(2.625 / 2.75)).isCloseTo(0.984375, 1e-9)

    // Just before each touch the curve still belongs to the bounce that ends there.
    assertThat(Easing.outBounce(0.95 / 2.75)).isCloseTo(0.9025, 1e-9)
    assertThat(Easing.outBounce(1.95 / 2.75)).isCloseTo(0.9525, 1e-9)
    assertThat(Easing.outBounce(2.45 / 2.75)).isCloseTo(0.9775, 1e-9)

    assertThat(Easing.inBounce(1.25 / 2.75)).isCloseTo(0.25, 1e-9)
  }

  @Test
  fun `back easings overshoot at their slow end`() {
    assertThat(Easing.inBack(0.5)).isCloseTo(-0.08769252485835, 1e-9)
    assertThat(Easing.outBack(0.5)).isCloseTo(1.08769252485835, 1e-9)
  }

  @Test
  fun `quad easings`() {
    assertThat(Easing.inQuad(0.5)).isEqualTo(0.25)
    assertThat(Easing.outQuad(0.5)).isEqualTo(0.75)
    assertThat(Easing.inOutQuad(0.25)).isEqualTo(0.125)
    assertThat(Easing.inOutQuad(0.75)).isEqualTo(0.875)
  }

  @Test
  fun `combine runs the first easing up to the middle and the second one from there on`() {
    val combined = Easing.combine(start = { it * it }, end = { it * it * it })

    assertThat(combined(0.25)).isEqualTo(0.125)
    assertThat(combined(0.5)).isEqualTo(0.5)
    assertThat(combined(0.75)).isEqualTo(0.5625)
  }
}
