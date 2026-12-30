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
package com.meistercharts.algorithms.layers.axis

import assertk.*
import assertk.assertions.*
import com.meistercharts.algorithms.layers.AxisConfiguration
import com.meistercharts.algorithms.layers.handle
import com.meistercharts.canvas.CanvasRenderingContext
import com.meistercharts.canvas.mock.MockCanvasRenderingContext
import com.meistercharts.canvas.mock.MockLayerPaintingContext
import com.meistercharts.canvas.mock.PaintedText
import com.meistercharts.canvas.mock.TextRecordingContext
import com.meistercharts.color.CanvasPaint
import com.meistercharts.color.Color
import com.meistercharts.events.EventConsumption
import com.meistercharts.model.Insets
import com.meistercharts.model.Vicinity
import com.meistercharts.range.ValueRange
import com.meistercharts.style.BoxStyle
import it.neckar.events.MouseMoveEvent
import it.neckar.geometry.AxisOrientationX
import it.neckar.geometry.AxisOrientationY
import it.neckar.geometry.Coordinates
import it.neckar.geometry.Distance
import it.neckar.geometry.Rectangle
import it.neckar.geometry.Side
import it.neckar.geometry.Size
import it.neckar.open.formatting.intFormat
import it.neckar.open.provider.DoublesProvider
import it.neckar.open.provider.MultiDoublesProvider
import it.neckar.open.provider.MultiProvider
import org.junit.jupiter.api.Test

/**
 * The window is 200 px wide and high, the content area fills it. The value range 0..10 therefore has 20 px for each 1.0. The axis is
 * 60 px wide: its line lies at the inner end, or at the window edge when the ticks lie inside. A character is 10 px wide, a line 19 px high; the box has no padding and the arrow head is 10 px long.
 */
class ValueAxisHudLayerTest {
  private val gc = ArrowRecordingContext()
  private val paintingContext = MockLayerPaintingContext().copy(gc = gc)
  private val chartSupport = paintingContext.chartSupport
  private val chartState = chartSupport.rootChartState.also {
    it.windowSize = Size(200.0, 200.0)
    it.contentAreaSize = Size(200.0, 200.0)
    it.axisOrientationX = AxisOrientationX.OriginAtLeft
    it.axisOrientationY = AxisOrientationY.OriginAtBottom
  }

  @Test
  fun `the box lies beside the axis line on the side of the ticks`() {
    assertThat(boxOfThreshold(Side.Left, Vicinity.Outside)).isEqualTo(Rectangle(40.0, 90.5, 10.0, 19.0))
    assertThat(boxOfThreshold(Side.Left, Vicinity.Inside)).isEqualTo(Rectangle(10.0, 90.5, 10.0, 19.0))
    assertThat(boxOfThreshold(Side.Right, Vicinity.Outside)).isEqualTo(Rectangle(150.0, 90.5, 10.0, 19.0))
    assertThat(boxOfThreshold(Side.Right, Vicinity.Inside)).isEqualTo(Rectangle(180.0, 90.5, 10.0, 19.0))
    assertThat(boxOfThreshold(Side.Top, Vicinity.Outside)).isEqualTo(Rectangle(95.0, 31.0, 10.0, 19.0))
    assertThat(boxOfThreshold(Side.Top, Vicinity.Inside)).isEqualTo(Rectangle(95.0, 10.0, 10.0, 19.0))
    assertThat(boxOfThreshold(Side.Bottom, Vicinity.Outside)).isEqualTo(Rectangle(95.0, 150.0, 10.0, 19.0))
    assertThat(boxOfThreshold(Side.Bottom, Vicinity.Inside)).isEqualTo(Rectangle(95.0, 171.0, 10.0, 19.0))
  }

  @Test
  fun `the label has the format of the ticks and follows its value`() {
    var value = 5.0
    val hud = hudLayer(axis(Side.Left), DoublesProvider.of(2) { if (it == 0) value else 2.0 })

    paint(hud)
    value = 7.0
    paint(hud)

    assertThat(gc.paintedTexts.map { it.text }).containsExactly("5", "2", "7", "2")
  }

