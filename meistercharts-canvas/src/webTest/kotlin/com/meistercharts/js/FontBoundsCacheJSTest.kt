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
package com.meistercharts.js

import assertk.assertThat
import assertk.assertions.isEqualTo
import com.meistercharts.font.FontDescriptor
import kotlin.test.Test

class FontBoundsCacheJSTest {
  @Test
  fun testTwoTextsWithOneHashCodeHaveTheirOwnWidths() {
    val font = FontDescriptor.Default
    assertThat("Aa".hashCode()).isEqualTo("BB".hashCode())

    assertThat(FontBoundsCacheJS.calculateWidth("Aa", font) { 15.0 }).isEqualTo(15.0)
    assertThat(FontBoundsCacheJS.calculateWidth("BB", font) { 17.0 }).isEqualTo(17.0)
  }

  @Test
  fun testMeasuresATextOnce() {
    val font = FontDescriptor.Default
    var measurements = 0

    repeat(2) {
      assertThat(FontBoundsCacheJS.calculateWidth("measured once", font) { measurements++; 80.0 }).isEqualTo(80.0)
    }

    assertThat(measurements).isEqualTo(1)
  }
}
