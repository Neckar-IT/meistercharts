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
package com.meistercharts.algorithms.layers.barchart

import assertk.*
import assertk.assertions.*
import com.meistercharts.canvas.mock.MockLayerPaintingContext
import com.meistercharts.canvas.paintable.withAxisOrientation
import it.neckar.geometry.AxisOrientationY
import it.neckar.geometry.Rectangle
import org.junit.jupiter.api.Test

class StackedBarWithLabelPaintableTest {
  private val paintable = StackedBarWithLabelPaintable(width = 20.0, height = 150.0)
  private val paintingContext = MockLayerPaintingContext()

  @Test
  fun `the bounding box surrounds the bar that stands on the alignment point`() {
    val originAtBottom = paintable.withAxisOrientation(null, AxisOrientationY.OriginAtBottom)

    assertThat(originAtBottom.boundingBox(paintingContext)).isEqualTo(Rectangle(-10.0, -150.0, 20.0, 150.0))
  }

  @Test
  fun `the bounding box surrounds the bar that hangs from the alignment point`() {
    val originAtTop = paintable.withAxisOrientation(null, AxisOrientationY.OriginAtTop)

    assertThat(originAtTop.boundingBox(paintingContext)).isEqualTo(Rectangle(-10.0, 0.0, 20.0, 150.0))
  }

  @Test
  fun `the bounding box follows a new size of the bar`() {
    paintable.width = 40.0
    paintable.height = 60.0

    assertThat(paintable.withAxisOrientation(null, AxisOrientationY.OriginAtBottom).boundingBox(paintingContext)).isEqualTo(Rectangle(-20.0, -60.0, 40.0, 60.0))
  }
}
