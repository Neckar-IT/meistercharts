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
package com.meistercharts.api.category

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isSameInstanceAs
import com.meistercharts.Meistercharts
import com.meistercharts.api.line.LineChartSimpleStyle
import com.meistercharts.canvas.Canvas
import com.meistercharts.canvas.CanvasFactory
import com.meistercharts.canvas.CanvasType
import com.meistercharts.canvas.ChartSupport
import com.meistercharts.canvas.Meisterchart
import com.meistercharts.canvas.MeisterchartBuilder
import com.meistercharts.canvas.MeisterchartFactory
import com.meistercharts.canvas.MockCanvas
import com.meistercharts.canvas.paintable.RectanglePaintable
import com.meistercharts.charts.CategoryLineChartGestalt
import com.meistercharts.font.FontDescriptor
import com.meistercharts.font.FontMetrics
import com.meistercharts.font.FontMetricsCache
import it.neckar.geometry.Size
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

/**
 * The styles are plain objects as a JavaScript caller passes them.
 */
class CategoryLineChartExtensionsTest {
  private val previousFactory = Meistercharts.meisterchartFactory
  private val previousFontMetrics = Meistercharts.fontMetricsCache
  private lateinit var gestalt: CategoryLineChartGestalt
  private lateinit var chartSupport: ChartSupport

  @BeforeTest
  fun createChart() {
    Meistercharts.meisterchartFactory = MockCanvasChartFactory
    Meistercharts.fontMetricsCache = object : FontMetricsCache {
      override fun get(font: FontDescriptor): FontMetrics = FontMetrics.empty
    }
    gestalt = CategoryLineChartGestalt()
    val builder = object : MeisterchartBuilder("test", meisterchartFactory = MockCanvasChartFactory) {}
    gestalt.configure(builder)
    chartSupport = builder.createChartSupport(MockCanvas())
  }

  @AfterTest
  fun disposeChart() {
    chartSupport.dispose()
    Meistercharts.meisterchartFactory = previousFactory
    Meistercharts.fontMetricsCache = previousFontMetrics
  }

  @Test
  fun emptySymbolSizesKeepTheSymbolsOfTheTooltip() {
    val before = symbols()

    gestalt.applyStyle(js("({ tooltipStyle: { symbolSizes: [], labelWidth: 77 } })").unsafeCast<LineChartSimpleStyle>())

    assertThat(symbols()).isSameInstanceAs(before)
    assertThat(gestalt.balloonTooltipSupport.tooltipContentPaintable.delegate.configuration.maxLabelWidth).isEqualTo(77.0)
  }

  @Test
  fun theFirstSymbolSizeAppliesToTheTooltip() {
    gestalt.applyStyle(js("({ tooltipStyle: { symbolSizes: [{ width: 20, height: 10 }, { width: 1, height: 1 }] } })").unsafeCast<LineChartSimpleStyle>())

    assertThat((symbols().valueAt(0) as RectanglePaintable).boundingBox.size).isEqualTo(Size(20.0, 10.0))
  }

  private fun symbols() = gestalt.balloonTooltipSupport.tooltipContentPaintable.delegate.configuration.symbols

  private object MockCanvasChartFactory : MeisterchartFactory {
    override fun createChart(chartSupport: ChartSupport, description: String): Meisterchart = error("no chart expected")

    override val canvasFactory: CanvasFactory = object : CanvasFactory {
      override fun createCanvas(type: CanvasType, size: Size): Canvas = MockCanvas(type = type)
      override fun createCanvasWithPhysicalSize(physicalSize: Size, type: CanvasType): Canvas = MockCanvas(type = type)
    }
  }
}
