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
package com.meistercharts.canvas

import assertk.*
import assertk.assertions.*
import com.meistercharts.canvas.mock.MockCanvasRenderingContext
import com.meistercharts.font.FontDescriptorFragment
import com.meistercharts.font.FontSize
import it.neckar.geometry.Size
import org.junit.jupiter.api.Test

class GuessFontSizeTest {
  /**
   * A character is as wide and as high as the font size
   */
  private val gc = object : CanvasRenderingContext by MockCanvasRenderingContext() {
    override fun calculateTextSize(text: String): Size = Size(text.length * font.size.size, font.size.size)
  }

  private fun guessFontSize(startSize: Double, maxSize: Size, minFontSize: Double): Size? {
    gc.font(FontDescriptorFragment(size = FontSize(startSize)))
    return gc.guessFontSize("abcd", maxSize, FontSize(minFontSize))
  }

  @Test
  fun `a text that fits keeps its font size`() {
    assertThat(guessFontSize(40.0, Size(160.0, 40.0), minFontSize = 10.0)).isEqualTo(Size(160.0, 40.0))
    assertThat(gc.font.size).isEqualTo(FontSize(40.0))
  }

  @Test
  fun `the font size shrinks until width and height fit`() {
    assertThat(guessFontSize(40.0, Size(130.0, 100.0), minFontSize = 10.0)).isEqualTo(Size(128.0, 32.0))
    assertThat(gc.font.size).isEqualTo(FontSize(32.0))

    assertThat(guessFontSize(40.0, Size(1000.0, 30.0), minFontSize = 10.0)).isEqualTo(Size(112.0, 28.0))
    assertThat(gc.font.size).isEqualTo(FontSize(28.0))
  }

  @Test
  fun `the minimum font size is tried although no step hits it`() {
    // The steps are 40, 36, 32, 28, 25, 22, 19, 17, 15, 13, 11, 9
    assertThat(guessFontSize(40.0, Size(40.0, 40.0), minFontSize = 10.0)).isEqualTo(Size(40.0, 10.0))
    assertThat(gc.font.size).isEqualTo(FontSize(10.0))
  }

  @Test
  fun `a text that does not fit with the minimum font size has no size`() {
    assertThat(guessFontSize(40.0, Size(39.0, 40.0), minFontSize = 10.0)).isNull()
    assertThat(guessFontSize(8.0, Size(20.0, 40.0), minFontSize = 10.0)).isNull()
    assertThat(guessFontSize(40.0, Size.zero, minFontSize = 10.0)).isNull()
  }
}
