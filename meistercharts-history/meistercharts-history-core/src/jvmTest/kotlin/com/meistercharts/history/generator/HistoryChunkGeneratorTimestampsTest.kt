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
package com.meistercharts.history.generator

import assertk.*
import assertk.assertions.*
import com.meistercharts.history.DecimalDataSeriesCount
import com.meistercharts.history.EnumDataSeriesCount
import com.meistercharts.history.HistoryEnumSet
import com.meistercharts.history.InMemoryHistoryStorage
import com.meistercharts.history.ReferenceEntriesDataMap
import com.meistercharts.history.ReferenceEntryDataSeriesCount
import com.meistercharts.history.SamplingPeriod
import com.meistercharts.history.createDefaultHistoryConfiguration
import com.meistercharts.history.impl.HistoryChunk
import com.meistercharts.time.TimeRange
import it.neckar.open.provider.MultiProvider
import it.neckar.open.test.utils.DisableLogging
import it.neckar.open.test.utils.WithVirtualTime
import org.junit.jupiter.api.Test

/**
 * Proves for which timestamps samples are generated. The values are the subject of [HistoryChunkGeneratorTest].
 */
@DisableLogging
class HistoryChunkGeneratorTimestampsTest {
  @Test
  fun `the first call creates one sample, the next ones continue one sampling period later`() {
    val generator = generator()
    assertThat(generator.lastCreatedTimeStamp).isNull()

    assertThat(generator.next(1000.0).timestamps()).isEqualTo(listOf(1000.0))
    assertThat(generator.next(1350.0).timestamps()).isEqualTo(listOf(1100.0, 1200.0, 1300.0))
    assertThat(generator.next(1399.0)).isNull()
    assertThat(generator.next(1400.0).timestamps()).isEqualTo(listOf(1400.0))
    assertThat(generator.lastCreatedTimeStamp).isEqualTo(1400.0)
  }

  @WithVirtualTime(5000.0)
  @Test
  fun `a generator created with lists of value generators continues from its time of creation`() {
    val generator = generatorWithLists()

    assertThat(generator.lastCreatedTimeStamp).isEqualTo(5000.0)
    assertThat(generator.next(5099.0)).isNull()
    assertThat(generator.next(5200.0).timestamps()).isEqualTo(listOf(5100.0, 5200.0))
  }

  @Test
  fun `samples before 1970 are continued like later ones`() {
    val generator = generator()

    assertThat(generator.next(-1000.0).timestamps()).isEqualTo(listOf(-1000.0))
    assertThat(generator.lastCreatedTimeStamp).isEqualTo(-1000.0)
    assertThat(generator.next(-800.0).timestamps()).isEqualTo(listOf(-900.0, -800.0))
  }

  @Test
  fun `a time range includes its start and excludes its end`() {
    assertThat(generator().forTimeRange(TimeRange(100.0, 300.0)).timestamps()).isEqualTo(listOf(100.0, 200.0))
    assertThat(generator().forTimeRange(TimeRange(100.0, 301.0)).timestamps()).isEqualTo(listOf(100.0, 200.0, 300.0))
    assertThat(generator().forTimeRange(TimeRange(100.0, 100.0))).isNull()
  }

  @Test
  fun `an earlier time range does not move the last timestamp back`() {
    val generator = generator()
    assertThat(generator.forTimeRange(TimeRange(1000.0, 1200.0)).timestamps()).isEqualTo(listOf(1000.0, 1100.0))

    assertThat(generator.forTimeRange(TimeRange(0.0, 200.0)).timestamps()).isEqualTo(listOf(0.0, 100.0))

    assertThat(generator.lastCreatedTimeStamp).isEqualTo(1100.0)
  }

  @WithVirtualTime(5000.0)
  @Test
  fun `a time range before the creation leaves the last timestamp at the time of creation`() {
    val generator = generatorWithLists()

    assertThat(generator.forTimeRange(TimeRange(0.0, 200.0)).timestamps()).isEqualTo(listOf(0.0, 100.0))

    assertThat(generator.lastCreatedTimeStamp).isEqualTo(5000.0)
  }

  @WithVirtualTime(5000.0)
  @Test
  fun `the sample for now has the current time`() {
    assertThat(generator().forNow().timestamps()).isEqualTo(listOf(5000.0))
  }

