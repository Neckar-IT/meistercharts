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
package com.meistercharts.algorithms.layers.legend

import assertk.*
import assertk.assertions.*
import com.meistercharts.canvas.CanvasRenderingContext
import com.meistercharts.canvas.mock.MockCanvasRenderingContext
import com.meistercharts.canvas.mock.MockLayerPaintingContext
import com.meistercharts.canvas.mock.PaintedText
import com.meistercharts.canvas.mock.TextRecordingContext
import com.meistercharts.canvas.paintable.LabelPaintable
import com.meistercharts.canvas.paintable.RecordingPaintable
import com.meistercharts.canvas.text.CanvasStringShortener
import com.meistercharts.font.FontDescriptorFragment
import com.meistercharts.font.FontWeight
import it.neckar.geometry.Direction
import it.neckar.geometry.Rectangle
import org.junit.jupiter.api.Test

/**
 * A character is 10 px wide, a line 19 px high.
 */
class HeadlineAbovePaintableTest {
  private val gc = TextRecordingContext()
  private val paintingContext = MockLayerPaintingContext().copy(gc = gc)
  private val content = RecordingPaintable(Rectangle(0.0, 0.0, 50.0, 30.0))

  @Test
  fun `the headline is painted above the content`() {
    val paintable = content.withHeadline { _, _ -> "Headline" }

    assertThat(paintable.boundingBox(paintingContext)).isEqualTo(Rectangle(0.0, 0.0, 80.0, 59.0))

    paintable.paint(paintingContext, 0.0, 0.0)
    assertThat(gc.paintedTexts).containsExactly(PaintedText("Headline", Rectangle(0.0, 0.0, 80.0, 19.0)))
    assertThat(content.paintedArea).isEqualTo(Rectangle(0.0, 29.0, 50.0, 30.0))
  }

  @Test
  fun `the content is measured and painted in the font of the canvas`() {
    val fonts = FontRecordingContext()
    val paintingContext = MockLayerPaintingContext().copy(gc = fonts)
    val content = LabelPaintable({ _, _ -> "content" }) { font = FontDescriptorFragment.empty }
    val paintable = content.withHeadline { _, _ -> "Headline" }

    //a tooltip is measured right before it is painted
    val _ = paintable.boundingBox(paintingContext)
    paintable.paint(paintingContext, 0.0, 0.0)

    assertThat(fonts.measured).containsExactly("Headline" to FontWeight.Bold, "content" to FontWeight.Normal)
    assertThat(fonts.painted).containsExactly("Headline" to FontWeight.Bold, "content" to FontWeight.Normal)
  }

  @Test
  fun `a blank headline takes no space`() {
    val paintable = content.withHeadline { _, _ -> " " }

    assertThat(paintable.boundingBox(paintingContext)).isEqualTo(Rectangle(0.0, 0.0, 50.0, 30.0))

    paintable.paint(paintingContext, 0.0, 0.0)
    assertThat(gc.paintedTexts).isEmpty()
    assertThat(content.paintedArea).isEqualTo(Rectangle(0.0, 0.0, 50.0, 30.0))
  }

  /**
   * Records the font weight of every measured and every painted text
   */
  private class FontRecordingContext(
    private val delegate: MockCanvasRenderingContext = MockCanvasRenderingContext(),
  ) : CanvasRenderingContext by delegate {
    val measured: MutableList<Pair<String, FontWeight>> = mutableListOf()
    val painted: MutableList<Pair<String, FontWeight>> = mutableListOf()

    override fun calculateTextWidth(text: String): Double {
      measured.add(text to font.weight)
      return delegate.calculateTextWidth(text)
    }

    override fun fillText(
      text: String,
      x: Double,
      y: Double,
      anchorDirection: Direction,
      gapHorizontal: Double,
      gapVertical: Double,
      maxWidth: Double?,
      maxHeight: Double?,
      stringShortener: CanvasStringShortener,
    ) {
      painted.add(text to font.weight)
    }
  }
}
