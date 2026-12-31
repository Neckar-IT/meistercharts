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
package com.meistercharts.charts.timeline

import assertk.*
import assertk.assertions.*
import com.meistercharts.Meistercharts
import com.meistercharts.algorithms.layers.PaintingPropertyKey
import com.meistercharts.algorithms.layers.crosswire.CrossWireLayer
import com.meistercharts.algorithms.tile.TileIdentifier
import com.meistercharts.canvas.CanvasRenderingContext
import com.meistercharts.canvas.MeisterchartBuilder
import com.meistercharts.canvas.MockCanvas
import com.meistercharts.canvas.mock.MockCanvasRenderingContext
import com.meistercharts.canvas.mock.MockChartFactory
import com.meistercharts.canvas.mock.MockLayerPaintingContext
import com.meistercharts.canvas.i18nConfiguration
import com.meistercharts.canvas.paintingProperties
import com.meistercharts.canvas.textService
import com.meistercharts.history.DataSeriesId
import com.meistercharts.history.DecimalDataSeriesIndex
import com.meistercharts.history.DecimalDataSeriesIndexProvider
import com.meistercharts.history.EnumDataSeriesIndexProvider
import com.meistercharts.history.HistoryConfiguration
import com.meistercharts.history.HistoryEnum
import com.meistercharts.history.HistoryEnumSet
import com.meistercharts.history.HistoryUnit
import com.meistercharts.history.InMemoryHistoryStorage
import com.meistercharts.history.SamplingPeriod
import com.meistercharts.history.historyConfiguration
import com.meistercharts.history.impl.HistoryChunkBuilder
import com.meistercharts.history.impl.historyChunk
import com.meistercharts.model.Insets
import com.meistercharts.model.Zoom
import com.meistercharts.painter.LinePainter
import com.meistercharts.painter.NoLinePainter
import com.meistercharts.range.ValueRange
import com.meistercharts.tile.TileIndex
import com.meistercharts.time.TimeRange
import it.neckar.datetime.minimal.TimeConstants
import it.neckar.geometry.AxisOrientationX
import it.neckar.geometry.AxisOrientationY
import it.neckar.geometry.Size
import it.neckar.open.i18n.TextKey
import it.neckar.open.provider.MultiProvider
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.math.roundToInt

/**
 * The window is 1000 px wide and 500 px high and shows the one minute of the content area. The cross wire at 0.7 therefore stands at 42 s.
 */
class TimeLineChartGestaltTest {
  private val previousFactory = Meistercharts.meisterchartFactory

  private val start = TimeConstants.ReferenceTimestamp
  private val storage = InMemoryHistoryStorage()

  private val twoDecimals = historyConfiguration {
    decimalDataSeries(DataSeriesId(1), TextKey.simple("Mass Flow"), HistoryUnit("kg/h"))
    decimalDataSeries(DataSeriesId(2), TextKey.simple("Volume"), HistoryUnit("m³"))
  }
  private val twoEnums = historyConfiguration {
    enumDataSeries(DataSeriesId(3), TextKey.simple("Valve"), HistoryEnum.createSimple("Valve State", listOf("Open", "Closed")))
    enumDataSeries(DataSeriesId(4), TextKey.simple("Heating"), HistoryEnum.createSimple("Heating State", listOf("On", "Off")))
  }

  private val paintingContext = MockLayerPaintingContext().let { context ->
    context.copy(gc = MockCanvasRenderingContext().also { it.canvasSize = Size(1000.0, 500.0) })
  }
  private val chartSupport = paintingContext.chartSupport

  @BeforeEach
  fun setUp() {
    Meistercharts.meisterchartFactory = MockChartFactory
    chartSupport.rootChartState.also {
      it.windowSize = Size(1000.0, 500.0)
      it.contentAreaSize = Size(1000.0, 500.0)
      it.axisOrientationX = AxisOrientationX.OriginAtLeft
      it.axisOrientationY = AxisOrientationY.OriginAtBottom
    }
    chartSupport.paintingProperties.store(PaintingPropertyKey.SamplingPeriod, SamplingPeriod.EverySecond)
    chartSupport.paintingProperties.store(PaintingPropertyKey.MinGapDistance, 3_000.0)
    chartSupport.paintingProperties.store(PaintingPropertyKey.VisibleTimeRangeX, TimeRange(start, start + 60_000.0))
  }

