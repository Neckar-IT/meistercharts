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
import com.meistercharts.history.HistoryBucketDescriptor
import com.meistercharts.history.InMemoryHistoryStorage
import com.meistercharts.history.SamplingPeriod
import com.meistercharts.history.historyConfiguration
import com.meistercharts.history.impl.chunk
import com.meistercharts.time.TimeRange
import com.meistercharts.time.TimeRanges
import it.neckar.open.i18n.TextKey
import it.neckar.open.test.utils.DisableLogging
import org.junit.jupiter.api.Test

/**
 * Proves which levels are calculated and which buckets are deleted. The values are the subject of [DownSamplingCalculationsTest].
 */
@DisableLogging
class DownSamplingRecalculationTest {
  private val storage = InMemoryHistoryStorage()
  private val service = storage.downSamplingService
  private val dirtyRanges = DownSamplingDirtyRangesCollector().also { it.observe(storage) }

  @Test
  fun `a run continues with every level whose dirty range spans half a sample`() {
    store(sampleCount = 600)

    service.calculateDownSamplingIfRequired(dirtyRanges)

    assertThat(storedPeriods()).containsOnly(SamplingPeriod.EveryHundredMillis, SamplingPeriod.EverySecond, SamplingPeriod.EveryTenSeconds, SamplingPeriod.EveryMinute)
    assertThat(dirtyPeriods()).containsExactly(SamplingPeriod.EveryTenMinutes)
  }

  @Test
  fun `a dirty range below half a sample waits until it has grown`() {
    store(sampleCount = 5) // 0 to 400 ms
    service.calculateDownSamplingIfRequired(dirtyRanges)
    assertThat(storedPeriods()).containsOnly(SamplingPeriod.EveryHundredMillis)
    assertThat(dirtyPeriods()).containsExactly(SamplingPeriod.EverySecond)

    store(sampleCount = 6) // 0 to 500 ms
    service.calculateDownSamplingIfRequired(dirtyRanges)
    assertThat(storedPeriods()).containsOnly(SamplingPeriod.EveryHundredMillis, SamplingPeriod.EverySecond)
  }

  @Test
  fun `a recalculation of all dirty ranges ignores their span`() {
    store(sampleCount = 1)

    service.recalculateDownSampling(dirtyRanges)

    assertThat(storedPeriods()).containsOnly(*SamplingPeriod.entries.filter { it >= SamplingPeriod.EveryHundredMillis }.toTypedArray())
    assertThat(dirtyPeriods()).isEmpty()
  }

  @Test
  fun `a bucket without children is deleted, whether all of it or a part is dirty`() {
    val descriptor = HistoryBucketDescriptor.forTimestamp(0.0, SamplingPeriod.EverySecond)
    val dirtyParts = mapOf(
      "all" to descriptor.timeRange,
      "part" to TimeRange(1_000.0, 2_000.0),
    )

    val storedAfterwards = dirtyParts.mapValues { (_, dirtyPart) ->
      storage.storeWithoutCache(configuration.chunk(doubleArrayOf(500.0), doubleArrayOf(1.0)), SamplingPeriod.EverySecond)
      check(storage.get(descriptor) != null)

      service.recalculateDownSampling(TimeRanges.of(dirtyPart), descriptor.bucketRange)
      storage.get(descriptor)
    }

    assertThat(storedAfterwards).isEqualTo(mapOf("all" to null, "part" to null))
  }

  @Test
  fun `a job refuses time ranges outside of its bucket`() {
    val descriptor = HistoryBucketDescriptor.forTimestamp(0.0, SamplingPeriod.EverySecond)
    val end = descriptor.end

    fun job(timeRanges: TimeRanges) = DownSamplingJob(descriptor, RefreshPartially(timeRanges))

    assertFailure { job(TimeRanges.empty) }.hasMessage("Time ranges must not be empty")
    assertFailure { job(TimeRanges.of(TimeRange(-1.0, 10.0))) }.messageContains("Invalid start of time range")
    assertFailure { job(TimeRanges.of(TimeRange(10.0, end + 1))) }.messageContains("Invalid end of time range")
    assertThat(job(TimeRanges.of(TimeRange(0.0, end))).descriptor).isEqualTo(descriptor)
  }

  private fun store(sampleCount: Int) {
    val timestamps = DoubleArray(sampleCount) { it * SamplingPeriod.EveryHundredMillis.distance }
    storage.storeWithoutCache(configuration.chunk(timestamps, DoubleArray(sampleCount) { 1.0 }), SamplingPeriod.EveryHundredMillis)
  }

  private fun storedPeriods(): Set<SamplingPeriod> = storage.keys().mapTo(mutableSetOf()) { it.bucketRange.samplingPeriod }

  private fun dirtyPeriods(): List<SamplingPeriod> = SamplingPeriod.entries.filter { dirtyRanges[it] != null }

  private companion object {
    val configuration = historyConfiguration {
      decimalDataSeries(DataSeriesId(1), TextKey.simple("decimal"))
    }
  }
}
