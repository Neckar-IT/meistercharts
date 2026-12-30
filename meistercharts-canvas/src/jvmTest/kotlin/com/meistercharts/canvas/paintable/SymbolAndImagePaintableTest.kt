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
import it.neckar.geometry.Rectangle
import it.neckar.geometry.Size
import org.junit.jupiter.api.Test

class SymbolAndImagePaintableTest {
  private val symbol = RecordingPaintable(Rectangle(0.0, 0.0, 16.0, 10.0))
  private val paintingContext = MockLayerPaintingContext()

  @Test
  fun `symbol and image are painted on both sides of the gap and fill the bounding box`() {
    val image = RecordingPaintable(Rectangle(0.0, 0.0, 24.0, 24.0))
    val paintable = SymbolAndImagePaintable(symbol, image) {
      gapHorizontal = 6.0
    }

    paintable.paint(paintingContext, 200.0, 300.0)

    assertThat(paintable.boundingBox(paintingContext)).isEqualTo(Rectangle(-19.0, -12.0, 46.0, 24.0))
    assertThat(symbol.paintedArea).isEqualTo(Rectangle(181.0, 295.0, 16.0, 10.0))
    assertThat(image.paintedArea).isEqualTo(Rectangle(203.0, 288.0, 24.0, 24.0))
  }

  @Test
  fun `an image larger than the configured size is scaled down to it`() {
    val image = RecordingPaintable(Rectangle(0.0, 0.0, 80.0, 40.0))
    val paintable = SymbolAndImagePaintable(symbol, image) {
      gapHorizontal = 6.0
      imageSize = Size(40.0, 20.0)
    }

    paintable.paint(paintingContext, 200.0, 300.0)

    assertThat(image.paintedArea).isEqualTo(Rectangle(203.0, 290.0, 40.0, 20.0))
  }
}
