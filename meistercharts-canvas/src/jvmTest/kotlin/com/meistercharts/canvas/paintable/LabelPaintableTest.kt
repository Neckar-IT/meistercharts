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
import com.meistercharts.canvas.mock.PaintedText
import com.meistercharts.canvas.mock.TextRecordingContext
import it.neckar.geometry.Direction
import it.neckar.geometry.Rectangle
import org.junit.jupiter.api.Test

/**
 * A character is 10 px wide, a line 19 px high.
 */
class LabelPaintableTest {
  private val gc = TextRecordingContext()
  private val paintingContext = MockLayerPaintingContext().copy(gc = gc)

  @Test
  fun `the bounding box surrounds the painted text for every anchor direction`() {
    Direction.entries.forEach { direction ->
      val paintable = LabelPaintable({ _, _ -> "abcd" }) {
        anchorDirection = direction
        anchorGapHorizontal = 3.0
        anchorGapVertical = 7.0
      }
      gc.paintedTexts.clear()

      paintable.paint(paintingContext, 0.0, 0.0)

      assertThat(gc.paintedTexts, "$direction").containsExactly(PaintedText("abcd", paintable.boundingBox(paintingContext)))
    }
  }

  @Test
  fun `the maximum width limits the bounding box and the text`() {
    val paintable = LabelPaintable({ _, _ -> "abcdefgh" }) { maxWidth = 50.0 }

    paintable.paint(paintingContext, 0.0, 0.0)

    assertThat(paintable.boundingBox(paintingContext)).isEqualTo(Rectangle(0.0, 0.0, 50.0, 19.0))
    assertThat(gc.paintedTexts).containsExactly(PaintedText("abcdefgh", Rectangle(0.0, 0.0, 50.0, 19.0)))
  }

  @Test
  fun `an empty label keeps the height of a line and is not painted`() {
    listOf(null, "").forEach { label ->
      val paintable = LabelPaintable({ _, _ -> label })

      paintable.paint(paintingContext, 0.0, 0.0)

      assertThat(paintable.boundingBox(paintingContext)).isEqualTo(Rectangle(0.0, 0.0, 0.0, 19.0))
    }
    assertThat(gc.paintedTexts).isEmpty()
  }
}