  @AfterEach
  fun tearDown() {
    chartSupport.dispose()
    Meistercharts.meisterchartFactory = previousFactory
  }

  @Test
  fun `the content area shows 600 samples of the minimum sampling period`() {
    val gestalt = TimeLineChartGestalt()
    assertThat(gestalt.configuration.contentAreaDuration).isEqualTo(60_000.0)

    gestalt.configuration.minimumSamplingPeriod = SamplingPeriod.EverySecond
    assertThat(gestalt.configuration.contentAreaDuration).isEqualTo(600_000.0)

    assertThat(TimeLineChartGestalt { minimumSamplingPeriod = SamplingPeriod.EverySecond }.configuration.contentAreaDuration).isEqualTo(600_000.0)
  }

  @Test
  fun `a content area duration given at the creation is kept`() {
    val gestalt = TimeLineChartGestalt {
      minimumSamplingPeriod = SamplingPeriod.EverySecond
      contentAreaDuration = 5_000.0
    }

    assertThat(gestalt.configuration.contentAreaDuration).isEqualTo(5_000.0)
    assertThat(gestalt.timeAxisLayer.configuration.contentAreaTimeRange).isEqualTo(TimeRange(start, start + 5_000.0))
  }

  @Test
  fun `the time axis follows the content area duration and its size`() {
    val gestalt = TimeLineChartGestalt { timeAxisSize = 45.0 }
    assertThat(gestalt.timeAxisLayer.configuration.size).isEqualTo(45.0)

    gestalt.configuration.contentAreaDuration = 7_000.0
    gestalt.configuration.timeAxisSize = 30.0

    assertThat(gestalt.timeAxisLayer.configuration.contentAreaTimeRange).isEqualTo(TimeRange(start, start + 7_000.0))
    assertThat(gestalt.timeAxisLayer.configuration.size).isEqualTo(30.0)
  }

  @Test
  fun `only data series of the current history configuration are visible`() {
    val gestalt = TimeLineChartGestalt()
    val configuration = gestalt.configuration
    configuration.requestedVisibleValueAxesIndices = DecimalDataSeriesIndexProvider.indices { 5 }
    assertThat(configuration.actualVisibleDecimalSeriesIndices.size()).isEqualTo(0)
    assertThat(configuration.actualVisibleValueAxesIndices.size()).isEqualTo(0)

    configuration.historyConfiguration = twoDecimals
    assertThat(configuration.actualVisibleDecimalSeriesIndices.size()).isEqualTo(2)
    assertThat(configuration.actualVisibleValueAxesIndices.size()).isEqualTo(2)
    assertThat(configuration.actualVisibleEnumSeriesIndices.size()).isEqualTo(0)

    configuration.historyConfiguration = twoEnums
    assertThat(configuration.actualVisibleEnumSeriesIndices.size()).isEqualTo(2)

    configuration.showEnumSeriesAtMost(1)
    assertThat(configuration.actualVisibleEnumSeriesIndices.size()).isEqualTo(1)

    configuration.showAllEnumSeries()
    assertThat(configuration.actualVisibleEnumSeriesIndices.size()).isEqualTo(2)
  }

  @Test
  fun `the decimal area ends above the stripes, the stripes above the time axis`() {
    val gestalt = TimeLineChartGestalt(storage, twoEnums) { timeAxisSize = 60.0 }
    val viewport = gestalt.viewportSupport

    //two stripes of 22 px, 14 px between them, 10 px above and below
    assertThat(viewport.enumsAreaViewportMarginBottom()).isEqualTo(60.0)
    assertThat(viewport.enumAreaViewportMarginTop(500.0)).isEqualTo(362.0)
    assertThat(viewport.enumsAreaViewportMargin(500.0)).isEqualTo(Insets.of(362.0, 0.0, 60.0, 0.0))
    assertThat(viewport.decimalsAreaViewportMarginBottom()).isEqualTo(138.0)
    assertThat(viewport.decimalsAreaViewportClipMargin()).isEqualTo(Insets.onlyBottom(138.0))

    gestalt.configuration.showTimeAxis = false
    assertThat(viewport.enumsAreaViewportMargin(500.0)).isEqualTo(Insets.of(422.0, 0.0, 0.0, 0.0))
    assertThat(viewport.decimalsAreaViewportClipMargin()).isEqualTo(Insets.onlyBottom(78.0))

    //without a stripe there is no space above and below either
    gestalt.configuration.requestVisibleEnumSeriesIndices = EnumDataSeriesIndexProvider.empty()
    assertThat(viewport.decimalsAreaViewportClipMargin()).isEqualTo(Insets.empty)
  }

