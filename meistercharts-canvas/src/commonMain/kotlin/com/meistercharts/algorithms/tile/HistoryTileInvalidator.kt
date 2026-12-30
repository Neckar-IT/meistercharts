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
package com.meistercharts.algorithms.tile

import com.meistercharts.algorithms.layers.PaintingPropertyKey
import com.meistercharts.canvas.ChartSupport
import com.meistercharts.canvas.paintingProperties
import com.meistercharts.history.HistoryUpdateInfo
import it.neckar.open.collections.fastForEach

/**
 * A service that invalidates the history tiles when the history has been updated
 */
fun interface HistoryTileInvalidator {
  /**
   * Is called whenever the history has been updated
   */
  fun historyHasBeenUpdated(
    /**
     * The update info describing the changes to the history
     */
    updateInfo: HistoryUpdateInfo,

    /**
     * The cached tiles that should be invalidated if necessary
     */
    tiles: Collection<CanvasTile>,

    /**
     * The chart support
     */
    chartSupport: ChartSupport,
  ): HistoryTilesInvalidationResult
}

/**
 * Represents the result of a history tiles invalidation
 */
enum class HistoryTilesInvalidationResult {
  None,
  TilesInvalidated
}

/**
 * Invalidates all tiles - useful for tests/debugging
 */
object InvalidateAll : HistoryTileInvalidator {
  override fun historyHasBeenUpdated(updateInfo: HistoryUpdateInfo, tiles: Collection<CanvasTile>, chartSupport: ChartSupport): HistoryTilesInvalidationResult {
    tiles.forEach {
      it.clearSnapshot()
    }

    return HistoryTilesInvalidationResult.TilesInvalidated
  }
}

/**
 * Clears every tile whose painted time range overlaps an updated time range.
 *
 * Each tile is compared by its own time range: the cache keeps the tiles of several zooms, and the same tile index covers another time range at each zoom.
 */
class DefaultHistoryTileInvalidator : HistoryTileInvalidator {
  override fun historyHasBeenUpdated(updateInfo: HistoryUpdateInfo, tiles: Collection<CanvasTile>, chartSupport: ChartSupport): HistoryTilesInvalidationResult {
    val relevantSamplingPeriod = chartSupport.paintingProperties.retrieveOrNull(PaintingPropertyKey.SamplingPeriod)
    if (relevantSamplingPeriod == null) {
      // Do not recalculate - no layout occurred yet
      return HistoryTilesInvalidationResult.None
    }

    var tilesInvalidated = false

    updateInfo.updatedTimeRanges.fastForEach { updatedTimeRange ->
      tiles.forEach { tile ->
        //A tile without creation info has no snapshot that could be cleared
        val creationInfo = tile.creationInfo ?: return@forEach

        //Extract the painted time range (that contains the gaps)
        val timeRangeToPaint = creationInfo.get(HistoryCanvasTilePainter.timeRangeToPaintKey) ?: throw IllegalStateException("No <timeRangeToPaintKey> found")

        if (updatedTimeRange.start <= timeRangeToPaint.end && updatedTimeRange.end >= timeRangeToPaint.start) {
          if (tile.clearSnapshot() == SnapshotClearResult.Cleared) {
            tilesInvalidated = true
          }
        }
      }
    }

    return if (tilesInvalidated) {
      HistoryTilesInvalidationResult.TilesInvalidated
    } else {
      HistoryTilesInvalidationResult.None
    }
  }
}
