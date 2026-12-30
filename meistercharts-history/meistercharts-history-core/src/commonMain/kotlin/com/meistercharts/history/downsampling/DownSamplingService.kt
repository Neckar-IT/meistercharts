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

import com.meistercharts.history.HistoryBucket
import com.meistercharts.history.HistoryBucketDescriptor
import com.meistercharts.history.HistoryBucketRange
import com.meistercharts.history.HistoryUpdateInfo
import com.meistercharts.history.ObservableHistoryStorage
import com.meistercharts.history.SamplingPeriod
import com.meistercharts.history.WritableHistoryStorage
import com.meistercharts.time.TimeRange
import com.meistercharts.time.TimeRanges
import it.neckar.logging.Logger
import it.neckar.logging.LoggerFactory
import it.neckar.logging.debug
import it.neckar.open.annotations.Allocates
import it.neckar.open.annotations.AllocationCost
import it.neckar.open.collections.fastForEach
import it.neckar.open.collections.fastMap
import it.neckar.open.dispose.Disposable
import it.neckar.open.dispose.DisposeSupport
import it.neckar.open.unit.other.Sorted
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * Updates the down sampling.
 *
 * One [DownSamplingService] must only be used for exactly one [historyStorage]
 */
open class DownSamplingService<HistoryStorageType>(val historyStorage: HistoryStorageType) : Disposable where HistoryStorageType : WritableHistoryStorage, HistoryStorageType : ObservableHistoryStorage {
  private val disposeSupport: DisposeSupport = DisposeSupport().also {
    it.onDispose { stopDownSampling() }
  }

  override fun dispose() {
    disposeSupport.dispose()
  }

  /**
   * Recalculates the down sampling for a sampling periods
   */
  fun recalculateDownSampling(dirtyRangesCollector: DownSamplingDirtyRangesCollector) {
    SamplingPeriod.entries.fastForEach {
      val dirtyTimeRanges = dirtyRangesCollector.remove(it) ?: return@fastForEach
      recalculateDownSampling(dirtyTimeRanges, it.toHistoryBucketRange())
    }
  }

  /**
   * Recalculates the down sampling for that specific sampling period
   */
  fun recalculateDownSampling(timeRanges: TimeRanges, historyBucketRange: HistoryBucketRange) {
    if (timeRanges.isEmpty()) {
      return
    }

    val jobs = createJobs(timeRanges, historyBucketRange)

    jobs.fastForEach { job ->
      logger.debug { "Running Job $job" }

      val historyUpdateInfo: HistoryUpdateInfo
      val newHistoryBucket: HistoryBucket

      when (job.refreshRange) {
        RefreshCompletely -> {
          //All descriptors for the children
          val childDescriptors = job.descriptor.children()
          val childBuckets = historyStorage.get(childDescriptors)

          if (childBuckets.isEmpty()) {
            //No child buckets have been found
            historyStorage.delete(job.descriptor)
            return@fastForEach
          }

          newHistoryBucket = job.descriptor.calculateDownSampled(childBuckets)
          val samplingPeriod = newHistoryBucket.descriptor.bucketRange.samplingPeriod

          historyUpdateInfo = HistoryUpdateInfo.fromChunk(newHistoryBucket.chunk, samplingPeriod)
        }

        is RefreshPartially -> {
          @Suppress("UNUSED_VARIABLE")
          val original = historyStorage.get(job.descriptor)

          //TODO FIX ME! Use optimized calculation!
          val childDescriptors = job.descriptor.children()
          val childBuckets = historyStorage.get(childDescriptors)
          if (childBuckets.isEmpty()) {
            //No child buckets have been found
            historyStorage.delete(job.descriptor)
            return@fastForEach
          }

          newHistoryBucket = job.descriptor.calculateDownSampled(childBuckets)

          val samplingPeriod = newHistoryBucket.descriptor.bucketRange.samplingPeriod
          historyUpdateInfo = HistoryUpdateInfo(samplingPeriod, job.refreshRange.timeRanges)
        }
      }

      historyStorage.storeWithoutCache(newHistoryBucket, historyUpdateInfo)
    }
  }

  /**
   * Creates down sampling jobs for the given time ranges and bucket range
   */
  @Allocates(AllocationCost.Linear)
  fun createJobs(dirtyRanges: TimeRanges, historyBucketRange: HistoryBucketRange): @Sorted List<DownSamplingJob> {
    logger.debug { "Creating jobs for dirtyRanges: $dirtyRanges" }

    return dirtyRanges.flatMap { timeRange ->
      //Compute the descriptors that overlap the time range.
      //Bulk-adding samples that don't match the natural sampling period can exceed MaxSupportedDescriptorsCount,
      //so pass 10000 to cover the whole dirty range; still a rough limit, but enough for most scenarios.
      val descriptorsToRecalculate = HistoryBucketDescriptor.forRange(timeRange.start, timeRange.end, historyBucketRange, true, 10000)
      DownSamplingJob.create(descriptorsToRecalculate, timeRange)
    }
      .toSet()
      .sortedBy {
        it.descriptor.start
      }.also {
        logger.debug {
          "Created ${it.size} jobs"
        }
      }
  }

