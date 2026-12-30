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
import com.meistercharts.canvas.mock.PaintedText
import com.meistercharts.canvas.mock.RectangleRecordingContext
import com.meistercharts.canvas.text.LineSpacing
import com.meistercharts.color.Color
import com.meistercharts.model.Insets
import com.meistercharts.style.BoxStyle
import it.neckar.geometry.Direction
import it.neckar.geometry.HorizontalAlignment
import it.neckar.geometry.Rectangle
import it.neckar.geometry.Size
import it.neckar.geometry.VerticalAlignment
import org.junit.jupiter.api.Test

/**
 * A character is 10 px wide, a line 19 px high, its baseline lies 15 px below its top.
 */
class PaintTextBoxTest {
  private val gc = RectangleRecordingContext()

  /**
   * Adds 25 px to the width and 10 px to the height of the text
   */
  private val boxStyle = BoxStyle(
    fill = Color.white,
    borderColor = Color.black,
    padding = Insets(top = 4.0, right = 20.0, bottom = 6.0, left = 5.0),
  )

  @Test
  fun `the box lies at its anchor and surrounds the text with its padding`() {
    Direction.entries.forEach { direction ->
      gc.paintedTexts.clear()
      gc.filledRectangles.clear()
      gc.strokedRectangles.clear()

      val box = gc.paintTextBox("abcd", direction, anchorGapHorizontal = 3.0, anchorGapVertical = 7.0, boxStyle = boxStyle)

      val left = when (direction.horizontalAlignment) {
        HorizontalAlignment.Left -> 3.0
        HorizontalAlignment.Center -> -32.5
        HorizontalAlignment.Right -> -68.0
      }
      val top = when (direction.verticalAlignment) {
        VerticalAlignment.Top -> 7.0
        VerticalAlignment.Center -> -14.5
        VerticalAlignment.Baseline -> -19.0
        VerticalAlignment.Bottom -> -36.0
      }
      assertThat(box, "$direction").isEqualTo(Rectangle(left, top, 65.0, 29.0))
      assertThat(gc.filledRectangles, "$direction").containsExactly(box)
      assertThat(gc.strokedRectangles, "$direction").containsExactly(box)
      assertThat(gc.paintedTexts, "$direction").containsExactly(PaintedText("abcd", Rectangle(left + 5.0, top + 4.0, 40.0, 19.0)))
    }
  }

  @Test
  fun `each line is aligned within the text block whatever the anchor is`() {
    Direction.entries.forEach { direction ->
      mapOf(
        HorizontalAlignment.Left to 0.0,
        HorizontalAlignment.Center to 10.0,
        HorizontalAlignment.Right to 20.0,
      ).forEach { (alignment, offsetOfShortLine) ->
        gc.paintedTexts.clear()

        val box = gc.paintTextBox(listOf("abcd", "ef"), LineSpacing.OneAndHalf, alignment, direction, boxStyle = boxStyle)

        val textLeft = box.getX() + 5.0
        val textTop = box.getY() + 4.0
        assertThat(box.size, "$direction $alignment").isEqualTo(Size(65.0, 57.5))
        assertThat(gc.paintedTexts, "$direction $alignment").containsExactly(
          PaintedText("abcd", Rectangle(textLeft, textTop, 40.0, 19.0)),
          PaintedText("ef", Rectangle(textLeft + offsetOfShortLine, textTop + 28.5, 20.0, 19.0)),
        )
      }
    }
  }

  @Test
  fun `the maximum string width limits the text and the box`() {
    val box = gc.paintTextBox("abcdefgh", Direction.TopLeft, boxStyle = boxStyle, maxStringWidth = 30.0)

    assertThat(box).isEqualTo(Rectangle(0.0, 0.0, 55.0, 29.0))
    assertThat(gc.paintedTexts).containsExactly(PaintedText("abcdefgh", Rectangle(5.0, 4.0, 30.0, 19.0)))
  }

  @Test
  fun `a box without any text shows the fallback text`() {
    gc.paintTextBox(" ", Direction.TopLeft)
    gc.paintTextBox(emptyList(), Direction.TopLeft)

    assertThat(gc.paintedTexts.map { it.text }).containsExactly(BlankFallbackText, BlankFallbackText)
  }

  @Test
  fun `a box with an adjusted size stays at its anchor and limits the text to its new width`() {
    Direction.entries.forEach { direction ->
      gc.paintedTexts.clear()
      gc.filledRectangles.clear()

      val box = gc.paintTextBox(
        "abcd", direction, anchorGapHorizontal = 3.0, anchorGapVertical = 7.0, boxStyle = boxStyle,
        textBoxSizeAdjustment = { textBox, _ -> Size(textBox.getWidth() - 10.0, textBox.getHeight() + 8.0) },
      )

      val left = when (direction.horizontalAlignment) {
        HorizontalAlignment.Left -> 3.0
        HorizontalAlignment.Center -> -27.5
        HorizontalAlignment.Right -> -58.0
      }
      val top = when (direction.verticalAlignment) {
        VerticalAlignment.Top -> 7.0
        VerticalAlignment.Center -> -18.5
        VerticalAlignment.Baseline -> -19.0
        VerticalAlignment.Bottom -> -44.0
      }
      assertThat(box, "$direction").isEqualTo(Rectangle(left, top, 55.0, 37.0))
      assertThat(gc.filledRectangles, "$direction").containsExactly(box)
      assertThat(gc.paintedTexts, "$direction").containsExactly(PaintedText("abcd", Rectangle(left + 5.0, top + 4.0, 30.0, 19.0)))
    }
  }
}
