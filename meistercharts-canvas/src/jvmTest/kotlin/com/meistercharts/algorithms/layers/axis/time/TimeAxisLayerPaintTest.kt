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
package com.meistercharts.algorithms.layers.axis.time

import assertk.*
import assertk.assertions.*
import com.meistercharts.Meistercharts
import com.meistercharts.canvas.Canvas
import com.meistercharts.canvas.CanvasRenderingContext
import com.meistercharts.canvas.LocationType
import com.meistercharts.canvas.MockCanvas
import com.meistercharts.canvas.i18nSupport
import com.meistercharts.canvas.mock.MockCanvasRenderingContext
import com.meistercharts.canvas.mock.MockLayerPaintingContext
import com.meistercharts.canvas.saved
import com.meistercharts.canvas.text.CanvasStringShortener
import com.meistercharts.color.CanvasPaint
import com.meistercharts.color.Color
import com.meistercharts.font.FontDescriptor
import com.meistercharts.font.FontDescriptorFragment
import com.meistercharts.model.Insets
import com.meistercharts.time.TimeRange
import it.neckar.datetime.minimal.LocalDate
import it.neckar.datetime.minimal.LocalDateTime
import it.neckar.datetime.minimal.LocalTime
import it.neckar.geometry.Direction
import it.neckar.geometry.Distance
import it.neckar.geometry.Rectangle
import it.neckar.geometry.Side
import it.neckar.geometry.Size
import it.neckar.open.i18n.I18nConfiguration
import it.neckar.open.provider.MultiProvider
import it.neckar.open.unit.si.ms
import org.junit.jupiter.api.Test

/**
 * The window is 1,000 px wide and 200 px high and shows 100 seconds from 12:00:30, so a minute is 600 px wide. The offset area marks the
 * minutes, the ticks above it the seconds. A character is as wide as half of its font size.
 */
class TimeAxisLayerPaintTest {
  private val gc = TimeAxisRecordingContext()
  private val paintingContext = MockLayerPaintingContext().copy(gc = gc)
  private val chartState = paintingContext.chartSupport.rootChartState.also {
    it.windowSize = gc.canvasSize
    it.contentAreaSize = gc.canvasSize
    paintingContext.chartSupport.i18nSupport.selectedConfiguration = I18nConfiguration.GermanyUTC
  }

  private val noon: @ms Double = LocalDateTime(LocalDate(2026, 12, 26), LocalTime(12, 0, 0)).toMillis(offset = 0.0)

  private val timeRange = TimeRange(noon + 30_000.0, noon + 130_000.0)

  @Test
  fun `the seconds lie above the areas of the minutes`() {
    paint(axis())

    assertThat(gc.areas).containsExactly(
      Area(evenFill, Rectangle(0.0, 144.0, 300.0, 30.0)),
      Area(oddFill, Rectangle(300.0, 144.0, 600.0, 30.0)),
      Area(evenFill, Rectangle(900.0, 144.0, 100.0, 30.0)),
    )
    //The last area is too narrow for a label
    assertThat(gc.offsetLabels()).containsExactly(Text("26.12.26, 12:00", 150.0, 159.0, 30.0), Text("26.12.26, 12:01", 600.0, 159.0, 30.0))
    //12:01:00 and 12:02:00 are labeled by the offset area
    assertThat(gc.tickLabels().map { it.text to it.x }).containsExactly(
      "12:00:30" to 0.0, "12:00:40" to 100.0, "12:00:50" to 200.0, "12:01:10" to 400.0, "12:01:20" to 500.0,
      "12:01:30" to 600.0, "12:01:40" to 700.0, "12:01:50" to 800.0, "12:02:10" to 1_000.0,
    )
  }

  @Test
  fun `a minute has a line through the offset area, a second a short tick`() {
    paint(axis())

    assertThat(gc.lines.first()).isEqualTo(Line(0.0, 110.5, 1_000.0, 110.5))
    assertThat(gc.lines).contains(Line(100.0, 116.0, 100.0, 111.0))
    assertThat(gc.lines.filter { it.startY == 174.0 }).containsExactly(Line(300.0, 174.0, 300.0, 110.0), Line(900.0, 174.0, 900.0, 110.0))
    assertThat(gc.lines).hasSize(12)
  }

  @Test
  fun `an offset tick at the start and at the end of the axis has its line for every width of the axis`() {
    val missingLines = listOf(60_000.0, 3_600_000.0).flatMap { duration: @ms Double ->
      (0..400).mapNotNull { margin ->
        gc.forgetRecords()
        chartState.contentViewportMargin = Insets.of(0.0, 0.0, 0.0, margin.toDouble())
        chartState.contentAreaSize = Size(1_000.0 - margin, 200.0)
        chartState.windowTranslation = Distance.of(margin.toDouble(), 0.0)

        paint(axis(TimeRange(noon, noon + duration)))

        val lines = gc.lines.count { it.startY == 174.0 }
        "$duration ms with a margin of $margin: $lines lines".takeIf { lines != 2 }
      }
    }

    assertThat(missingLines).isEmpty()
  }

  @Test
  fun `ticks without a width or length are not painted`() {
    listOf<TimeAxisLayer.Configuration.() -> Unit>({ tickLength = 0.0 }, { tickLineWidth = 0.0 }).forEach { hide ->
      gc.forgetRecords()
      paint(axis(configure = hide))

      //the axis and the two minutes
      assertThat(gc.lines).hasSize(3)
      assertThat(gc.tickLabels()).hasSize(9)
    }
  }