  @Test
  fun `the margin of the decimal area keeps the sides and the top of the content viewport`() {
    val gestalt = TimeLineChartGestalt(storage, twoEnums) { timeAxisSize = 60.0 }

    gestalt.contentViewportMargin = Insets.of(5.0, 6.0, 7.0, 8.0)
    assertThat(gestalt.viewportSupport.decimalsAreaViewportMargin()).isEqualTo(Insets.of(5.0, 6.0, 138.0, 8.0))

    gestalt.contentViewportMargin = Insets.of(5.0, 6.0, 7.0, 9.0)
    assertThat(gestalt.viewportSupport.decimalsAreaViewportMargin()).isEqualTo(Insets.of(5.0, 6.0, 138.0, 9.0))

    gestalt.contentViewportMargin = Insets.of(5.0, 4.0, 7.0, 9.0)
    assertThat(gestalt.viewportSupport.decimalsAreaViewportMargin()).isEqualTo(Insets.of(5.0, 4.0, 138.0, 9.0))
  }

  @Test
  fun `titles on top of the value axes keep a larger margin`() {
    val gestalt = TimeLineChartGestalt()

    gestalt.configuration.applyValueAxisTitleOnTop(40.0)
    assertThat(gestalt.contentViewportMargin.top).isEqualTo(40.0)

    gestalt.configuration.applyValueAxisTitleOnTop(30.0)
    assertThat(gestalt.contentViewportMargin.top).isEqualTo(40.0)
  }

  @Test
  fun `a style for the value axes reaches existing and new axes`() {
    val gestalt = TimeLineChartGestalt(storage, twoDecimals)
    val existing = gestalt.getValueAxisLayer(DecimalDataSeriesIndex(0))

    gestalt.configuration.valueAxisStyleConfiguration = { style, dataSeriesIndex -> style.size = 120.0 + dataSeriesIndex.value }

    assertThat(existing.configuration.size).isEqualTo(120.0)
    assertThat(gestalt.getValueAxisLayer(DecimalDataSeriesIndex(1)).configuration.size).isEqualTo(121.0)
  }

  @Test
  fun `the cross wire shows the latest value of each decimal data series at its height`() {
    store(twoDecimals) {
      addDecimalValues(start + 39_000.0, 1.0, 1.0)
      addDecimalValues(start + 41_000.0, 2.5, 7.5)
      addDecimalValues(start + 43_000.0, 9.0, 9.0)
    }
    val gestalt = TimeLineChartGestalt(storage, twoDecimals) { lineValueRanges = MultiProvider.always(ValueRange.linear(0.0, 10.0)) }

    assertThat(gestalt.crossWireLayerDecimalValues.labels()).containsExactly(375.0 to "2.5\u202Fkg/h", 125.0 to "7.5\u202Fm³")
  }

  @Test
  fun `a decimal data series without a value at the cross wire has no location`() {
    store(twoDecimals) { addDecimalValues(start + 41_000.0, Double.NaN, 7.5) }
    val gestalt = TimeLineChartGestalt(storage, twoDecimals) { lineValueRanges = MultiProvider.always(ValueRange.linear(0.0, 10.0)) }

    assertThat(gestalt.crossWireLayerDecimalValues.labels().map { it.first }).containsExactly(Double.NaN, 125.0)
  }

  @Test
  fun `the cross wire has no labels within a gap`() {
    store(twoDecimals) { addDecimalValues(start + 38_000.0, 1.0, 1.0) }
    val gestalt = TimeLineChartGestalt(storage, twoDecimals)

    assertThat(gestalt.crossWireLayerDecimalValues.labels()).isEmpty()
  }