  @Test
  fun `without a data series there is nothing to generate`() {
    val generator = generator(decimalDataSeriesCount = 0)

    assertThat(generator.next(1000.0)).isNull()
    assertThat(generator.forTimeRange(TimeRange(0.0, 1000.0))).isNull()
    assertThat(generator.forNow()).isNull()
  }

  @Test
  fun `the largest number of samples is created, one more is refused`() {
    val generator = generator()
    assertThat(generator.next(0.0).timestamps()).isEqualTo(listOf(0.0))
    val largestGap = HistoryChunkGenerator.MaxTimestampsCount * SamplingPeriod.EveryHundredMillis.distance

    assertFailure { generator.next(largestGap + 100.0) }.isInstanceOf<IllegalStateException>().messageContains("Too many timestamps to generate - 100001.0")
    assertThat(generator.next(largestGap)?.timeStampsCount).isEqualTo(100_000)
  }

  @Test
  fun `a rest below one sampling period does not count as a sample`() {
    val generator = generator()
    assertThat(generator.next(0.0).timestamps()).isEqualTo(listOf(0.0))
    val largestGap = HistoryChunkGenerator.MaxTimestampsCount * SamplingPeriod.EveryHundredMillis.distance

    assertThat(generator.next(largestGap + 99.0)?.timeStampsCount).isEqualTo(100_000)
    assertThat(generator.lastCreatedTimeStamp).isEqualTo(largestGap)
  }

  @Test
  fun `a number of generators other than the number of data series is refused`() {
    fun create(decimals: Int, enums: Int, referenceEntries: Int) = HistoryChunkGenerator(
      historyStorage = InMemoryHistoryStorage(),
      samplingPeriod = SamplingPeriod.EveryHundredMillis,
      decimalValueGenerators = List(decimals) { DecimalValueGenerator { 1.0 } },
      enumValueGenerators = List(enums) { EnumValueGenerator { _, _ -> HistoryEnumSet.first } },
      referenceEntryGenerators = List(referenceEntries) { ReferenceEntryGenerator.random() },
      historyConfiguration = createDefaultHistoryConfiguration(DecimalDataSeriesCount(1), EnumDataSeriesCount(1), ReferenceEntryDataSeriesCount(1)),
    )

    assertFailure { create(2, 1, 1) }.messageContains("Invalid decimal value generators size. Was 2")
    assertFailure { create(1, 2, 1) }.messageContains("Invalid enum value generators size. Was 2")
    assertFailure { create(1, 1, 2) }.messageContains("Invalid reference entry value generators size. Was 2")
    assertThat(create(1, 1, 1).totalDataSeriesCount).isEqualTo(3)
  }

  private fun generatorWithLists() = HistoryChunkGenerator(
    historyStorage = InMemoryHistoryStorage(),
    samplingPeriod = SamplingPeriod.EveryHundredMillis,
    decimalValueGenerators = listOf(DecimalValueGenerator { 1.0 }),
    enumValueGenerators = emptyList(),
    referenceEntryGenerators = emptyList(),
  )

  /**
   * Uses the primary constructor: the other one sets the last timestamp to the current time
   */
  private fun generator(decimalDataSeriesCount: Int = 1) = HistoryChunkGenerator(
    historyStorage = InMemoryHistoryStorage(),
    samplingPeriod = SamplingPeriod.EveryHundredMillis,
    decimalValueGenerators = MultiProvider.always(DecimalValueGenerator { 1.0 }),
    enumValueGenerators = MultiProvider.always(EnumValueGenerator { _, _ -> HistoryEnumSet.first }),
    referenceEntryGenerators = MultiProvider.always(ReferenceEntryGenerator.random()),
    referenceEntryStatusProvider = { _, _ -> HistoryEnumSet.NoValue },
    referenceEntriesDataMap = ReferenceEntriesDataMap.generated,
    historyConfiguration = createDefaultHistoryConfiguration(DecimalDataSeriesCount(decimalDataSeriesCount), EnumDataSeriesCount(0), ReferenceEntryDataSeriesCount(0)),
  )

  private fun HistoryChunk?.timestamps(): List<Double> {
    checkNotNull(this) { "No chunk has been generated" }
    return timeStamps.toList()
  }
}