  @Test
  fun `the offset areas end with an axis that is shorter than the window`() {
    chartState.contentViewportMargin = Insets.of(0.0, 300.0, 0.0, 100.0)

    //January starts at 250, February behind the window
    paint(axis(TimeRange(noon, noon + 22 * 86_400_000.0)))

    assertThat(gc.areas.map { it.area.left to it.area.right }).containsExactly(100.0 to 250.0, 250.0 to 700.0)
    assertThat(gc.offsetLabels().map { it.text to it.x }).containsExactly("Januar\u00A02027" to 475.0)
  }

  @Test
  fun `a window within one minute has its label at the center of the axis`() {
    chartState.contentViewportMargin = Insets.of(0.0, 300.0, 0.0, 100.0)

    paint(axis(TimeRange(noon + 10_000.0, noon + 14_000.0)))

    assertThat(gc.areas).containsExactly(Area(evenFill, Rectangle(100.0, 144.0, 600.0, 30.0)))
    assertThat(gc.offsetLabels()).containsExactly(Text("26.12.26, 12:00", 400.0, 159.0, 30.0))
  }

  @Test
  fun `the label of the first area is measured with the font it is painted with`() {
    //12:01:00 lies at 160, the label is 225 px wide and 150 px in the font of the ticks
    paint(axis(TimeRange(noon + 44_000.0, noon + 144_000.0)))

    assertThat(gc.offsetLabels().map { it.text }).containsExactly("26.12.26, 12:01", "26.12.26, 12:02")
  }

  @Test
  fun `a relative axis labels the ticks with their distance to now`() {
    Meistercharts.renderLoop.setCurrentFrameTimestampForTestsOnly(noon + 100_000.0)

    paint(axis { timestampsMode = TimeAxisLayer.TimestampsMode.Relative })

    assertThat(gc.tickLabels().map { it.text }).containsExactly(
      "-1 min 10 s 0 ms", "-1 min 0 s 0 ms", "-50 s 0 ms", "-30 s 0 ms", "-20 s 0 ms", "-10 s 0 ms", "0 ms", "+10 s 0 ms", "+30 s 0 ms",
    )
  }

  @Test
  fun `a time axis exists only at the bottom`() {
    listOf(Side.Left, Side.Right, Side.Top).forEach { side ->
      assertFailure { paint(axis { this.side = side }) }.isInstanceOf<UnsupportedOperationException>()
    }
  }

  private fun axis(timeRange: TimeRange = this.timeRange, configure: TimeAxisLayer.Configuration.() -> Unit = {}): TimeAxisLayer {
    return TimeAxisLayer(timeRange) {
      tickFont = { FontDescriptorFragment(20.0) }
      offsetTickFont = { FontDescriptorFragment(30.0) }
      offsetAreaFills = MultiProvider { if (it % 2 == 0) evenFill else oddFill }
      configure()
    }
  }

  private fun paint(axis: TimeAxisLayer) {
    axis.layout(paintingContext)
    gc.saved {
      axis.paint(paintingContext)
    }
  }

  private data class Line(val startX: Double, val startY: Double, val endX: Double, val endY: Double)

  /**
   * A text with its anchor on the canvas
   */
  private data class Text(val text: String, val x: Double, val y: Double, val fontSize: Double)

  private data class Area(val fill: CanvasPaint, val area: Rectangle)

  /**
   * Records areas, lines and texts, and restores the font like a real canvas
   */
  private class TimeAxisRecordingContext(
    private val delegate: MockCanvasRenderingContext = MockCanvasRenderingContext().also { it.canvasSize = Size(1_000.0, 200.0) },
  ) : CanvasRenderingContext by delegate {
    val texts: MutableList<Text> = mutableListOf()
    val lines: MutableList<Line> = mutableListOf()
    val areas: MutableList<Area> = mutableListOf()

    private val savedFonts: MutableList<FontDescriptor> = mutableListOf()
    private var fillStyle: CanvasPaint = Color.black()

    override val canvas: Canvas = MockCanvas(this)

    fun tickLabels(): List<Text> = texts.filter { it.fontSize == 20.0 }

    fun offsetLabels(): List<Text> = texts.filter { it.fontSize == 30.0 }

    fun forgetRecords() {
      texts.clear()
      lines.clear()
      areas.clear()
    }

    @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
    override fun save() {
      delegate.save()
      savedFonts.add(font)
    }

    @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
    override fun restore() {
      delegate.restore()
      font = savedFonts.removeLast()
    }

    override fun fillStyle(color: CanvasPaint) {
      fillStyle = color
    }

    override fun fill(color: CanvasPaint) {
      fillStyle = color
    }

    override fun calculateTextWidth(text: String): Double = text.length * font.size.size / 2.0

    override fun strokeLine(startX: Double, startY: Double, endX: Double, endY: Double) {
      lines.add(Line(translationX + startX, translationY + startY, translationX + endX, translationY + endY))
    }

    override fun fillRect(x: Double, y: Double, width: Double, height: Double, xType: LocationType, yType: LocationType) {
      areas.add(Area(fillStyle, Rectangle(translationX + x, translationY + y, width, height)))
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
      texts.add(Text(text, translationX + x, translationY + y, font.size.size))
    }
  }

  private companion object {
    val evenFill: Color = Color.red()
    val oddFill: Color = Color.blue()
  }
}