  @Test
  fun `a label on a vertical axis is as wide as the space between arrow head and window edge at most`() {
    paint(hudLayer(axis(Side.Left), DoublesProvider.forValues(5.0)) { labels = HudLabelsProvider { _, _ -> listOf("a long label") } })

    assertThat(gc.paintedTexts).containsExactly(PaintedText("a long label", Rectangle(0.0, 90.5, 50.0, 19.0)))
  }

  @Test
  fun `a label on a horizontal axis is not shortened`() {
    paint(hudLayer(axis(Side.Bottom), DoublesProvider.forValues(5.0)) { labels = HudLabelsProvider { _, _ -> listOf("a long label") } })

    assertThat(gc.paintedTexts.single().area.getWidth()).isEqualTo(120.0)
  }

  @Test
  fun `an axis too narrow for a label has only the arrow head`() {
    //4 px are less than the arrow head; 15 px leave less than the padding of the box beside it
    listOf(4.0 to Insets.empty, 15.0 to Insets.of(5.0)).forEach { (axisSize, boxPadding) ->
      gc.arrowColors.clear()
      val hud = hudLayer(axis(Side.Left) { size = axisSize }, DoublesProvider.forValues(5.0)) {
        boxStyles = MultiProvider.always(BoxStyle(fill = Color.white, padding = boxPadding))
      }

      paint(hud)

      assertThat(gc.paintedTexts).isEmpty()
      assertThat(hud.paintingVariables().boundingBoxes.width(0), "box width on $axisSize px").isEqualTo(0.0)
      assertThat(gc.arrowColors).hasSize(1)
    }
  }

  @Test
  fun `a value outside the content viewport has no element`() {
    chartState.contentViewportMargin = Insets.of(50.0, 50.0, 50.0, 50.0)

    //7.5 lies on the edge of the viewport
    val values = DoublesProvider.forValues(1.0, 5.0, 7.5, 9.0, Double.NaN)
    paint(hudLayer(axis(Side.Left), values))
    paint(hudLayer(axis(Side.Bottom), values))

    assertThat(gc.paintedTexts.map { it.text }).containsExactly("5", "8", "5", "8")
  }

  @Test
  fun `a value outside the value range has an element only when the axis reaches beyond the content area`() {
    chartState.contentAreaSize = Size(100.0, 100.0)
    chartState.windowTranslation = Distance.of(50.0, 50.0)

    val values = DoublesProvider.forValues(-1.0, 0.0, 10.0, 11.0)
    listOf(Side.Left, Side.Bottom).forEach { side ->
      gc.paintedTexts.clear()
      paint(hudLayer(axis(side) { paintRange = AxisConfiguration.PaintRange.ContentArea }, values))
      assertThat(gc.paintedTexts.map { it.text }).containsExactly("0", "10")

      gc.paintedTexts.clear()
      paint(hudLayer(axis(side) { paintRange = AxisConfiguration.PaintRange.Continuous }, values))
      assertThat(gc.paintedTexts.map { it.text }).containsExactly("-1", "0", "10", "11")
    }
  }

  @Test
  fun `the arrow head has the color of the border, else of the box, else of the text`() {
    val styles = listOf(
      BoxStyle(fill = Color.white, borderColor = Color.blue),
      BoxStyle(fill = Color.white, borderColor = null),
      BoxStyle(fill = null, borderColor = null),
    )
    val hud = hudLayer(axis(Side.Left), DoublesProvider.forValues(2.0, 5.0, 8.0)) {
      boxStyles = MultiProvider { styles[it] }
      boxStylesActive = MultiProvider { styles[it] }
      textColors = MultiProvider.always(Color.green())
      textColorsActive = MultiProvider.always(Color.red())
    }

    paint(hud)
    assertThat(gc.arrowColors).containsExactly(Color.blue(), Color.white(), Color.green())

    gc.arrowColors.clear()
    hud.configuration.setActiveHudElementIndex(2)
    paint(hud)
    assertThat(gc.arrowColors).containsExactly(Color.blue(), Color.white(), Color.red())
  }

