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

import assertk.*
import assertk.assertions.*
import org.junit.jupiter.api.Test

class ColorTest {
  /**
   * Regression: black50percent used to be defined as RgbaColor(1.0, 1.0, 1.0, 0.5),
   * which is white at 50% opacity, contradicting both the property name and KDoc.
   */
  @Test
  fun `black50percent is actually black with half opacity`() {
    val color = Color.black50percent()
    assertThat(color.red).isEqualTo(0)
    assertThat(color.green).isEqualTo(0)
    assertThat(color.blue).isEqualTo(0)
    assertThat(color.alpha).isEqualTo(0.5)
  }

  @Test
  fun `parses a color string once and answers from the cache afterwards`() {
    assertThat(Color.parseHexOrRgba("#12AB34")).isSameInstanceAs(Color.parseHexOrRgba("#12AB34"))
    assertThat(Color.parseHexOrRgba("rgba(1, 2, 3, 0.25)")).isSameInstanceAs(Color.parseHexOrRgba("rgba(1, 2, 3, 0.25)"))
    assertThat(Color.parseHexOrRgba("rgb(1, 2, 3)")).isSameInstanceAs(Color.parseHexOrRgba("rgb(1, 2, 3)"))
  }

  @Test
  fun `refuses a color string in another format`() {
    assertFailure { Color.parseHexOrRgba("orange") }.hasMessage("Parsing not supported for <orange>")
    assertFailure { Color.parseHexOrRgba("#FFF") }.hasMessage("Only hex strings in the format #112233 are supported but was <#FFF>")
    assertFailure { Color.parseHexOrRgba("rgb(1, 2)") }.hasMessage("Only rgb strings in the format rgb(1,2,3) are supported but was <rgb(1, 2)>")
    assertFailure { Color.parseHexOrRgba("rgba(1, 2, 3)") }.hasMessage("Only rgba strings in the format rgba(1,2,3,4) are supported but was <rgba(1, 2, 3)>")
  }
}
