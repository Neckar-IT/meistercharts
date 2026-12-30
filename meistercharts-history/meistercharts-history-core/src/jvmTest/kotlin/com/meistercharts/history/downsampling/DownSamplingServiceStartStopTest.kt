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
import com.meistercharts.history.HistoryObserver
import com.meistercharts.history.InMemoryHistoryStorage
import com.meistercharts.history.SamplingPeriod
import com.meistercharts.history.historyConfiguration
import com.meistercharts.history.impl.chunk
import it.neckar.open.dispose.Disposable
import it.neckar.open.i18n.TextKey
import it.neckar.open.test.utils.DisableLogging
import it.neckar.open.time.TimerImplementation
import it.neckar.open.time.timerImplementation
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.time.Duration

/**
 * Each case ends the wait of the timer itself.
 */
@DisableLogging
class DownSamplingServiceStartStopTest {
  private val previousTimer = timerImplementation
  private val timer = ManualRepeatTimer()

  private val storage = ObserverCountingStorage()
  private val service = DownSamplingService(storage)

  @BeforeEach
  fun setUp() {
    timerImplementation = timer
  }

  @AfterEach
  fun tearDown() {
    timerImplementation = previousTimer
  }

  @Test
  fun `the timer calculates the down sampling until the schedule is disposed`() {
    val schedule = service.scheduleDownSampling()
    assertThat(service.downSamplingScheduled).isTrue()

    storeOneSecondFrom(0.0)
    assertThat(downSampledBuckets()).isEqualTo(0)
    timer.fire()
    assertThat(downSampledBuckets()).isEqualTo(1)

    schedule.dispose()
    assertThat(service.downSamplingScheduled).isFalse()

    storeOneSecondFrom(TenMinutes)
    timer.fire()
    assertThat(downSampledBuckets()).isEqualTo(1)
  }

  @Test
  fun `a second schedule starts no second timer and does not end the first one`() {
    val _ = service.scheduleDownSampling()

    service.scheduleDownSampling().dispose()

    assertThat(timer.runningCount).isEqualTo(1)
    assertThat(service.downSamplingScheduled).isTrue()
  }

  @Test
  fun `scheduling again after a stop catches up and observes the storage only once`() {
    repeat(3) {
      val _ = service.scheduleDownSampling()
      service.stopDownSampling()
    }
    storeOneSecondFrom(0.0)

    val _ = service.scheduleDownSampling()
    timer.fire()

    assertThat(downSampledBuckets()).isEqualTo(1)
    assertThat(storage.observerCount).isEqualTo(1)
  }

  @Test
  fun `a disposed service has no timer and refuses a schedule`() {
    val _ = service.scheduleDownSampling()

    service.dispose()

    assertThat(service.downSamplingScheduled).isFalse()
    assertThat(timer.runningCount).isEqualTo(0)
    assertFailure { service.scheduleDownSampling() }.isInstanceOf<IllegalStateException>().hasMessage("Already disposed")
    assertThat(timer.runningCount).isEqualTo(0)
  }

  @Test
  fun `disposing the storage ends the timer it started`() {
    storage.scheduleDownSampling()
    assertThat(timer.runningCount).isEqualTo(1)

    storage.dispose()

    assertThat(timer.runningCount).isEqualTo(0)
  }

  private fun storeOneSecondFrom(start: Double) {
    val timestamps = DoubleArray(10) { start + it * SamplingPeriod.EveryHundredMillis.distance }
    storage.storeWithoutCache(configuration.chunk(timestamps, DoubleArray(10) { 1.0 }), SamplingPeriod.EveryHundredMillis)
  }

  private fun downSampledBuckets(): Int {
    return storage.keys().count { it.bucketRange.samplingPeriod == SamplingPeriod.EverySecond }
  }

  private companion object {
    /**
     * The duration of a bucket with one sample per second
     */
    const val TenMinutes: Double = 600_000.0

    val configuration = historyConfiguration {
      decimalDataSeries(DataSeriesId(1), TextKey.simple("decimal"))
    }
  }

  private class ObserverCountingStorage : InMemoryHistoryStorage() {
    var observerCount: Int = 0
      private set

    override fun observe(observer: HistoryObserver) {
      observerCount++
      super.observe(observer)
    }
  }

  private class ManualRepeatTimer : TimerImplementation {
    private val running = mutableListOf<() -> Unit>()

    val runningCount: Int
      get() = running.size

    fun fire() {
      running.toList().forEach { it() }
    }

    override fun delay(delay: Duration, callback: () -> Unit): Disposable = throw UnsupportedOperationException("not used by DownSamplingService")

    override fun repeat(delay: Duration, callback: () -> Unit): Disposable {
      running += callback
      return Disposable { running -= callback }
    }
  }
}
