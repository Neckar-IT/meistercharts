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
import com.meistercharts.canvas.mock.PaintedText
import com.meistercharts.canvas.mock.TextRecordingContext
import com.meistercharts.canvas.paintable.RecordingPaintable
import com.meistercharts.model.category.CategoryIndex
import it.neckar.geometry.Direction
import it.neckar.geometry.Orientation
import it.neckar.geometry.Rectangle
import it.neckar.geometry.Size
import it.neckar.open.provider.MultiProvider
import org.junit.jupiter.api.Test

/**
 * A character is 10 px wide, a line 19 px high.
 */
class DefaultCategoryAxisLabelPainterTest {
  private val gc = TextRecordingContext()
  private val paintingContext = MockLayerPaintingContext().copy(gc = gc)
  private val painter = DefaultCategoryAxisLabelPainter()

  @Test
  fun `a label is centered below the tick of a horizontal axis`() {
    paintHorizontal("abcd", width = 100.0)

    assertThat(gc.paintedTexts).containsExactly(PaintedText("abcd", Rectangle(180.0, 0.0, 40.0, 19.0)))
  }

  @Test
  fun `a label without wrapping is limited to the width of its category`() {
    painter.style.labelWithinCategoryGap = 10.0

    paintHorizontal("abcd efgh", width = 60.0)

    assertThat(gc.paintedTexts).containsExactly(PaintedText("abcd efgh", Rectangle(175.0, 0.0, 50.0, 19.0)))
  }

  @Test
  fun `a label may exceed its category if it does not have to stay within`() {
    painter.style.labelWithinCategory = false
    painter.style.wrapMode = LabelWrapMode.IfNecessary

    paintHorizontal("abcd efgh", width = 60.0)

    assertThat(gc.paintedTexts).containsExactly(PaintedText("abcd efgh", Rectangle(155.0, 0.0, 90.0, 19.0)))
  }

  @Test
  fun `a category narrower than 4 px of a horizontal axis has no label`() {
    paintHorizontal("a", width = 3.9)
    assertThat(gc.paintedTexts).isEmpty()

    paintHorizontal("a", width = 4.0)
    assertThat(gc.paintedTexts).hasSize(1)
  }

  @Test
  fun `a label that fits into one line is not wrapped`() {
    painter.style.wrapMode = LabelWrapMode.IfNecessary

    paintHorizontal("abcd efgh", width = 90.0)

    assertThat(gc.paintedTexts).containsExactly(PaintedText("abcd efgh", Rectangle(155.0, 0.0, 90.0, 19.0)))
  }

  @Test
  fun `a label without a space is not wrapped`() {
    painter.style.wrapMode = LabelWrapMode.IfNecessary

    paintHorizontal("abcdefgh", width = 60.0)

    assertThat(gc.paintedTexts).containsExactly(PaintedText("abcdefgh", Rectangle(170.0, 0.0, 60.0, 19.0)))
  }

  @Test
  fun `the two lines of a label below the tick start at the tick`() {
    painter.style.wrapMode = LabelWrapMode.IfNecessary
    painter.style.twoLinesGap = 3.0

    paintHorizontal("abcd efgh", width = 60.0, tickDirection = Direction.TopCenter)

    assertThat(gc.paintedTexts).containsExactly(
      PaintedText("abcd", Rectangle(180.0, 0.0, 40.0, 19.0)),
      PaintedText("efgh", Rectangle(180.0, 22.0, 40.0, 19.0)),
    )
  }

  @Test
  fun `the two lines of a label above the tick end at the tick`() {
    painter.style.wrapMode = LabelWrapMode.IfNecessary
    painter.style.twoLinesGap = 3.0

    paintHorizontal("abcd efgh", width = 60.0, tickDirection = Direction.BottomCenter)

    assertThat(gc.paintedTexts).containsExactly(
      PaintedText("abcd", Rectangle(180.0, -41.0, 40.0, 19.0)),
      PaintedText("efgh", Rectangle(180.0, -19.0, 40.0, 19.0)),
    )
  }

  @Test
  fun `the two lines of a label beside the tick are centered at the tick`() {
    painter.style.wrapMode = LabelWrapMode.IfNecessary
    painter.style.twoLinesGap = 2.0

    paintVertical("abcd efgh", width = 60.0, height = 50.0)

    assertThat(gc.paintedTexts).containsExactly(
      PaintedText("abcd", Rectangle(-40.0, 80.0, 40.0, 19.0)),
      PaintedText("efgh", Rectangle(-40.0, 101.0, 40.0, 19.0)),
    )
  }

  @Test
  fun `a category lower than a line of a vertical axis has no label`() {
    paintVertical("abcd efgh", width = 60.0, height = 18.0)

    assertThat(gc.paintedTexts).isEmpty()
  }

  @Test
  fun `a category lower than a line of a vertical axis has no part of a wrapped label`() {
    painter.style.wrapMode = LabelWrapMode.IfNecessary

    paintVertical("abcd efgh", width = 60.0, height = 18.0)

    assertThat(gc.paintedTexts).isEmpty()
  }

  @Test
  fun `the image lies between the tick and the label`() {
    val image = RecordingPaintable(Rectangle(0.0, 0.0, 20.0, 20.0))
    painter.style.imagesProvider = MultiProvider.always(image)
    painter.style.imageSize = Size.of(20.0, 20.0)
    painter.style.imageLabelGap = 5.0

    paintHorizontal("abcd", width = 100.0)

    assertThat(image.paintedArea).isEqualTo(Rectangle(190.0, 0.0, 20.0, 20.0))
    assertThat(gc.paintedTexts).containsExactly(PaintedText("abcd", Rectangle(180.0, 25.0, 40.0, 19.0)))
  }

  @Test
  fun `the image takes its share of the width of a vertical axis`() {
    painter.style.imagesProvider = MultiProvider.always(RecordingPaintable(Rectangle(0.0, 0.0, 20.0, 20.0)))
    painter.style.imageSize = Size.of(20.0, 20.0)
    painter.style.imageLabelGap = 5.0

    paintVertical("abcdefgh", width = 60.0, height = 30.0)

    assertThat(gc.paintedTexts).containsExactly(PaintedText("abcdefgh", Rectangle(-60.0, 90.5, 35.0, 19.0)))
  }

  @Test
  fun `a category without a label still has its image`() {
    val image = RecordingPaintable(Rectangle(0.0, 0.0, 30.0, 30.0))
    painter.style.imagesProvider = MultiProvider.always(image)

    paintHorizontal(" ", width = 100.0)

    assertThat(image.paintedArea).isEqualTo(Rectangle(185.0, 0.0, 30.0, 30.0))
    assertThat(gc.paintedTexts).isEmpty()
  }

  /**
   * Paints the label of a category whose tick lies at x = 200.
   */
  private fun paintHorizontal(label: String, width: Double, tickDirection: Direction = Direction.TopCenter) {
    painter.paint(paintingContext, 200.0, 0.0, width, 60.0, tickDirection, label, CategoryIndex(0), Orientation.Horizontal)
  }

  /**
   * Paints the label of a category whose tick lies at y = 100, right of the label.
   */
  private fun paintVertical(label: String, width: Double, height: Double) {
    painter.paint(paintingContext, 0.0, 100.0, width, height, Direction.CenterRight, label, CategoryIndex(0), Orientation.Vertical)
  }
}
