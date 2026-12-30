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
import com.meistercharts.history.impl.historyChunk
import it.neckar.open.dispose.Disposable
import it.neckar.open.i18n.TextKey
import it.neckar.open.test.utils.DisableLogging
import it.neckar.open.time.TimerImplementation
import it.neckar.open.time.timerImplementation
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours

/**
 * The first chunk is stored at once and opens a window of one hour, so every later chunk waits until the test ends the window.
 */
@DisableLogging
class HistoryStorageCacheTest {
  private val previousTimer = timerImplementation
  private val timer = ManualTimer()

  private val samplingPeriod = SamplingPeriod.EveryHundredMillis
  private val storage = InMemoryHistoryStorage().also { it.naturalSamplingPeriod = samplingPeriod }
  private val cache = HistoryStorageCache(storage, window = 1.hours)

  private val configuration = historyConfiguration {
    decimalDataSeries(DataSeriesId(1), TextKey.simple("decimal"))
  }

  @BeforeEach
  fun setUp() {
    timerImplementation = timer
  }

  @AfterEach
  fun tearDown() {
    timerImplementation = previousTimer
  }

  @Test
  fun `the first chunk is stored at once, the following ones together at the end of the window`() {
    cache.scheduleForStore(chunk(100, 200), samplingPeriod)
    assertThat(storedTimestamps()).containsExactly(100.0, 200.0)

    cache.scheduleForStore(chunk(300), samplingPeriod)
    cache.scheduleForStore(chunk(400, 500), samplingPeriod)
    assertThat(storedTimestamps()).containsExactly(100.0, 200.0)

    timer.fire()
    assertThat(storedTimestamps()).containsExactly(100.0, 200.0, 300.0, 400.0, 500.0)
    assertThat(cache.scheduledChunk).isNull()
  }

  @Test
  fun `a chunk within the scheduled one keeps the later samples`() {
    openWindow()
    cache.scheduleForStore(chunk(300, 500, 700), samplingPeriod)
    cache.scheduleForStore(chunk(400), samplingPeriod)

    timer.fire()

    assertThat(storedTimestamps()).containsExactly(0.0, 300.0, 400.0, 500.0, 700.0)
  }

  @Test
  fun `a chunk that starts before the scheduled one keeps its earlier samples`() {
    openWindow()
    cache.scheduleForStore(chunk(300, 500), samplingPeriod)
    cache.scheduleForStore(chunk(100, 400, 600), samplingPeriod)

    timer.fire()

    assertThat(storedTimestamps()).containsExactly(0.0, 100.0, 300.0, 400.0, 500.0, 600.0)
  }

  @Test
  fun `a chunk before the scheduled one stores the scheduled one at once`() {
    openWindow()
    cache.scheduleForStore(chunk(500), samplingPeriod)
    cache.scheduleForStore(chunk(300), samplingPeriod)

    assertThat(storedTimestamps()).containsExactly(0.0, 500.0)
    timer.fire()
    assertThat(storedTimestamps()).containsExactly(0.0, 300.0, 500.0)
  }

  @Test
  fun `another sampling period stores the scheduled chunk at once under its own period`() {
    openWindow()
    cache.scheduleForStore(chunk(500), samplingPeriod)
    cache.scheduleForStore(chunk(2000), SamplingPeriod.EverySecond)

    assertThat(storedTimestamps()).containsExactly(0.0, 500.0)
    assertThat(storedTimestamps(SamplingPeriod.EverySecond)).isEmpty()

    timer.fire()
    assertThat(storedTimestamps()).containsExactly(0.0, 500.0)
    assertThat(storedTimestamps(SamplingPeriod.EverySecond)).containsExactly(2000.0)
  }

  @Test
  fun `a scheduled chunk of 600 samples is stored with the next one`() {
    openWindow()
    cache.scheduleForStore(chunk(*IntArray(599) { it + 1 }), samplingPeriod)
    cache.scheduleForStore(chunk(600), samplingPeriod)
    assertThat(storedTimestamps()).hasSize(1)

    cache.scheduleForStore(chunk(601), samplingPeriod)

    assertThat(storedTimestamps()).hasSize(601)
    assertThat(cache.scheduledChunk?.timeStampsCount).isEqualTo(1)
  }

  @Test
  fun `clear discards the scheduled chunk`() {
    openWindow()
    cache.scheduleForStore(chunk(300), samplingPeriod)

    cache.clear()
    timer.fire()

    assertThat(storedTimestamps()).containsExactly(0.0)
  }

  /**
   * Stores one sample, so that every following chunk is scheduled
   */
  private fun openWindow() {
    cache.scheduleForStore(chunk(0), samplingPeriod)
  }

  private fun chunk(vararg timestamps: Int): HistoryChunk = historyChunk(configuration) {
    timestamps.forEach { addDecimalValues(it.toDouble(), it.toDouble()) }
  }

  private fun storedTimestamps(period: SamplingPeriod = samplingPeriod): List<Double> {
    return storage.query(0.0, 10_000.0, period).flatMap { it.chunk.timeStamps.toList() }
  }

  /**
   * Keeps the callback of the window until the test calls it
   */
  private class ManualTimer : TimerImplementation {
    private val pending = mutableListOf<() -> Unit>()

    fun fire() {
      val due = pending.toList()
      pending.clear()
      due.forEach { it() }
    }

    override fun delay(delay: Duration, callback: () -> Unit): Disposable {
      pending += callback
      return Disposable { pending -= callback }
    }

    override fun repeat(delay: Duration, callback: () -> Unit): Disposable = throw UnsupportedOperationException("not used by HistoryStorageCache")
  }
}
