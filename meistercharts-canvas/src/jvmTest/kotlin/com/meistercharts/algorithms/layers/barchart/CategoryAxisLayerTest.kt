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
import com.meistercharts.algorithms.layers.AxisConfiguration
import com.meistercharts.algorithms.layout.BoxLayoutCalculator
import com.meistercharts.algorithms.layout.EquisizedBoxLayout
import com.meistercharts.algorithms.layout.LayoutDirection
import com.meistercharts.canvas.Canvas
import com.meistercharts.canvas.CanvasRenderingContext
import com.meistercharts.canvas.LocationType
import com.meistercharts.canvas.MockCanvas
import com.meistercharts.canvas.mock.MockCanvasRenderingContext
import com.meistercharts.canvas.mock.MockLayerPaintingContext
import com.meistercharts.canvas.mock.PaintedText
import com.meistercharts.canvas.mock.TextRecordingContext
import com.meistercharts.canvas.saved
import com.meistercharts.canvas.text.CanvasStringShortener
import com.meistercharts.color.CanvasPaint
import com.meistercharts.color.Color
import com.meistercharts.model.Insets
import com.meistercharts.model.Vicinity
import com.meistercharts.provider.forList
import it.neckar.geometry.AxisOrientationX
import it.neckar.geometry.AxisOrientationY
import it.neckar.geometry.Direction
import it.neckar.geometry.Distance
import it.neckar.geometry.Rectangle
import it.neckar.geometry.Side
import it.neckar.geometry.Size
import it.neckar.open.i18n.TextKey
import it.neckar.open.provider.MultiProvider
import it.neckar.open.provider.SizedProvider2
import org.junit.jupiter.api.Test

/**
 * The window is 200 px wide and high, the content area fills it. The two categories are 100 px wide each, so their centers lie at 50 and
 * 150. From the outside to the inside the axis has 50 px for the labels, a gap of 3 px, ticks of 5 px and a line of 2 px. A character is
 * 10 px wide, a line of text 19 px high.
 */
class CategoryAxisLayerTest {
  private val gc = AxisRecordingContext()
  private val paintingContext = MockLayerPaintingContext().copy(gc = gc)
  private val chartState = paintingContext.chartSupport.rootChartState.also {
    it.windowSize = Size(200.0, 200.0)
    it.contentAreaSize = Size(200.0, 200.0)
    it.axisOrientationX = AxisOrientationX.OriginAtLeft
    it.axisOrientationY = AxisOrientationY.OriginAtTop
  }

  private var categoryLayout: EquisizedBoxLayout? = BoxLayoutCalculator.layout(200.0, 2, LayoutDirection.LeftToRight)

  @Test
  fun `a left axis has labels, ticks and line from the outside to the inside`() {
    paint(axis(Side.Left, Vicinity.Outside))

    assertThat(gc.lines).containsExactly(Line(59.0, 0.0, 59.0, 200.0), Line(53.0, 50.0, 58.0, 50.0), Line(53.0, 150.0, 58.0, 150.0))
    assertThat(gc.paintedTexts).containsExactly(PaintedText("aa", Rectangle(30.0, 40.5, 20.0, 19.0)), PaintedText("bbb", Rectangle(20.0, 140.5, 30.0, 19.0)))
  }

  @Test
  fun `a left axis with ticks inside has its line at the window edge`() {
    paint(axis(Side.Left, Vicinity.Inside))

    assertThat(gc.lines).containsExactly(Line(1.0, 0.0, 1.0, 200.0), Line(2.0, 50.0, 7.0, 50.0), Line(2.0, 150.0, 7.0, 150.0))
    assertThat(gc.paintedTexts).containsExactly(PaintedText("aa", Rectangle(10.0, 40.5, 20.0, 19.0)), PaintedText("bbb", Rectangle(10.0, 140.5, 30.0, 19.0)))
  }

  @Test
  fun `a right axis mirrors the left one`() {
    paint(axis(Side.Right, Vicinity.Outside))

    assertThat(gc.lines).containsExactly(Line(141.0, 0.0, 141.0, 200.0), Line(142.0, 50.0, 147.0, 50.0), Line(142.0, 150.0, 147.0, 150.0))
    assertThat(gc.paintedTexts).containsExactly(PaintedText("aa", Rectangle(150.0, 40.5, 20.0, 19.0)), PaintedText("bbb", Rectangle(150.0, 140.5, 30.0, 19.0)))
  }

  @Test
  fun `a right axis with ticks inside has its line at the window edge`() {
    paint(axis(Side.Right, Vicinity.Inside))

    assertThat(gc.lines).containsExactly(Line(199.0, 0.0, 199.0, 200.0), Line(193.0, 50.0, 198.0, 50.0), Line(193.0, 150.0, 198.0, 150.0))
    assertThat(gc.paintedTexts).containsExactly(PaintedText("aa", Rectangle(170.0, 40.5, 20.0, 19.0)), PaintedText("bbb", Rectangle(160.0, 140.5, 30.0, 19.0)))
  }

