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
package com.meistercharts.api.line

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import assertk.assertions.isSameInstanceAs
import com.meistercharts.algorithms.layers.linechart.Dashes
import com.meistercharts.algorithms.painter.DirectLinePainter
import com.meistercharts.color.Color
import com.meistercharts.history.DecimalDataSeriesIndex
import com.meistercharts.history.EnumDataSeriesIndex
import com.meistercharts.history.HistoryConfiguration
import com.meistercharts.history.HistoryEnumSet
import com.meistercharts.history.TimestampIndex
import com.meistercharts.painter.NoLinePainter
import kotlin.test.Test

/**
 * The styles are plain objects as a JavaScript caller passes them: an enum value is its name.
 */
class TimeLineChartConverterTest {
  @Test
  fun everyLineTypeHasItsDashes() {
    val lineStyles = js(
      """([
        { lineStyle: { type: 'Continuous' } },
        { lineStyle: { type: 'Dotted' } },
        { lineStyle: { type: 'SmallDashes' } },
        { lineStyle: { type: 'LargeDashes' } }
      ])"""
    ).unsafeCast<Array<TimeLineChartLineStyle>>()

    val provider = TimeLineChartConverter.toLineStyles(lineStyles)

    assertThat(lineStyles.indices.map { provider.valueAt(it).dashes }).containsExactly(null, Dashes.Dotted, Dashes.SmallDashes, Dashes.LargeDashes)
  }

  @Test
  fun theLineStylesRepeatForFurtherDataSeries() {
    val lineStyles = js("([{ lineStyle: { color: '#ff0000', width: 3 } }, { lineStyle: { color: '#00ff00' } }])").unsafeCast<Array<TimeLineChartLineStyle>>()

    val third = TimeLineChartConverter.toLineStyles(lineStyles).valueAt(2)

    assertThat(third.color()).isEqualTo(Color.unparsed("#ff0000"))
    assertThat(third.lineWidth).isEqualTo(3.0)
  }

  @Test
  fun onlyTheLineTypeNoneLeavesThePointsUnconnected() {
    val lineStyles = js("([{ lineStyle: { type: 'None' } }, { lineStyle: { type: 'Dotted' } }, { lineStyle: {} }, {}])").unsafeCast<Array<TimeLineChartLineStyle>>()

    val provider = TimeLineChartConverter.toLinePainters(lineStyles)

    assertThat(lineStyles.indices.map { provider.valueAt(it)::class }).containsExactly(NoLinePainter::class, DirectLinePainter::class, DirectLinePainter::class, DirectLinePainter::class)
    assertThat(provider.valueAt(4)).isSameInstanceAs(NoLinePainter)
  }

  @Test
  fun withoutALineStyleThePointsAreConnected() {
    assertThat(TimeLineChartConverter.toLinePainters(emptyArray()).valueAt(0)::class).isEqualTo(DirectLinePainter::class)
  }

  @Test
  fun samplesAreStoredInTheOrderOfTheirTimestamps() {
    val samples = js(
      """([
        { timestamp: 2000, decimalValues: [2.5], decimalMinValues: [2.0], decimalMaxValues: [3.0], enumValues: [4] },
        { timestamp: 1000, decimalValues: [1.5], enumValues: [1] }
      ])"""
    ).unsafeCast<Array<Sample>>()

    val chunk = checkNotNull(TimeLineChartConverter.toHistoryChunk(samples, historyConfiguration()))

    val indices = listOf(TimestampIndex(0), TimestampIndex(1))
    assertThat(indices.map { chunk.timestampCenter(it) }).containsExactly(1000.0, 2000.0)
    assertThat(indices.map { chunk.getDecimalValue(DecimalDataSeriesIndex.zero, it) }).containsExactly(1.5, 2.5)
    assertThat(indices.map { chunk.getEnumValue(EnumDataSeriesIndex.zero, it) }).containsExactly(HistoryEnumSet.forEnumValue(1), HistoryEnumSet.forEnumValue(4))
  }

  @Test
  fun noSamplesGiveNoChunk() {
    assertThat(TimeLineChartConverter.toHistoryChunk(emptyArray<Sample>(), historyConfiguration())).isNull()
  }

  private fun historyConfiguration(): HistoryConfiguration {
    val decimalDataSeries = js("([{ id: 1, name: 'Power' }])").unsafeCast<Array<DecimalDataSeries>>()
    val enumDataSeries = js(
      """([{ id: 2, name: 'State', enumConfiguration: {
        description: 'State',
        values: Array.from({ length: 16 }, function (_, index) { return { ordinal: index, label: 'State ' + index } })
      } }])"""
    ).unsafeCast<Array<EnumDataSeries>>()
    return TimeLineChartConverter.toHistoryConfiguration(decimalDataSeries, enumDataSeries)
  }
}
