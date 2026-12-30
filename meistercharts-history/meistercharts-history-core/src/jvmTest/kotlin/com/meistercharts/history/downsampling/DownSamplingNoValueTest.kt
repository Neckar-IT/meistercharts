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
package com.meistercharts.history.downsampling

import assertk.*
import assertk.assertions.*
import com.meistercharts.history.DataSeriesId
import com.meistercharts.history.EnumDataSeriesIndex
import com.meistercharts.history.HistoryBucket
import com.meistercharts.history.HistoryBucketDescriptor
import com.meistercharts.history.HistoryBucketRange
import com.meistercharts.history.HistoryEnumOrdinal
import com.meistercharts.history.HistoryEnumSet
import com.meistercharts.history.ReferenceEntryDataSeriesIndex
import com.meistercharts.history.ReferenceEntryDifferentIdsCount
import com.meistercharts.history.TimestampIndex
import com.meistercharts.history.historyConfiguration
import com.meistercharts.history.impl.chunk
import it.neckar.open.i18n.TextKey
import it.neckar.open.test.utils.DisableLogging
import org.junit.jupiter.api.Test

/**
 * Two successive down sampling levels: 10 ms -> 100 ms -> 1 s
 */
@DisableLogging
class DownSamplingNoValueTest {
  private val measured = HistoryBucketDescriptor.forTimestamp(0.0, HistoryBucketRange.FiveSeconds)
  private val firstLevel = measured.parent() ?: error("No parent of $measured")
  private val secondLevel = firstLevel.parent() ?: error("No parent of $firstLevel")

  @Test
  fun `a slot with only NoValue stays NoValue on every level, a slot without a sample is pending`() {
    val configuration = historyConfiguration {
      enumDataSeries(DataSeriesId(1), TextKey.simple("State"), createDemoEnumConfiguration())
    }

    //samples in the first two seconds, nothing after them
    val chunk = configuration.chunk {
      addEnumValues(0.0, 0b10)
      addEnumValues(1_000.0, HistoryEnumSet.NoValueAsInt)
    }

    val first = firstLevel.calculateDownSampled(listOf(HistoryBucket(measured, chunk)))
    val second = secondLevel.calculateDownSampled(listOf(first))

    val states = List(3) { second.chunk.getEnumValue(EnumDataSeriesIndex.zero, TimestampIndex(it)) }
    assertThat(states).isEqualTo(listOf(HistoryEnumSet(0b10), HistoryEnumSet.NoValue, HistoryEnumSet.Pending))

    val mostTime = List(3) { second.chunk.getEnumOrdinalMostTime(EnumDataSeriesIndex.zero, TimestampIndex(it)) }
    assertThat(mostTime).isEqualTo(listOf(HistoryEnumOrdinal(1), HistoryEnumOrdinal.NoValue, HistoryEnumOrdinal.Pending))

    assertThat(List(3) { second.chunk.isPending(TimestampIndex(it)) }).isEqualTo(listOf(false, false, true))
  }

  @Test
  fun `one unchanged reference entry counts as one ID in every slot of every level`() {
    val configuration = historyConfiguration {
      referenceEntryDataSeries(DataSeriesId(1), TextKey.simple("Order"), createDemoEnumConfiguration())
    }

    val chunk = configuration.chunk {
      addReferenceEntryValues(0.0, 17)
      addReferenceEntryValues(1_000.0, 17)
      addReferenceEntryValues(2_000.0, 17)
    }

    val first = firstLevel.calculateDownSampled(listOf(HistoryBucket(measured, chunk)))
    val second = secondLevel.calculateDownSampled(listOf(first))

    val counts = List(3) { second.chunk.getReferenceEntryIdsCount(ReferenceEntryDataSeriesIndex.zero, TimestampIndex(it)) }
    assertThat(counts).isEqualTo(List(3) { ReferenceEntryDifferentIdsCount.one })
  }
}
