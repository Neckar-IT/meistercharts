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
package com.meistercharts.charts

import assertk.assertThat
import assertk.assertions.containsOnly
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import assertk.assertions.isSameInstanceAs
import com.meistercharts.Meistercharts
import com.meistercharts.algorithms.layers.PaintingPropertyKey
import com.meistercharts.canvas.ChartSupport
import com.meistercharts.canvas.MockCanvas
import com.meistercharts.canvas.mock.MockChartFactory
import com.meistercharts.canvas.paintingProperties
import com.meistercharts.charts.timeline.TimeLineChartGestalt
import com.meistercharts.history.DataSeriesId
import com.meistercharts.history.DecimalDataSeriesIndex
import com.meistercharts.history.InMemoryHistoryStorage
import com.meistercharts.history.SamplingPeriod
import com.meistercharts.history.historyConfiguration
import com.meistercharts.history.impl.historyChunk
import com.meistercharts.model.Zoom
import com.meistercharts.range.ValueRange
import com.meistercharts.time.TimeRange
import it.neckar.geometry.Size
import it.neckar.open.dispose.Disposable
import it.neckar.open.i18n.TextKey
import it.neckar.open.provider.MultiProvider
import it.neckar.datetime.minimal.TimeConstants
import it.neckar.open.time.TimerImplementation
import it.neckar.open.time.timerImplementation
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.time.Duration

/**
 * The window shows one minute of the history from [start] on; the minute after it lies to the right of the window.
 */
class AutoScaleSupportTest {
  private val previousTimer = timerImplementation
  private val previousFactory = Meistercharts.meisterchartFactory
  private val timer = ManualTimer()

  private val start = TimeConstants.ReferenceTimestamp
  private val first = DecimalDataSeriesIndex(0)
  private val second = DecimalDataSeriesIndex(1)
  private val defaultRange = ValueRange.linear(-7.0, 7.0)

  private val historyConfiguration = historyConfiguration {
    decimalDataSeries(DataSeriesId(1), TextKey.simple("first"))
    decimalDataSeries(DataSeriesId(2), TextKey.simple("second"))
  }
  private val storage = InMemoryHistoryStorage()
  private val gestalt by lazy { TimeLineChartGestalt(storage, historyConfiguration) }
  private val canvas = MockCanvas()
  private val chartSupport = ChartSupport(canvas)
  private val autoScaleSupport by lazy { AutoScaleSupport(gestalt, MultiProvider.always(defaultRange)) }

  @BeforeEach
  fun setUp() {
    timerImplementation = timer
    Meistercharts.meisterchartFactory = MockChartFactory
    canvas.size = Size(1000.0, 500.0)
    chartSupport.rootChartState.contentAreaSize = Size(1000.0, 500.0)
  }

  @AfterEach
  fun tearDown() {
    chartSupport.dispose()
    timerImplementation = previousTimer
    Meistercharts.meisterchartFactory = previousFactory
  }

  @Test
  fun `the bounds are widened to the next round values`() {
    assertThat(autoScaleSupport.createWidenedValueRange(3.0, 7.0)).isEqualTo(ValueRange.linear(2.0, 8.0))
    assertThat(autoScaleSupport.createWidenedValueRange(23.0, 480.0)).isEqualTo(ValueRange.linear(20.0, 500.0))
    assertThat(autoScaleSupport.createWidenedValueRange(20.0, 50.0)).isEqualTo(ValueRange.linear(20.0, 50.0))
  }

  @Test
  fun `a bound of zero or below keeps both values as they are`() {
    assertThat(autoScaleSupport.createWidenedValueRange(-3.0, 7.0)).isEqualTo(ValueRange.linear(-3.0, 7.0))
    assertThat(autoScaleSupport.createWidenedValueRange(0.0, 7.0)).isEqualTo(ValueRange.linear(0.0, 7.0))
    assertThat(autoScaleSupport.createWidenedValueRange(-9.0, -3.0)).isEqualTo(ValueRange.linear(-9.0, -3.0))
  }

  @Test
  fun `a range without an extent has no widened range`() {
    assertThat(autoScaleSupport.createWidenedValueRange(5.0, 5.0)).isNull()
  }

  @Test
  fun `only a data series with two different values in the time range gets a value range`() {
    store(1_000.0 to listOf(3.0, -5.0), 2_000.0 to listOf(7.0, -5.0), 90_000.0 to listOf(700.0, 9.0))

    val ranges = autoScaleSupport.createUpdatedValueRanges(TimeRange(start, start + 60_000.0), SamplingPeriod.EverySecond, listOf(first, second))

    assertThat(ranges).containsOnly(first to ValueRange.linear(2.0, 8.0))
  }

  @Test
  fun `the visible values set the range, a data series without a range of its own gets the default`() {
    store(1_000.0 to listOf(3.0, 5.0), 2_000.0 to listOf(7.0, 5.0))
    layout()

    autoScaleSupport.recalculateAutoScale(chartSupport, listOf(first, second))

    assertThat(rangeOf(first)).isEqualTo(ValueRange.linear(2.0, 8.0))
    assertThat(rangeOf(second)).isEqualTo(defaultRange)
  }

  @Test
  fun `the provider stays in place while no range changes`() {
    store(1_000.0 to listOf(3.0, 5.0), 2_000.0 to listOf(7.0, 5.0))
    layout()
    autoScaleSupport.recalculateAutoScale(chartSupport, listOf(first))
    val provider = gestalt.configuration.lineValueRanges

    autoScaleSupport.recalculateAutoScale(chartSupport, listOf(first))

    assertThat(gestalt.configuration.lineValueRanges).isSameInstanceAs(provider)
  }

