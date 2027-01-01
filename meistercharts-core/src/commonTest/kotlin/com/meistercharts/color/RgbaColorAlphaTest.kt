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
package com.meistercharts.color

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class RgbaColorAlphaTest {
  @Test
  fun twoColorsOfOneHashKeepTheirOwnColor() {
    // Each platform computes the hash code of a Double in its own way: the first pair collides on the JVM, the second one in JavaScript.
    val pairs = listOf(
      RgbaColor(0xDD, 0x00, 0x22, 0.05) to RgbaColor(0x08, 0x9C, 0xD0, 0.45),
      RgbaColor(0xAA, 0x00, 0x22, 0.05) to RgbaColor(0x4B, 0x20, 0x0D, 0.2),
    )

    for ((first, second) in pairs) {
      for (expected in listOf(first, second, first)) {
        assertEquals(expected, RgbaColor(expected.red, expected.green, expected.blue).withAlpha(expected.alpha))
      }
    }
  }

  @Test
  fun twoAlphaValuesOfOneHashKeepTheirOwnAlpha() {
    // Both neighbours of 0.5 differ from it in the seventh decimal place: the first one collides on the JVM, the second one in JavaScript.
    val alphaValues = listOf(0.5, Double.fromBits(0x3FE0_0001_0000_0001), 0.5, Double.fromBits(0x3FE0_0001_FFFF_FFE1), 0.5)
    assertEquals(3, alphaValues.toSet().size)
    assertEquals(2, alphaValues.map { it.hashCode() }.toSet().size, "one pair collides on this platform")

    for (alpha in alphaValues) {
      assertEquals(alpha, RgbaColor(1, 2, 3).withAlpha(alpha).alpha)
    }
  }

  @Test
  fun aRepeatedAlphaAnswersTheSameColor() {
    assertSame(RgbaColor(1, 2, 3).withAlpha(0.5), RgbaColor(1, 2, 3).withAlpha(0.5))
  }
}
