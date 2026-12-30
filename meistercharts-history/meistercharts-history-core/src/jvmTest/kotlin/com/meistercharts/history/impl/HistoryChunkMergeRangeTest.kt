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
package com.meistercharts.history.impl

import assertk.*
import assertk.assertions.*
import com.meistercharts.history.DataSeriesId
import com.meistercharts.history.DecimalDataSeriesIndex
import com.meistercharts.history.DefaultReferenceEntriesDataMap
import com.meistercharts.history.EnumDataSeriesIndex
import com.meistercharts.history.HistoryEnum
import com.meistercharts.history.ReferenceEntryData
import com.meistercharts.history.ReferenceEntryDataSeriesIndex
import com.meistercharts.history.ReferenceEntryId
import com.meistercharts.history.TimestampIndex
import com.meistercharts.history.downsampling.createDemoEnumConfiguration
import com.meistercharts.history.historyConfiguration
import it.neckar.open.i18n.TextKey
import it.neckar.open.test.utils.DisableLogging
import org.junit.jupiter.api.Test

/**
 * Merges chunks that hold rows outside the requested range.
 *
 * The values of a row derive from its timestamp and its chunk, so a value beside a foreign timestamp is visible.
 */
@DisableLogging
class HistoryChunkMergeRangeTest {
  private val configuration = historyConfiguration {
    decimalDataSeries(DataSeriesId(1), TextKey.simple("decimal"))
    enumDataSeries(DataSeriesId(2), TextKey.simple("enum"), createDemoEnumConfiguration(10))
    referenceEntryDataSeries(DataSeriesId(3), TextKey.simple("reference"), statusEnum = HistoryEnum.Active)
  }

  @Test
  fun `each row keeps its values when the start cuts both chunks`() {
    val merged = chunk(1000, 10, 20, 30, 40).merge(chunk(2000, 15, 25, 35), start = 22.0, end = 100.0)

    assertThat(merged.rows()).containsExactly(row(2000, 25), row(1000, 30), row(2000, 35), row(1000, 40))
  }

  @Test
  fun `the start is inclusive and the end is exclusive`() {
    val merged = chunk(1000, 10, 20, 30, 40).merge(chunk(2000, 15, 25, 35), start = 15.0, end = 30.0)

    assertThat(merged.rows()).containsExactly(row(2000, 15), row(1000, 20), row(2000, 25))
  }

  @Test
  fun `the receiver wins a timestamp that both chunks hold`() {
    val merged = chunk(1000, 10, 20, 30).merge(chunk(2000, 5, 20, 25), start = 20.0, end = 30.0)

    assertThat(merged.rows()).containsExactly(row(1000, 20), row(2000, 25))
  }

  @Test
  fun `a range that only one of two overlapping chunks fills`() {
    assertThat(chunk(1000, 10, 20).merge(chunk(2000, 5, 15), start = 0.0, end = 8.0).rows()).containsExactly(row(2000, 5))
    assertThat(chunk(1000, 5, 15).merge(chunk(2000, 10, 20), start = 0.0, end = 8.0).rows()).containsExactly(row(1000, 5))
  }

  @Test
  fun `a range that only the later of two separate chunks fills`() {
    assertThat(chunk(1000, 10).merge(chunk(2000, 20), start = 15.0, end = 25.0).rows()).containsExactly(row(2000, 20))
    assertThat(chunk(1000, 20).merge(chunk(2000, 10), start = 15.0, end = 25.0).rows()).containsExactly(row(1000, 20))
  }

  @Test
  fun `a range without rows has no result`() {
    assertThat(chunk(1000, 10, 40).merge(chunk(2000, 20, 50), start = 25.0, end = 35.0)).isNull()
    assertThat(chunk(1000).merge(chunk(2000, 20, 50), start = 60.0, end = 70.0)).isNull()
    assertThat(chunk(1000).merge(chunk(2000), start = 0.0, end = 70.0)).isNull()
  }

  @Test
  fun `the data of the reference entries follows the rows of the range`() {
    val merged = chunk(1000, 10, 20, 30).merge(chunk(2000, 15, 25), start = 18.0, end = 100.0)

    val entries = requireNotNull(merged).values.referenceEntriesDataMap as DefaultReferenceEntriesDataMap
    assertThat(entries.entries.map { it.key.id }).containsExactlyInAnyOrder(1020, 1030, 2025)
  }

  /**
   * The timestamp and all values of one row
   */
  private data class Row(val timestamp: Double, val decimal: Double, val enumBitSet: Int, val referenceEntryId: Int, val referenceEntryStatus: Int)

  /**
   * The row [chunk] builds for the same arguments
   */
  private fun row(chunkOffset: Int, timestamp: Int): Row {
    val value = chunkOffset + timestamp
    return Row(timestamp.toDouble(), value.toDouble(), value, value, value)
  }

  private fun chunk(chunkOffset: Int, vararg timestamps: Int): HistoryChunk = historyChunk(configuration) {
    timestamps.forEach {
      val value = chunkOffset + it
      addValues(
        timestamp = it.toDouble(),
        decimalValues = doubleArrayOf(value.toDouble()),
        enumValues = intArrayOf(value),
        referenceEntryIds = intArrayOf(value),
        referenceEntryStatuses = intArrayOf(value),
        entryDataSet = setOf(ReferenceEntryData(ReferenceEntryId(value), TextKey.simple("entry $value"))),
      )
    }
  }

  private fun HistoryChunk?.rows(): List<Row> {
    val chunk = requireNotNull(this)
    return List(chunk.timeStampsCount) {
      val index = TimestampIndex(it)
      Row(
        chunk.timestampCenter(index),
        chunk.getDecimalValue(DecimalDataSeriesIndex.zero, index),
        chunk.getEnumValue(EnumDataSeriesIndex.zero, index).bitset,
        chunk.getReferenceEntryId(ReferenceEntryDataSeriesIndex.zero, index).id,
        chunk.getReferenceEntryStatus(ReferenceEntryDataSeriesIndex.zero, index).bitset,
      )
    }
  }
}
