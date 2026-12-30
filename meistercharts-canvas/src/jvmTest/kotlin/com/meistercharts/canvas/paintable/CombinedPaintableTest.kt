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
package com.meistercharts.canvas.paintable

import assertk.*
import assertk.assertions.*
import com.meistercharts.canvas.mock.MockLayerPaintingContext
import it.neckar.geometry.Distance
import it.neckar.geometry.Rectangle
import org.junit.jupiter.api.Test

class CombinedPaintableTest {
  private val main = RecordingPaintable(Rectangle(-50.0, -80.0, 100.0, 80.0))
  private val paintingContext = MockLayerPaintingContext()

  @Test
  fun `the secondary is painted in the center of the main paintable`() {
    val secondary = RecordingPaintable(Rectangle(0.0, 0.0, 20.0, 10.0))

    CombinedPaintable(main, secondary).paint(paintingContext, 200.0, 300.0)

    assertThat(main.paintedArea).isEqualTo(Rectangle(150.0, 220.0, 100.0, 80.0))
    assertThat(secondary.paintedArea).isEqualTo(Rectangle(190.0, 255.0, 20.0, 10.0))
  }

  @Test
  fun `the alignment point of the secondary does not move it out of the center`() {
    val secondary = RecordingPaintable(Rectangle(-10.0, -5.0, 20.0, 10.0))

    CombinedPaintable(main, secondary).paint(paintingContext, 200.0, 300.0)

    assertThat(secondary.paintedArea).isEqualTo(Rectangle(190.0, 255.0, 20.0, 10.0))
  }

  @Test
  fun `the offset moves the secondary away from the center`() {
    val secondary = RecordingPaintable(Rectangle(0.0, 0.0, 20.0, 10.0))

    CombinedPaintable(main, secondary, Distance(7.0, -3.0)).paint(paintingContext, 200.0, 300.0)

    assertThat(secondary.paintedArea).isEqualTo(Rectangle(197.0, 252.0, 20.0, 10.0))
  }

  @Test
  fun `a relative offset is a share of the size of the main paintable`() {
    val secondary = RecordingPaintable(Rectangle(0.0, 0.0, 20.0, 10.0))

    val combined = CombinedPaintable.relative(main, secondary, Distance(0.1, -0.25), paintingContext)

    assertThat(combined.secondaryOffset).isEqualTo(Distance(10.0, -20.0))
  }

  @Test
  fun `the bounding box is the one of the main paintable`() {
    val secondary = RecordingPaintable(Rectangle(0.0, 0.0, 500.0, 500.0))

    assertThat(CombinedPaintable(main, secondary).boundingBox(paintingContext)).isEqualTo(Rectangle(-50.0, -80.0, 100.0, 80.0))
  }
}
