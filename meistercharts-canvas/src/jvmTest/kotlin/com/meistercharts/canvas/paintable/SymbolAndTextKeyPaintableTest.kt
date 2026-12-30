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
import com.meistercharts.canvas.PaintableLocation
import com.meistercharts.canvas.mock.MockLayerPaintingContext
import com.meistercharts.canvas.mock.TextRecordingContext
import it.neckar.geometry.Rectangle
import it.neckar.open.i18n.TextKey
import org.junit.jupiter.api.Test

class SymbolAndTextKeyPaintableTest {
  @Test
  fun `symbol and text fill the bounding box for every location of the symbol`() {
    val symbolOnLeft = PaintedAreas(symbol = Rectangle(-32.5, -20.0, 30.0, 40.0), text = Rectangle(2.5, -9.5, 50.0, 19.0), boundingBox = Rectangle(-32.5, -20.0, 85.0, 40.0))
    val symbolOnRight = PaintedAreas(symbol = Rectangle(2.5, -20.0, 30.0, 40.0), text = Rectangle(-52.5, -9.5, 50.0, 19.0), boundingBox = Rectangle(-52.5, -20.0, 85.0, 40.0))

    assertThat(PaintableLocation.entries.associateWith { paint(it) }).isEqualTo(
      mapOf(
        PaintableLocation.PaintableLeft to symbolOnLeft,
        PaintableLocation.PaintableRight to symbolOnRight,
        PaintableLocation.PaintableInside to symbolOnRight,
        PaintableLocation.PaintableOutside to symbolOnLeft,
      )
    )
  }

  private data class PaintedAreas(val symbol: Rectangle?, val text: Rectangle, val boundingBox: Rectangle)

  /**
   * Paints a text of 80 px that is limited to 50 px beside a symbol of 30 x 40 px
   */
  private fun paint(location: PaintableLocation): PaintedAreas {
    val gc = TextRecordingContext()
    val paintingContext = MockLayerPaintingContext().copy(gc = gc)
    val symbol = RecordingPaintable(Rectangle(0.0, 0.0, 30.0, 40.0))
    val paintable = SymbolAndTextKeyPaintable(symbol, TextKey("abcdefgh", "abcdefgh")) {
      symbolLocation = location
      gap = 5.0
      textWidthForLayout = 50.0
    }

    paintable.paint(paintingContext, 0.0, 0.0)

    return PaintedAreas(symbol.paintedArea, gc.paintedTexts.single().area, paintable.boundingBox(paintingContext))
  }
}