  @Test
  fun `the cross wire has no labels for hidden lines`() {
    store(twoDecimals) { addDecimalValues(start + 41_000.0, 1.0, 1.0) }
    val gestalt = TimeLineChartGestalt(storage, twoDecimals) { requestedVisibleDecimalSeriesIndices = DecimalDataSeriesIndexProvider.empty() }

    assertThat(gestalt.crossWireLayerDecimalValues.labels()).isEmpty()
  }

  @Test
  fun `the cross wire shows the enum value at the center of its stripe`() {
    store(twoEnums) { addEnumValues(start + 41_000.0, HistoryEnumSet.forEnumValue(1).bitset, HistoryEnumSet.forEnumValue(0).bitset) }
    val gestalt = TimeLineChartGestalt(storage, twoEnums)
    gestalt.historyEnumLayerTransformed.layout(paintingContext)

    assertThat(gestalt.crossWireLayerEnumValues.labels()).containsExactly(383.0 to "Closed", 419.0 to "On")
  }

  @Test
  fun `a missing enum value has no location`() {
    store(twoEnums) { addEnumValues(start + 41_000.0, HistoryEnumSet.NoValueAsInt, HistoryEnumSet.forEnumValue(0).bitset) }
    val gestalt = TimeLineChartGestalt(storage, twoEnums)
    gestalt.historyEnumLayerTransformed.layout(paintingContext)

    assertThat(gestalt.crossWireLayerEnumValues.labels().map { it.first }).containsExactly(Double.NaN, 419.0)
  }

  @Test
  fun `each line is painted by the line painter of its data series`() {
    store(twoDecimals) {
      addDecimalValues(start + 1_000.0, 2.0, 7.0)
      addDecimalValues(start + 2_000.0, 4.0, 9.0)
    }
    val gestalt = TimeLineChartGestalt(storage, twoDecimals) { lineValueRanges = MultiProvider.always(ValueRange.linear(0.0, 10.0)) }
    val yOfSecondLine = mutableListOf<Int>()
    val recordingPainter = object : LinePainter {
      override fun begin(gc: CanvasRenderingContext) = Unit
      override fun addCoordinates(gc: CanvasRenderingContext, x: Double, y: Double) {
        yOfSecondLine.add(y.roundToInt())
      }

      override fun paint(gc: CanvasRenderingContext) = Unit
    }

    gestalt.configuration.linePainters = MultiProvider.modulo(NoLinePainter, recordingPainter)
    val creationInfo = gestalt.tilePainter.paint(TileIdentifier(chartSupport.chartId, TileIndex.Origin, Zoom.default), paintingContext, Size(1000.0, 500.0))

    assertThat(creationInfo.isEmpty).isFalse()
    assertThat(yOfSecondLine).containsExactly(150, 50)
  }

  @Test
  fun `other line painters remove the tiles painted before`() {
    val gestalt = TimeLineChartGestalt(storage, twoDecimals)
    val builder = object : MeisterchartBuilder("test", meisterchartFactory = MockChartFactory) {}
    gestalt.configure(builder)
    val configuredChartSupport = builder.createChartSupport(MockCanvas())
    val identifier = TileIdentifier(configuredChartSupport.chartId, TileIndex.Origin, Zoom.default)
    val tile = gestalt.tileProvider.getTile(identifier)
    assertThat(gestalt.tileProvider.getTileFromCache(identifier)).isNotNull().isSameInstanceAs(tile)

    gestalt.configuration.linePainters = MultiProvider.always(NoLinePainter)

    assertThat(gestalt.tileProvider.getTileFromCache(identifier)).isNull()
    configuredChartSupport.dispose()
  }

  private fun store(configuration: HistoryConfiguration, samples: HistoryChunkBuilder.() -> Unit) {
    storage.storeWithoutCache(historyChunk(configuration) { samples() }, SamplingPeriod.EverySecond)
  }

  /**
   * Location and text of every label after a layout
   */
  private fun CrossWireLayer.labels(): List<Pair<Double, String>> {
    layout(paintingContext)
    val provider = configuration.valueLabelsProvider
    return List(provider.size()) { provider.locationAt(it) to provider.labelAt(it, chartSupport.textService, chartSupport.i18nConfiguration) }
  }
}