  @Test
  fun `a history stored before the start is scaled at the first check`() {
    store(1_000.0 to listOf(3.0, 5.0), 2_000.0 to listOf(7.0, 5.0))
    layout()
    autoScaleSupport.repeatAutoScaleRecalculation(chartSupport, listOf(first))

    timer.fire()

    assertThat(rangeOf(first)).isEqualTo(ValueRange.linear(2.0, 8.0))
  }

  @Test
  fun `a check before the first layout is made up for after it`() {
    autoScaleSupport.repeatAutoScaleRecalculation(chartSupport, listOf(first))
    store(1_000.0 to listOf(3.0, 5.0), 2_000.0 to listOf(7.0, 5.0))
    timer.fire()

    layout()
    timer.fire()

    assertThat(rangeOf(first)).isEqualTo(ValueRange.linear(2.0, 8.0))
  }

  @Test
  fun `stored values are scaled at the next check`() {
    layout()
    autoScaleSupport.repeatAutoScaleRecalculation(chartSupport, listOf(first))
    timer.fire()

    store(1_000.0 to listOf(3.0, 5.0), 2_000.0 to listOf(7.0, 5.0))
    timer.fire()

    assertThat(rangeOf(first)).isEqualTo(ValueRange.linear(2.0, 8.0))
  }

  @Test
  fun `moving the window scales to the values that became visible`() {
    store(1_000.0 to listOf(3.0, 5.0), 2_000.0 to listOf(7.0, 5.0), 61_000.0 to listOf(30.0, 5.0), 62_000.0 to listOf(70.0, 5.0))
    layout()
    autoScaleSupport.repeatAutoScaleRecalculation(chartSupport, listOf(first))
    timer.fire()

    chartSupport.rootChartState.windowTranslationX = -1000.0
    timer.fire()

    assertThat(rangeOf(first)).isEqualTo(ValueRange.linear(20.0, 80.0))
  }

  @Test
  fun `a longer content area scales to the values that became visible`() {
    store(1_000.0 to listOf(3.0, 5.0), 2_000.0 to listOf(7.0, 5.0), 62_000.0 to listOf(70.0, 5.0))
    layout()
    autoScaleSupport.repeatAutoScaleRecalculation(chartSupport, listOf(first))
    timer.fire()

    gestalt.configuration.contentAreaDuration = 120_000.0
    timer.fire()

    assertThat(rangeOf(first)).isEqualTo(ValueRange.linear(2.0, 80.0))
  }

  @Test
  fun `a check between a zoom and its layout is repeated with the new sampling period`() {
    store(1_000.0 to listOf(3.0, 5.0), 2_000.0 to listOf(7.0, 5.0))
    store(0.0 to listOf(30.0, 5.0), 10_000.0 to listOf(70.0, 5.0), samplingPeriod = SamplingPeriod.EveryTenSeconds)
    layout()
    autoScaleSupport.repeatAutoScaleRecalculation(chartSupport, listOf(first))
    timer.fire()

    chartSupport.rootChartState.zoom = Zoom(0.5, 1.0)
    timer.fire()
    assertThat(rangeOf(first)).isEqualTo(ValueRange.linear(2.0, 8.0))

    layout(SamplingPeriod.EveryTenSeconds)
    timer.fire()
    assertThat(rangeOf(first)).isEqualTo(ValueRange.linear(20.0, 80.0))
  }

  @Test
  fun `zooming and resizing scale to the values that became visible`() {
    store(1_000.0 to listOf(3.0, 5.0), 2_000.0 to listOf(7.0, 5.0), 62_000.0 to listOf(70.0, 5.0), 122_000.0 to listOf(700.0, 5.0))
    layout()
    autoScaleSupport.repeatAutoScaleRecalculation(chartSupport, listOf(first))
    timer.fire()

    chartSupport.rootChartState.zoom = Zoom(0.5, 1.0)
    timer.fire()
    assertThat(rangeOf(first)).isEqualTo(ValueRange.linear(2.0, 80.0))

    chartSupport.rootChartState.windowSize = Size(1500.0, 500.0)
    timer.fire()
    assertThat(rangeOf(first)).isEqualTo(ValueRange.linear(2.0, 800.0))
  }

  private fun rangeOf(index: DecimalDataSeriesIndex): ValueRange = gestalt.configuration.lineValueRanges.valueAt(index.value)

  /**
   * Replaces the values of the last paint by the sampling period, as the layout of the chart does
   */
  private fun layout(samplingPeriod: SamplingPeriod = SamplingPeriod.EverySecond) {
    chartSupport.paintingProperties.clear()
    chartSupport.paintingProperties.store(PaintingPropertyKey.SamplingPeriod, samplingPeriod)
  }

  /**
   * Stores samples: milliseconds after [start] to one value for each data series
   */
  private fun store(vararg samples: Pair<Double, List<Double>>, samplingPeriod: SamplingPeriod = SamplingPeriod.EverySecond) {
    val chunk = historyChunk(historyConfiguration) {
      samples.forEach { (offset, values) -> addDecimalValues(start + offset, *values.toDoubleArray()) }
    }
    storage.storeWithoutCache(chunk, samplingPeriod)
  }

  /**
   * Runs the repeated callbacks only on [fire]
   */
  private class ManualTimer : TimerImplementation {
    private val callbacks = mutableListOf<() -> Unit>()

    override fun delay(delay: Duration, callback: () -> Unit): Disposable = error("no delay expected")

    override fun repeat(delay: Duration, callback: () -> Unit): Disposable {
      callbacks.add(callback)
      return Disposable { callbacks.remove(callback) }
    }

    fun fire() {
      callbacks.toList().forEach { it() }
    }
  }
}
