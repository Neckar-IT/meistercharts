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
package com.meistercharts.canvas

import it.neckar.open.annotations.Allocates
import it.neckar.open.annotations.AllocationCost
import it.neckar.open.annotations.HotPath
import it.neckar.open.kotlin.lang.orNanIfNull
import it.neckar.open.unit.other.fps
import it.neckar.open.unit.si.ms

/**
 * Contains statistics about the paints
 */
class PaintStatisticsSupport(
  /**
   * The maximum amount of stored repaint stats
   */
  val maxStatsSize: Int = 100
) {
  private val _paintingStatsList: MutableList<PaintingStats> = mutableListOf()

  /**
   * The average duration of the painted frames
   */
  @Allocates(AllocationCost.Linear)
  @ms
  val averageDuration: Double
    get() {
      return _paintingStatsList.asSequence()
        .map {
          it.layerPaintDurations.total
        }
        .average()
    }

  @Allocates(AllocationCost.Linear)
  @ms
  val maxDuration: Double
    get() {
      return _paintingStatsList.asSequence()
        .map {
          it.layerPaintDurations.total
        }
        .maxOrNull().orNanIfNull()
    }

  @Allocates(AllocationCost.Linear)
  @ms
  val minDuration: Double
    get() {
      return _paintingStatsList.asSequence()
        .map {
          it.layerPaintDurations.total
        }
        .minOrNull().orNanIfNull()
    }

  /**
   * The (calculated) FPS that (could) been painted.
   */
  @fps
  val fps: Double
    get() {
      return 1000.0 / averageDuration
    }

  @fps
  val minFps: Double
    get() {
      return 1000.0 / maxDuration
    }

  @fps
  val maxFps: Double
    get() {
      return 1000.0 / minDuration
    }

  /**
   * Calculates the *real* FPS that have been painted - over the last 100 repaints.
   * This value does *not* take paints into account that have been skipped, since the canvas has not been marked as dirty.
   */
  @fps
  val paintedFPS: Double
    get() {
      val first = _paintingStatsList.firstOrNull()
      val last = _paintingStatsList.lastOrNull()

      if (first == null || last == null) {
        return 0.0
      }

      @ms val deltaMillis = last.frameMonotonicMillis - first.frameMonotonicMillis
      return _paintingStatsList.size / deltaMillis * 1000.0
    }

  val paintingStatsList: List<PaintingStats>
    get() = _paintingStatsList

  /**
   * Returns the last repaint stats object
   */
  val lastPaintingStats: PaintingStats?
    get() = _paintingStatsList.lastOrNull()

  /**
   * Stores new repaint stats
   */
  @HotPath
  fun store(paintingStats: PaintingStats) {
    _paintingStatsList.add(paintingStats)

    //Ensure the list does not grow endless
    while (_paintingStatsList.size > maxStatsSize) {
      _paintingStatsList.removeAt(0)
    }
  }
}
