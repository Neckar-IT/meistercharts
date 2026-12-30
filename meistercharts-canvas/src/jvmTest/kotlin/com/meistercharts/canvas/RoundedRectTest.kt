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
import it.neckar.geometry.Rectangle
import org.junit.jupiter.api.Test

class RoundedRectTest {
  private val paths = mutableListOf<Rectangle>()
  private val gc = object : CanvasRenderingContext by MockCanvasRenderingContext() {
    override fun rect(x: Double, y: Double, width: Double, height: Double) {
      paths.add(Rectangle(x, y, width, height))
    }
  }

  @Test
  fun `an empty rectangle without radii is a regular rectangle`() {
    gc.strokeRoundedRect(10.0, 20.0, 0.0, 30.0, 0.0)
    gc.strokeRoundedRect(10.0, 20.0, 30.0, 0.0, 0.0)

    assertThat(paths).containsExactly(Rectangle(10.0, 20.0, 0.0, 30.0), Rectangle(10.0, 20.0, 30.0, 0.0))
  }

  @Test
  fun `radii that do not fit give a regular rectangle`() {
    gc.strokeRoundedRect(10.0, 20.0, 9.0, 30.0, 5.0)
    gc.strokeRoundedRect(10.0, 20.0, 30.0, 9.0, 5.0)

    assertThat(paths).containsExactly(Rectangle(10.0, 20.0, 9.0, 30.0), Rectangle(10.0, 20.0, 30.0, 9.0))
  }

  @Test
  fun `a negative size extends to the left and to the top`() {
    gc.strokeRoundedRect(10.0, 20.0, -4.0, -6.0, 5.0)

    assertThat(paths).containsExactly(Rectangle(6.0, 14.0, 4.0, 6.0))
  }

  @Test
  fun `the line lies completely inside or outside of the rectangle`() {
    gc.lineWidth = 2.0

    gc.strokeRoundedRect(10.0, 20.0, 8.0, 6.0, 9.0, StrokeLocation.Inside)
    gc.strokeRoundedRect(10.0, 20.0, 8.0, 6.0, 9.0, StrokeLocation.Outside)

    assertThat(paths).containsExactly(Rectangle(11.0, 21.0, 6.0, 4.0), Rectangle(9.0, 19.0, 10.0, 8.0))
  }
}
