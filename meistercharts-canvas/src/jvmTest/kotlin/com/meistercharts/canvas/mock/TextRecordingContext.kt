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
package com.meistercharts.canvas.mock

import com.meistercharts.canvas.CanvasRenderingContext
import com.meistercharts.canvas.calculateOffsetXForGap
import com.meistercharts.canvas.calculateOffsetYForGap
import com.meistercharts.canvas.text.CanvasStringShortener
import it.neckar.geometry.Direction
import it.neckar.geometry.HorizontalAlignment
import it.neckar.geometry.Rectangle
import it.neckar.geometry.Size
import it.neckar.geometry.VerticalAlignment

/**
 * A text and the area it covers on the canvas.
 */
internal data class PaintedText(val text: String, val area: Rectangle)

/**
 * Records every painted text. Each character is [CharacterWidth] wide, each line [LineHeight] high.
 *
 * As in the contexts for JavaFX and the browser, a text that does not fit into `maxHeight` is not painted, and
 * `maxWidth` limits the width of a text.
 */
internal class TextRecordingContext(
  private val delegate: MockCanvasRenderingContext = MockCanvasRenderingContext(),
) : CanvasRenderingContext by delegate {

  val paintedTexts: MutableList<PaintedText> = mutableListOf()

  override fun calculateTextWidth(text: String): Double = text.length * CharacterWidth

  override fun calculateTextSize(text: String): Size = Size.of(calculateTextWidth(text), LineHeight)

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
    if (maxHeight != null && maxHeight < LineHeight) return
    if (maxWidth != null && maxWidth <= 0.0) return

    val width = calculateTextWidth(text).coerceAtMost(maxWidth ?: Double.POSITIVE_INFINITY)

    val left = translationX + x + anchorDirection.calculateOffsetXForGap(gapHorizontal) - when (anchorDirection.horizontalAlignment) {
      HorizontalAlignment.Left -> 0.0
      HorizontalAlignment.Center -> width / 2.0
      HorizontalAlignment.Right -> width
    }
    val top = translationY + y + anchorDirection.calculateOffsetYForGap(gapVertical) - when (anchorDirection.verticalAlignment) {
      VerticalAlignment.Top -> 0.0
      VerticalAlignment.Center -> LineHeight / 2.0
      VerticalAlignment.Baseline -> getFontMetrics().accentLine
      VerticalAlignment.Bottom -> LineHeight
    }

    paintedTexts.add(PaintedText(text, Rectangle(left, top, width, LineHeight)))
  }

  companion object {
    const val CharacterWidth: Double = 10.0

    /**
     * The total height of the font metrics of [MockCanvasRenderingContext]
     */
    const val LineHeight: Double = 19.0
  }
}
