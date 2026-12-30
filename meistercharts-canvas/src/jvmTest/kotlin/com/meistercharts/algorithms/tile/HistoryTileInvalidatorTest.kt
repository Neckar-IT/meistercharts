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

import assertk.*
import assertk.assertions.*
import com.meistercharts.algorithms.layers.PaintingPropertyKey
import com.meistercharts.canvas.CanvasRenderingContext
import com.meistercharts.canvas.ChartSupport
import com.meistercharts.canvas.MockCanvas
import com.meistercharts.canvas.mock.MockLayerPaintingContext
import com.meistercharts.canvas.paintingProperties
import com.meistercharts.charts.ChartId
import com.meistercharts.history.HistoryUpdateInfo
import com.meistercharts.history.SamplingPeriod
import com.meistercharts.model.Zoom
import com.meistercharts.tile.TileIndex
import com.meistercharts.time.TimeRange
import io.mockk.mockk
import org.junit.jupiter.api.Test

class HistoryTileInvalidatorTest {
  private val chartSupport = ChartSupport(MockCanvas()).also {
    it.paintingProperties.store(PaintingPropertyKey.SamplingPeriod, SamplingPeriod.EveryHundredMillis)
  }

  @Test
  fun `clears the tiles whose time range overlaps the update`() {
    val before = paintedTile(TileIndex.of(0, 0), TimeRange(0.0, 99.0))
    val upper = paintedTile(TileIndex.of(1, 0), TimeRange(100.0, 199.0))
    val lower = paintedTile(TileIndex.of(1, 1), TimeRange(100.0, 199.0))
    val after = paintedTile(TileIndex.of(2, 0), TimeRange(200.0, 299.0))

    val result = update(TimeRange(120.0, 130.0), before, upper, lower, after)

    assertThat(result).isEqualTo(HistoryTilesInvalidationResult.TilesInvalidated)
    assertThat(listOf(before, upper, lower, after).map { it.hasSnapshot }).containsExactly(true, false, false, true)
  }

  @Test
  fun `clears a tile that touches the update at its start or its end`() {
    val endsAtUpdate = paintedTile(TileIndex.of(0, 0), TimeRange(0.0, 100.0))
    val startsAtUpdate = paintedTile(TileIndex.of(1, 0), TimeRange(200.0, 300.0))

    val result = update(TimeRange(100.0, 200.0), endsAtUpdate, startsAtUpdate)

    assertThat(result).isEqualTo(HistoryTilesInvalidationResult.TilesInvalidated)
    assertThat(listOf(endsAtUpdate, startsAtUpdate).map { it.hasSnapshot }).containsExactly(false, false)
  }

  @Test
  fun `decides for each zoom on its own`() {
    //The same index covers another time range at another zoom, and the cache keeps the tiles of both
    val index = TileIndex.of(1, 0)
    val otherZoom = paintedTile(index, TimeRange(1000.0, 1999.0), Zoom(0.1, 1.0))
    val currentZoom = paintedTile(index, TimeRange(100.0, 199.0), Zoom(1.0, 1.0))

    val result = update(TimeRange(120.0, 130.0), otherZoom, currentZoom)

    assertThat(result).isEqualTo(HistoryTilesInvalidationResult.TilesInvalidated)
    assertThat(listOf(otherZoom, currentZoom).map { it.hasSnapshot }).containsExactly(true, false)
  }

  @Test
  fun `decides for each column on its own after panning far`() {
    //Columns 31 and 1000: main and sub index are 0:31 and 1:0
    val leftColumn = paintedTile(TileIndex.of(31, 0), TimeRange(3100.0, 3199.0))
    val rightColumn = paintedTile(TileIndex.of(1000, 0), TimeRange(100_000.0, 100_099.0))

    val result = update(TimeRange(100_020.0, 100_030.0), leftColumn, rightColumn)

    assertThat(result).isEqualTo(HistoryTilesInvalidationResult.TilesInvalidated)
    assertThat(listOf(leftColumn, rightColumn).map { it.hasSnapshot }).containsExactly(true, false)
  }

  @Test
  fun `clears the tiles of every updated time range`() {
    val first = paintedTile(TileIndex.of(0, 0), TimeRange(0.0, 99.0))
    val between = paintedTile(TileIndex.of(1, 0), TimeRange(100.0, 199.0))
    val second = paintedTile(TileIndex.of(2, 0), TimeRange(200.0, 299.0))

    val updateInfo = HistoryUpdateInfo(SamplingPeriod.EveryHundredMillis, TimeRange(10.0, 20.0), TimeRange(210.0, 220.0))
    val result = DefaultHistoryTileInvalidator().historyHasBeenUpdated(updateInfo, listOf(first, between, second), chartSupport)

    assertThat(result).isEqualTo(HistoryTilesInvalidationResult.TilesInvalidated)
    assertThat(listOf(first, between, second).map { it.hasSnapshot }).containsExactly(false, true, false)
  }

  @Test
  fun `reports nothing invalidated when no tile overlaps the update`() {
    val tile = paintedTile(TileIndex.of(0, 0), TimeRange(0.0, 99.0))

    assertThat(update(TimeRange(120.0, 130.0), tile)).isEqualTo(HistoryTilesInvalidationResult.None)
    assertThat(tile.hasSnapshot).isTrue()
  }

  @Test
  fun `reports nothing invalidated when the overlapping tile has been cleared before`() {
    val tile = paintedTile(TileIndex.of(0, 0), TimeRange(0.0, 99.0))
    assertThat(tile.clearSnapshot()).isEqualTo(SnapshotClearResult.Cleared)

    assertThat(update(TimeRange(10.0, 20.0), tile)).isEqualTo(HistoryTilesInvalidationResult.None)
  }

  @Test
  fun `keeps every tile before the first layout`() {
    val tile = paintedTile(TileIndex.of(0, 0), TimeRange(0.0, 99.0))
    val updateInfo = HistoryUpdateInfo(SamplingPeriod.EveryHundredMillis, TimeRange(10.0, 20.0))

    val result = DefaultHistoryTileInvalidator().historyHasBeenUpdated(updateInfo, listOf(tile), ChartSupport(MockCanvas()))

    assertThat(result).isEqualTo(HistoryTilesInvalidationResult.None)
    assertThat(tile.hasSnapshot).isTrue()
  }

  private fun update(updatedTimeRange: TimeRange, vararg tiles: CanvasTile): HistoryTilesInvalidationResult {
    return DefaultHistoryTileInvalidator().historyHasBeenUpdated(
      updateInfo = HistoryUpdateInfo(SamplingPeriod.EveryHundredMillis, updatedTimeRange),
      tiles = tiles.toList(),
      chartSupport = chartSupport,
    )
  }

  /**
   * Returns a tile that has been painted with the values of [paintedTimeRange]
   */
  private fun paintedTile(index: TileIndex, paintedTimeRange: TimeRange, zoom: Zoom = Zoom.default): CanvasTile {
    val tilePainter = CanvasTilePainter { _, _, _ ->
      TileCreationInfo(
        creationTime = 1.0,
        creationMonotonicMillis = 1.0,
        values = mapOf(HistoryCanvasTilePainter.timeRangeToPaintKey to paintedTimeRange),
      )
    }

    //A tile clears its canvas before it paints, which MockCanvasRenderingContext refuses
    val gc = mockk<CanvasRenderingContext>(relaxed = true)
    return CanvasTile(MockCanvas(gc), tilePainter, TileIdentifier(ChartId(17), index, zoom)).also {
      it.paint(gc, MockLayerPaintingContext())
    }
  }
}