  @Test
  fun `a top axis has labels, ticks and line from the outside to the inside`() {
    paint(axis(Side.Top, Vicinity.Outside))

    assertThat(gc.lines).containsExactly(Line(0.0, 59.0, 200.0, 59.0), Line(50.0, 53.0, 50.0, 58.0), Line(150.0, 53.0, 150.0, 58.0))
    assertThat(gc.paintedTexts).containsExactly(PaintedText("aa", Rectangle(40.0, 31.0, 20.0, 19.0)), PaintedText("bbb", Rectangle(135.0, 31.0, 30.0, 19.0)))
  }

  @Test
  fun `a top axis with ticks inside has its line at the window edge`() {
    paint(axis(Side.Top, Vicinity.Inside))

    assertThat(gc.lines).containsExactly(Line(0.0, 1.0, 200.0, 1.0), Line(50.0, 2.0, 50.0, 7.0), Line(150.0, 2.0, 150.0, 7.0))
    assertThat(gc.paintedTexts).containsExactly(PaintedText("aa", Rectangle(40.0, 10.0, 20.0, 19.0)), PaintedText("bbb", Rectangle(135.0, 10.0, 30.0, 19.0)))
  }

  @Test
  fun `a bottom axis mirrors the top one`() {
    paint(axis(Side.Bottom, Vicinity.Outside))

    assertThat(gc.lines).containsExactly(Line(0.0, 141.0, 200.0, 141.0), Line(50.0, 142.0, 50.0, 147.0), Line(150.0, 142.0, 150.0, 147.0))
    assertThat(gc.paintedTexts).containsExactly(PaintedText("aa", Rectangle(40.0, 150.0, 20.0, 19.0)), PaintedText("bbb", Rectangle(135.0, 150.0, 30.0, 19.0)))
  }

  @Test
  fun `a bottom axis with ticks inside has its line at the window edge`() {
    paint(axis(Side.Bottom, Vicinity.Inside))

    assertThat(gc.lines).containsExactly(Line(0.0, 199.0, 200.0, 199.0), Line(50.0, 193.0, 50.0, 198.0), Line(150.0, 193.0, 150.0, 198.0))
    assertThat(gc.paintedTexts).containsExactly(PaintedText("aa", Rectangle(40.0, 171.0, 20.0, 19.0)), PaintedText("bbb", Rectangle(135.0, 171.0, 30.0, 19.0)))
  }

  @Test
  fun `a title lies at the outer edge and takes its space from the labels`() {
    paint(axis(Side.Top, Vicinity.Inside) { setTitle("title") })
    assertThat(gc.paintedTexts.map { it.text to it.area.getY() }).containsExactly("title" to 0.0, "aa" to 35.0, "bbb" to 35.0)

    gc.forgetRecords()
    paint(axis(Side.Bottom, Vicinity.Inside) { setTitle("title") })
    assertThat(gc.paintedTexts.map { it.text to it.area.getY() }).containsExactly("title" to 181.0, "aa" to 146.0, "bbb" to 146.0)

    gc.forgetRecords()
    paint(axis(Side.Left, Vicinity.Outside) { setTitle("title") })
    //25 px remain for the label that needs 30 px
    assertThat(gc.paintedTexts.drop(1).map { it.area }).containsExactly(Rectangle(30.0, 40.5, 20.0, 19.0), Rectangle(25.0, 140.5, 25.0, 19.0))
  }

  @Test
  fun `the background covers the whole size of the axis`() {
    val red = Color.red()

    Side.entries.forEach { side -> paint(axis(side, Vicinity.Outside) { background = { red } }) }

    assertThat(gc.backgrounds).containsExactlyInAnyOrder(
      Rectangle(0.0, 0.0, 60.0, 200.0),
      Rectangle(140.0, 0.0, 60.0, 200.0),
      Rectangle(0.0, 0.0, 200.0, 60.0),
      Rectangle(0.0, 140.0, 200.0, 60.0),
    )
  }

  @Test
  fun `a category whose center lies outside the content viewport has neither tick nor label`() {
    chartState.contentViewportMargin = Insets.of(60.0, 0.0, 0.0, 60.0)

    listOf(Side.Left, Side.Bottom).forEach { side ->
      gc.forgetRecords()
      paint(axis(side, Vicinity.Outside))

      assertThat(gc.paintedTexts.map { it.text }).containsExactly("bbb")
      assertThat(gc.lines).hasSize(2)
    }
  }

  @Test
  fun `the categories follow the translation`() {
    chartState.windowTranslation = Distance.of(20.0, 30.0)

    paint(axis(Side.Bottom, Vicinity.Outside))
    assertThat(gc.paintedTexts.map { it.area.getX() }).containsExactly(60.0, 155.0)

    gc.forgetRecords()
    paint(axis(Side.Left, Vicinity.Outside))
    assertThat(gc.paintedTexts.map { it.area.getY() }).containsExactly(70.5, 170.5)
  }