  @Test
  fun `the mouse activates the element whose value is nearest and paints it on top`() {
    //The boxes cover 90.5..109.5 and 80.5..99.5
    val hud = hudLayer(axis(Side.Left), DoublesProvider.forValues(5.0, 5.5))
    val interactions = hud.mouseOverInteractions()
    paint(hud)

    interactions.moveMouseTo(Coordinates(45.0, 93.0))
    assertThat(hud.configuration.activeHudElementIndex).isEqualTo(1)
    gc.paintedTexts.clear()
    paint(hud)
    assertThat(gc.paintedTexts.map { it.text }).containsExactly("5", "6")

    interactions.moveMouseTo(Coordinates(45.0, 97.0))
    assertThat(hud.configuration.activeHudElementIndex).isEqualTo(0)
    gc.paintedTexts.clear()
    paint(hud)
    assertThat(gc.paintedTexts.map { it.text }).containsExactly("6", "5")

    interactions.moveMouseTo(Coordinates(100.0, 93.0))
    assertThat(hud.configuration.activeHudElementIndex).isEqualTo(HudElementIndex.None)
  }

  private fun boxOfThreshold(side: Side, tickOrientation: Vicinity): Rectangle {
    val hud = hudLayer(axis(side) { this.tickOrientation = tickOrientation }, DoublesProvider.forValues(5.0))
    gc.paintedTexts.clear()
    paint(hud)

    val boundingBoxes = hud.paintingVariables().boundingBoxes
    val boundingBox = Rectangle(boundingBoxes.x(0), boundingBoxes.y(0), boundingBoxes.width(0), boundingBoxes.height(0))
    assertThat(gc.paintedTexts.single().area).isEqualTo(boundingBox)
    return boundingBox
  }

  private fun axis(side: Side, configure: ValueAxisLayer.Configuration.() -> Unit = {}): ValueAxisLayer {
    return ValueAxisLayer("", ValueRange.linear(0.0, 10.0)) {
      this.side = side
      size = 60.0
      axisLineWidth = 0.0
      tickOrientation = Vicinity.Outside
      ticksFormat = intFormat
      configure()
    }
  }

  private fun hudLayer(axis: ValueAxisLayer, values: DoublesProvider, configure: ValueAxisHudLayer.Configuration.() -> Unit = {}): ValueAxisHudLayer {
    axis.layout(paintingContext)
    return axis.hudLayer(values).also {
      it.configuration.boxStyles = MultiProvider.always(BoxStyle(fill = Color.white, padding = Insets.empty))
      it.configuration.boxStylesActive = it.configuration.boxStyles
      it.configuration.arrowHeadLength = MultiDoublesProvider.always(10.0)
      it.configuration.configure()
    }
  }

  private fun ValueAxisHudInteractionLayer.moveMouseTo(location: Coordinates?) {
    assertThat(handle(MouseMoveEvent(1.0, location), chartSupport)).isEqualTo(EventConsumption.Ignored)
  }

  private fun paint(hud: ValueAxisHudLayer) {
    hud.layout(paintingContext)
    hud.paint(paintingContext)
  }

  /**
   * Records the texts and the color of every filled path. The arrow head is the only path: the boxes have no rounded corners.
   */
  private class ArrowRecordingContext(
    private val texts: TextRecordingContext = TextRecordingContext(MockCanvasRenderingContext().also { it.canvasSize = Size(200.0, 200.0) }),
  ) : CanvasRenderingContext by texts {
    val paintedTexts: MutableList<PaintedText> by texts::paintedTexts
    val arrowColors: MutableList<CanvasPaint> = mutableListOf()

    private var fillStyle: CanvasPaint? = null

    override fun fillStyle(color: CanvasPaint) {
      fillStyle = color
    }

    override fun fill(color: CanvasPaint) {
      fillStyle(color)
    }

    override fun fill() {
      arrowColors.add(requireNotNull(fillStyle))
    }
  }
}
