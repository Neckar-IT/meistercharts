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
package com.meistercharts.history

import assertk.*
import assertk.assertions.*
import com.meistercharts.history.impl.HistoryChunk
import com.meistercharts.history.impl.RecordingType
import com.meistercharts.history.impl.historyChunk
import com.meistercharts.time.TimeRange
import it.neckar.open.i18n.TextKey
import org.junit.jupiter.api.Test

class MinMaxValuesTest {
  @Test
  fun testEmpty() {
    val minMaxValues = MinMaxValues.Builder(listOf(DecimalDataSeriesIndex.zero)).build()
    assertThat(minMaxValues.min(DecimalDataSeriesIndex.zero)).isNull()
    assertThat(minMaxValues.max(DecimalDataSeriesIndex.zero)).isNull()
  }

  @Test
  fun `the smallest minimum and the greatest maximum of the measured values win`() {
    val minMaxValues = buildFrom(3.0, -2.0, 7.0, 5.0)

    assertThat(minMaxValues.min(DecimalDataSeriesIndex.zero)).isEqualTo(-2.0)
    assertThat(minMaxValues.max(DecimalDataSeriesIndex.zero)).isEqualTo(7.0)
  }

  @Test
  fun `missing and pending values are skipped`() {
    val minMaxValues = buildFrom(HistoryChunk.NoValue, 3.0, HistoryChunk.Pending)

    assertThat(minMaxValues.min(DecimalDataSeriesIndex.zero)).isEqualTo(3.0)
    assertThat(minMaxValues.max(DecimalDataSeriesIndex.zero)).isEqualTo(3.0)
    assertThat(buildFrom(HistoryChunk.NoValue, HistoryChunk.Pending).max(DecimalDataSeriesIndex.zero)).isNull()
  }

  @Test
  fun `a calculated chunk contributes its recorded minimum and maximum`() {
    val chunk = historyChunk(configuration, RecordingType.Calculated) {
      addDecimalValuesWithMinMax(100.0, doubleArrayOf(5.0, 50.0), doubleArrayOf(1.0, 10.0), doubleArrayOf(9.0, 90.0))
    }

    val minMaxValues = MinMaxValues.Builder(listOf(DecimalDataSeriesIndex.one)).also { it.appendFrom(chunk, TimestampIndex.zero) }.build()

    assertThat(minMaxValues.min(DecimalDataSeriesIndex.one)).isEqualTo(10.0)
    assertThat(minMaxValues.max(DecimalDataSeriesIndex.one)).isEqualTo(90.0)
  }

  @Test
  fun `a query reads only the samples within the time range, both ends inclusive`() {
    val storage = InMemoryHistoryStorage()
    storage.storeWithoutCache(chunk(100.0 to -99.0, 200.0 to 2.0, 300.0 to 3.0, 400.0 to 4.0, 500.0 to 99.0), SamplingPeriod.EveryHundredMillis)

    val minMaxValues = storage.queryMinMax(TimeRange(200.0, 400.0), SamplingPeriod.EveryHundredMillis, listOf(DecimalDataSeriesIndex.zero))

    assertThat(minMaxValues.min(DecimalDataSeriesIndex.zero)).isEqualTo(2.0)
    assertThat(minMaxValues.max(DecimalDataSeriesIndex.zero)).isEqualTo(4.0)
  }

  private val configuration = historyConfiguration {
    decimalDataSeries(DataSeriesId(1), TextKey.simple("first"))
    decimalDataSeries(DataSeriesId(2), TextKey.simple("second"))
  }

  /**
   * The second data series holds a value far outside, which must not leak into the first one
   */
  private fun chunk(vararg samples: Pair<Double, Double>): HistoryChunk = historyChunk(configuration) {
    samples.forEach { (timestamp, value) -> addDecimalValues(timestamp, value, 1000.0) }
  }

  private fun buildFrom(vararg values: Double): MinMaxValues {
    val chunk = chunk(*values.mapIndexed { index, value -> index * 100.0 to value }.toTypedArray())
    val builder = MinMaxValues.Builder(listOf(DecimalDataSeriesIndex.zero))
    values.indices.forEach { builder.appendFrom(chunk, TimestampIndex(it)) }
    return builder.build()
  }
}