  @Test
  fun `a category without a visible label keeps its tick`() {
    listOf(Side.Left, Side.Bottom).forEach { side ->
      gc.forgetRecords()
      paint(axis(side, Vicinity.Outside) { labelVisibleCondition = LabelVisibleCondition.modulo(2) })

      assertThat(gc.paintedTexts.map { it.text }).containsExactly("bbb")
      assertThat(gc.lines).hasSize(3)
    }
  }

  @Test
  fun `each label has the color of its category`() {
    val red = Color.red()
    val blue = Color.blue()

    listOf(Side.Left, Side.Bottom).forEach { side ->
      gc.forgetRecords()
      paint(axis(side, Vicinity.Outside) { categoryLabelColor = MultiProvider { if (it == 0) red else blue } })
      assertThat(gc.textColors).containsExactly(red, blue)

      gc.forgetRecords()
      paint(axis(side, Vicinity.Outside) { tickLabelColor = { blue } })
      assertThat(gc.textColors).containsExactly(blue, blue)
    }
  }

  @Test
  fun `ticks and line without a width or length are not painted`() {
    listOf(Side.Left, Side.Bottom).forEach { side ->
      gc.forgetRecords()
      paint(axis(side, Vicinity.Outside) { tickLength = 0.0 })
      paint(axis(side, Vicinity.Outside) { tickLineWidth = 0.0 })
      //only the axis lines
      assertThat(gc.lines).hasSize(2)

      gc.forgetRecords()
      paint(axis(side, Vicinity.Outside) { axisLineWidth = 0.0 })
      //only the ticks
      assertThat(gc.lines).hasSize(2)
    }
  }

  @Test
  fun `an axis whose layout vanishes paints nothing`() {
    val axis = axis(Side.Left, Vicinity.Outside)
    paint(axis)
    assertThat(axis.layout.numberOfBoxes).isEqualTo(2)

    gc.forgetRecords()
    categoryLayout = null
    paint(axis)

    assertThat(axis.layout).isSameInstanceAs(EquisizedBoxLayout.empty)
    assertThat(gc.lines).isEmpty()
    assertThat(gc.paintedTexts).isEmpty()
  }

  private fun axis(side: Side, tickOrientation: Vicinity, configure: CategoryAxisLayer.Configuration.() -> Unit = {}): CategoryAxisLayer {
    return CategoryAxisLayer(SizedProvider2.forList(listOf(TextKey.simple("aa"), TextKey.simple("bbb"))), { categoryLayout }) {
      this.side = side
      this.tickOrientation = tickOrientation
      paintRange = AxisConfiguration.PaintRange.Continuous
      size = 60.0
      axisLineWidth = 2.0
      tickLength = 5.0
      tickLabelGap = 3.0
      titleGap = 6.0
      configure()
    }
  }

  private fun paint(axis: CategoryAxisLayer) {
    axis.layout(paintingContext)
    gc.saved {
      axis.paint(paintingContext)
    }
  }

  /**
   * A line on the canvas from its left or upper end to the other one
   */
  private data class Line(val startX: Double, val startY: Double, val endX: Double, val endY: Double)

  /**
   * Records lines, texts with their color and filled rectangles
   */
  private class AxisRecordingContext(
    private val texts: TextRecordingContext = TextRecordingContext(MockCanvasRenderingContext().also { it.canvasSize = Size(200.0, 200.0) }),
  ) : CanvasRenderingContext by texts {
    val paintedTexts: MutableList<PaintedText> by texts::paintedTexts
    val textColors: MutableList<CanvasPaint> = mutableListOf()
    val lines: MutableList<Line> = mutableListOf()
    val backgrounds: MutableList<Rectangle> = mutableListOf()

    private var fillStyle: CanvasPaint? = null

    override val canvas: Canvas = MockCanvas(this)

    fun forgetRecords() {
      paintedTexts.clear()
      textColors.clear()
      lines.clear()
      backgrounds.clear()
    }

    override fun fillStyle(color: CanvasPaint) {
      fillStyle = color
    }

    override fun strokeLine(startX: Double, startY: Double, endX: Double, endY: Double) {
      lines.add(Line(translationX + minOf(startX, endX), translationY + minOf(startY, endY), translationX + maxOf(startX, endX), translationY + maxOf(startY, endY)))
    }

    override fun fillRect(x: Double, y: Double, width: Double, height: Double, xType: LocationType, yType: LocationType) {
      backgrounds.add(Rectangle(translationX + minOf(x, x + width), translationY + minOf(y, y + height), maxOf(width, -width), maxOf(height, -height)))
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
      textColors.add(requireNotNull(fillStyle))
      texts.fillText(text, x, y, anchorDirection, gapHorizontal, gapVertical, maxWidth, maxHeight, stringShortener)
    }
  }
}
