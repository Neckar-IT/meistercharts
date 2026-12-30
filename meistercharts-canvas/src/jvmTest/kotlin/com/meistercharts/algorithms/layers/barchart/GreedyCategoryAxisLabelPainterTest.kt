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
import com.meistercharts.algorithms.layout.EquisizedBoxLayout
import com.meistercharts.canvas.mock.MockLayerPaintingContext
import com.meistercharts.canvas.mock.PaintedText
import com.meistercharts.canvas.mock.TextRecordingContext
import com.meistercharts.canvas.paintable.RecordingPaintable
import com.meistercharts.model.category.CategoryIndex
import com.meistercharts.provider.SizedLabelsProvider
import it.neckar.geometry.Direction
import it.neckar.geometry.Orientation
import it.neckar.geometry.Rectangle
import it.neckar.geometry.Size
import it.neckar.open.i18n.I18nConfiguration
import it.neckar.open.i18n.TextService
import it.neckar.open.provider.MultiProvider
import org.junit.jupiter.api.Test

/**
 * A character is 10 px wide, a line 19 px high; the canvas is 800 px wide and 600 px high.
 */
class GreedyCategoryAxisLabelPainterTest {
  private val gc = TextRecordingContext()
  private val paintingContext = MockLayerPaintingContext().copy(gc = gc)
  private val painter = GreedyCategoryAxisLabelPainter { categoryLabelGap = 8.0 }

  @Test
  fun `a label of a horizontal axis is wider than its category`() {
    paintHorizontal("abcd", x = 100.0)

    assertThat(gc.paintedTexts).containsExactly(PaintedText("abcd", Rectangle(80.0, 0.0, 40.0, 19.0)))
  }

  @Test
  fun `two labels of a horizontal axis have the label gap between them`() {
    paintHorizontal("abcd", x = 100.0)

    paintHorizontal("left", x = 147.9)
    paintHorizontal("next", x = 148.0)

    assertThat(gc.paintedTexts).containsExactly(
      PaintedText("abcd", Rectangle(80.0, 0.0, 40.0, 19.0)),
      PaintedText("next", Rectangle(128.0, 0.0, 40.0, 19.0)),
    )
  }

  @Test
  fun `two labels of a vertical axis have the label gap between them`() {
    paintVertical("abcd", y = 100.0)

    paintVertical("over", y = 126.9)
    paintVertical("next", y = 127.0)

    assertThat(gc.paintedTexts).containsExactly(
      PaintedText("abcd", Rectangle(-40.0, 90.5, 40.0, 19.0)),
      PaintedText("next", Rectangle(-40.0, 117.5, 40.0, 19.0)),
    )
  }

  @Test
  fun `two images have the label gap between them`() {
    val first = RecordingPaintable(Rectangle(0.0, 0.0, 30.0, 30.0))
    val tooClose = RecordingPaintable(Rectangle(0.0, 0.0, 30.0, 30.0))
    val next = RecordingPaintable(Rectangle(0.0, 0.0, 30.0, 30.0))
    painter.style.imagesProvider = MultiProvider.forListOrException(listOf(first, tooClose, next))

    paintHorizontal(null, x = 100.0, categoryIndex = 0)
    paintHorizontal(null, x = 137.9, categoryIndex = 1)
    paintHorizontal(null, x = 138.0, categoryIndex = 2)

    assertThat(first.paintedArea).isEqualTo(Rectangle(85.0, 0.0, 30.0, 30.0))
    assertThat(tooClose.paintedArea).isNull()
    assertThat(next.paintedArea).isEqualTo(Rectangle(123.0, 0.0, 30.0, 30.0))
  }

  @Test
  fun `a label that would leave the canvas is not painted`() {
    paintHorizontal("abcd", x = 23.9)
    paintHorizontal("abcd", x = 780.1)
    paintVertical("abcd", y = 13.4)
    paintVertical("abcd", y = 590.6)
    assertThat(gc.paintedTexts).isEmpty()

    paintHorizontal("abcd", x = 24.0)
    paintHorizontal("abcd", x = 780.0)
    paintVertical("abcd", y = 13.5)
    paintVertical("abcd", y = 590.5)
    assertThat(gc.paintedTexts).hasSize(4)
  }

  @Test
  fun `the layout of the next frame makes room for the first label again`() {
    paintHorizontal("abcd", x = 100.0)
    paintVertical("abcd", y = 100.0)

    painter.layout(EquisizedBoxLayout.empty, NoLabels, LabelVisibleCondition.all)
    paintHorizontal("abcd", x = 100.0)
    paintVertical("abcd", y = 100.0)

    assertThat(gc.paintedTexts).hasSize(4)
  }

  @Test
  fun `a label below an image needs the width of the wider one`() {
    val image = RecordingPaintable(Rectangle(0.0, 0.0, 20.0, 20.0))
    painter.style.imagesProvider = MultiProvider.always(image)
    painter.style.imageSize = Size.of(20.0, 20.0)
    painter.style.imageLabelGap = 5.0

    paintHorizontal("too wide", x = 20.0)
    assertThat(image.paintedArea).isEqualTo(Rectangle(10.0, 0.0, 20.0, 20.0))
    assertThat(gc.paintedTexts).isEmpty()

    paintHorizontal("abcd", x = 100.0)
    assertThat(gc.paintedTexts).containsExactly(PaintedText("abcd", Rectangle(80.0, 25.0, 40.0, 19.0)))
  }

  @Test
  fun `a label beside an image is limited to the rest of the width`() {
    painter.style.imagesProvider = MultiProvider.always(RecordingPaintable(Rectangle(0.0, 0.0, 20.0, 20.0)))
    painter.style.imageSize = Size.of(20.0, 20.0)
    painter.style.imageLabelGap = 5.0

    paintVertical("abcdefgh", y = 100.0)

    assertThat(gc.paintedTexts).containsExactly(PaintedText("abcdefgh", Rectangle(-60.0, 90.5, 35.0, 19.0)))
  }

  private fun paintHorizontal(label: String?, x: Double, categoryIndex: Int = 0) {
    painter.paint(paintingContext, x, 0.0, 10.0, 60.0, Direction.TopCenter, label, CategoryIndex(categoryIndex), Orientation.Horizontal)
  }

  private fun paintVertical(label: String, y: Double) {
    painter.paint(paintingContext, 0.0, y, 60.0, 10.0, Direction.CenterRight, label, CategoryIndex(0), Orientation.Vertical)
  }

  private object NoLabels : SizedLabelsProvider {
    override fun size(param1: TextService, param2: I18nConfiguration): Int = 0
    override fun valueAt(index: Int, param1: TextService, param2: I18nConfiguration): String = throw IllegalArgumentException("No label at $index")
  }
}