  /**
   * Collects the down sampling dirty ranges.
   * Is added as observer to the history storage in [scheduleDownSampling]
   */
  val dirtyRangesCollector: DownSamplingDirtyRangesCollector = DownSamplingDirtyRangesCollector()

  /**
   * Set to true if down sampling has been scheduled
   */
  val downSamplingScheduled: Boolean
    get() {
      return scheduleDisposable != null
    }

  private var scheduleDisposable: Disposable? = null

  /**
   * True once [dirtyRangesCollector] observes [historyStorage].
   * A history storage never lets go of an observer, so a second registration would record every update twice.
   */
  private var observingHistoryStorage: Boolean = false

  /**
   * Schedules the down sampling.
   * Does nothing if down sampling has already been scheduled.
   *
   * The updates of [historyStorage] are recorded from the first call on, also while down sampling is stopped:
   * scheduling it again catches up on them.
   */
  fun scheduleDownSampling(
    /**
     * The duration between two down sampling calculations.
     * Down sampling is only calculated if necessary
     */
    downSamplingDelay: Duration = 500.milliseconds,
  ): Disposable {
    if (downSamplingScheduled) {
      //Already running, just exit
      return Disposable.noop
    }

    check(!disposeSupport.disposed) { "Already disposed" }

    if (!observingHistoryStorage) {
      observingHistoryStorage = true
      dirtyRangesCollector.observe(historyStorage)
    }

    scheduleDisposable = it.neckar.open.time.repeat(downSamplingDelay) {
      //Check for each sampling period if there is work to do
      calculateDownSamplingIfRequired(dirtyRangesCollector)
    }

    return Disposable { stopDownSampling() }
  }

  /**
   * Stops down sampling.
   * Does not throw an exception if down sampling has not yet been scheduled
   */
  fun stopDownSampling() {
    scheduleDisposable?.dispose()
    scheduleDisposable = null
  }

  /**
   * Calculates down sampling for all levels where down sampling is required.
   *
   * This method is called by the timer after [scheduleDownSampling] has been called.
   */
  open fun calculateDownSamplingIfRequired(
    downSamplingDirtyRangesCollector: DownSamplingDirtyRangesCollector = dirtyRangesCollector,
  ) {
    SamplingPeriod.entries.fastForEach { samplingPeriod ->
      val dirtyTimeRanges = downSamplingDirtyRangesCollector[samplingPeriod] ?: return@fastForEach

      if (isDownSamplingRequired(dirtyTimeRanges, samplingPeriod)) {
        val dirtyRanges = downSamplingDirtyRangesCollector.remove(samplingPeriod) ?: return@fastForEach
        this.recalculateDownSampling(dirtyRanges, samplingPeriod.toHistoryBucketRange())
      }
    }
  }

  /**
   * Returns true if down sampling is required for the given sampling period
   */
  private fun isDownSamplingRequired(dirtyTimeRanges: TimeRanges, samplingPeriod: SamplingPeriod): Boolean {
    return dirtyTimeRanges.span >= samplingPeriod.distance / 2.0
  }

  companion object {
    private val logger: Logger = LoggerFactory.getLogger("com.meistercharts.history.downsampling.DownSamplingService")
  }
}

/**
 * A down sampling job - consists of a descriptor that has to be recalculated and
 * the time ranges that have changed.
 */
data class DownSamplingJob(
  val descriptor: HistoryBucketDescriptor,

  /**
   * What parts of the descriptor need to be refreshed
   */
  val refreshRange: RefreshRange,
) {

  init {
    if (refreshRange is RefreshPartially) {
      require(!refreshRange.timeRanges.isEmpty()) {
        "Time ranges must not be empty"
      }

      //Ensure the time ranges only span
      refreshRange.timeRanges.fastForEach {
        require(descriptor.contains(it.start)) {
          "Invalid start of time range: $it for descriptor $descriptor"
        }
        require(descriptor.end >= it.end) {
          "Invalid end of time range: $it for descriptor $descriptor"
        }
      }
    }
  }

  companion object {
    /**
     * Creates down sampling jobs for the given descriptors and time range
     */
    @Allocates(AllocationCost.Linear)
    fun create(forRange: List<HistoryBucketDescriptor>, timeRange: TimeRange): List<DownSamplingJob> {
      return forRange.fastMap {
        val refreshRange: RefreshRange =
          if (timeRange.contains(it.start, it.end)) {
            //Refresh the complete descriptor
            RefreshCompletely
          } else {
            RefreshPartially(TimeRanges.of(timeRange.fitWithin(it.start, it.end)))
          }

        DownSamplingJob(it, refreshRange)
      }
    }
  }
}


/**
 * Describes the range that has to be updated
 */
sealed class RefreshRange

/**
 * The complete descriptor has to be recalculated.
 */
data object RefreshCompletely : RefreshRange()

/**
 * Only parts of the descriptor need to be refreshed
 */
data class RefreshPartially(
  /**
   * The time ranges that should be recalculated.
   */
  val timeRanges: TimeRanges,
) : RefreshRange()
