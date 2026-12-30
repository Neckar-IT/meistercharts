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

import com.meistercharts.history.impl.HistoryChunk
import it.neckar.logging.Logger
import it.neckar.logging.LoggerFactory
import it.neckar.open.async.Async
import it.neckar.open.formatting.formatUtc
import it.neckar.open.time.monotonicTimeSource
import it.neckar.open.unit.si.ms
import kotlin.math.max
import kotlin.math.min
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.DurationUnit

/**
 * Caches history store calls.
 *
 * Attention: This class should only be used to schedule many, small changes.
 * This happens for example when a chart is updated in real time ("recording").
 * Do not use this method to add large chunks. Add large chunks directly to the storage.
 */
class HistoryStorageCache(
  /**
   * The history that is cached
   */
  val history: WritableHistoryStorage,

  /**
   * The window for the addition
   */
  val window: Duration = 100.milliseconds,
) {

  private val async = Async().also {
    history.onDispose(it)
  }

  /**
   * The chunk that is scheduled for addition
   */
  var scheduledChunk: HistoryChunk? = null
    private set

  /**
   * The sampling period of the scheduled chunk
   */
  private var samplingPeriodForScheduledChunk: SamplingPeriod? = null

  /**
   * The [monotonicTimeSource] mark of the last insertion of a scheduled chunk, or `null` before the first one
   */
  private var lastInsertion: ComparableTimeMark? = null

  /**
   * Schedules the given [chunk] to be stored into the [history].
   */
  fun scheduleForStore(chunk: HistoryChunk, samplingPeriod: SamplingPeriod) {
    logger.debug("scheduleForStore called with chunk ${chunk.firstTimestamp.formatUtc()} - ${chunk.lastTimestamp.formatUtc()} @ $samplingPeriod with ${chunk.timeStampsCount}")

    scheduledChunk?.let { currentlyScheduled ->
      //Check if it necessary to add the currently scheduled chunk first

      if (currentlyScheduled.firstTimestamp > chunk.lastTimestamp) {
        //adding an old chunk - insert the current chunk immediately
        insertScheduledChunk()
      }

      if (currentlyScheduled.timeStampsCount >= 600) {
        //chunk is full, insert immediately
        insertScheduledChunk()
      }

      if (samplingPeriodForScheduledChunk != samplingPeriod) {
        //sampling period changed, insert immediately
        insertScheduledChunk()
      }
    }

    scheduledChunk = scheduledChunk?.let {
      //Both chunks may start first and end last: samples can arrive out of order
      it.merge(chunk, min(it.firstTimestamp, chunk.firstTimestamp), max(it.lastTimestamp, chunk.lastTimestamp) + 1)
    } ?: chunk
    samplingPeriodForScheduledChunk = samplingPeriod

    @ms val windowMillis = window.toDouble(DurationUnit.MILLISECONDS)

    //Check if we can/should add immediately
    @ms val timeSinceLastInsertion = lastInsertion?.elapsedNow()?.toDouble(DurationUnit.MILLISECONDS) ?: Double.POSITIVE_INFINITY
    if (timeSinceLastInsertion >= windowMillis) {
      //insert immediately - too long since last insertion
      insertScheduledChunk()
      return
    }

    @ms val remainingTime = windowMillis - timeSinceLastInsertion

    async.throttleLast(remainingTime.milliseconds, this) {
      insertScheduledChunk()
    }
  }

  /**
   * Clears the cache and discards all chunks scheduled for storage.
   */
  fun clear() {
    scheduledChunk = null
  }

  /**
   * Inserts the scheduled chunk
   */
  private fun insertScheduledChunk() {
    scheduledChunk?.let {
      val samplingPeriod = samplingPeriodForScheduledChunk
      require(samplingPeriod != null) { "Sampling period must not be null" }

      logger.debug("insertScheduledChunk called with chunk ${it.firstTimestamp.formatUtc()} - ${it.lastTimestamp.formatUtc()} @ $samplingPeriod with ${it.timeStampsCount}")

      history.storeWithoutCache(it, samplingPeriod)
      //Remember the last insertion time
      lastInsertion = monotonicTimeSource.markNow()
    }
    scheduledChunk = null
    samplingPeriodForScheduledChunk = null
  }

  companion object {
    private val logger: Logger = LoggerFactory.getLogger("com.meistercharts.history.HistoryStorageCache")
  }
}
