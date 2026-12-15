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
package com.meistercharts.algorithms

import assertk.*
import assertk.assertions.*
import com.meistercharts.state.DefaultChartState
import com.meistercharts.tile.MainIndex
import com.meistercharts.tile.SubIndex
import com.meistercharts.tile.TileIndex
import com.meistercharts.calc.TileChartCalculator
import it.neckar.geometry.Size
import com.meistercharts.time.TimeRange
import it.neckar.open.formatting.formatUtc
import it.neckar.datetime.minimal.TimeConstants
import it.neckar.open.unit.si.ms
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.milliseconds

class TimeCalculationPrecisionTest {
  @Test
  fun testMaxValues() {
    assertThat(TimeConstants.ReferenceTimestamp.formatUtc()).isEqualTo("2024-01-01T00:00:00.000Z")

    val contentAreaTimeRange = TimeRange.oneMinuteSinceReference

    assertThat(contentAreaTimeRange.start.formatUtc()).isEqualTo("2024-01-01T00:00:00.000Z")
    assertThat(contentAreaTimeRange.end.formatUtc()).isEqualTo("2024-01-01T00:01:00.000Z")
    assertThat(contentAreaTimeRange.delta).isEqualTo(60_000.0) //60 seconds per 1000 pixels

    val chartState = DefaultChartState()
    chartState.contentAreaWidth = 1000.0

    val tileSize = Size.of(314.96062992125985, 314.96062992125985) //a little less than 1/3 of the content area width

    @ms val millisPerTile = 18_897.63779527559
    assertThat(contentAreaTimeRange.delta / 1000.0 * tileSize.width).isEqualTo(millisPerTile) //millis per tile


    assertThat(Int.MAX_VALUE * millisPerTile).isEqualTo(40_582_368_132_283.46) //the max duration using only an int index
    assertThat(40_582_368_132_283.46.milliseconds.inWholeDays).isEqualTo(469_703) //days when using int
    assertThat(40_582_368_132_283.46.milliseconds.inWholeDays / 365).isEqualTo(1286) //years when using int


    //Origin
    TileChartCalculator(chartState, TileIndex.Origin, tileSize).let { tileChartCalculator ->
      assertThat(tileChartCalculator.zoomed2contentAreaX(tileSize.width)).isEqualTo(tileSize.width) //zoom is 1.0

      assertThat(tileChartCalculator.tileOrigin2contentAreaX()).isEqualTo(0.0)
      assertThat(tileChartCalculator.origin2contentAreaRelativeX()).isEqualTo(0.0)
      assertThat(tileChartCalculator.tileOrigin2timeX(contentAreaTimeRange).formatUtc()).isEqualTo("2024-01-01T00:00:00.000Z")
    }

    //Max
    TileChartCalculator(chartState, TileIndex.Max, tileSize).let { tileChartCalculator ->
      assertThat(tileChartCalculator.zoomed2contentAreaX(tileSize.width)).isEqualTo(tileSize.width) //zoom is 1.0

      assertThat(tileChartCalculator.tileOrigin2contentAreaX()).isEqualTo(6.7637280251937E14)
      assertThat(tileChartCalculator.origin2contentAreaRelativeX()).isEqualTo(6.7637280251937E11)
      assertThat(tileChartCalculator.tileOrigin2timeX(contentAreaTimeRange).formatUtc()).isEqualTo("+1288028-01-20T01:59:22.200Z")
    }

    //Min
    TileChartCalculator(chartState, TileIndex.Min, tileSize).let { tileChartCalculator ->
      assertThat(tileChartCalculator.zoomed2contentAreaX(tileSize.width)).isEqualTo(tileSize.width) //zoom is 1.0

      assertThat(tileChartCalculator.tileOrigin2contentAreaX()).isEqualTo(-6.76372802519685E14)
      assertThat(tileChartCalculator.origin2contentAreaRelativeX()).isEqualTo(-6.76372802519685E11)
      assertThat(tileChartCalculator.tileOrigin2timeX(contentAreaTimeRange).formatUtc()).isEqualTo("-1283981-12-12T22:00:18.896Z")
    }

    assertThat(TileChartCalculator(chartState, TileIndex(0, 0, 0, 0), tileSize).visibleTimeRangeXinTile(contentAreaTimeRange).format()).isEqualTo("2024-01-01T00:00:00.000Z - 2024-01-01T00:00:18.897Z")
    assertThat(TileChartCalculator(chartState, TileIndex(0, 1, 0, 0), tileSize).visibleTimeRangeXinTile(contentAreaTimeRange).format()).isEqualTo("2024-01-01T00:00:18.897Z - 2024-01-01T00:00:37.795Z")


    TileIndex(MainIndex.Max, SubIndex.Max, MainIndex.Zero, SubIndex.Zero).let { tileIndex ->
      assertThat(tileIndex.xAsDouble()).isEqualTo(2147483647999.0)
      assertThat(tileIndex.xAsDouble()).isGreaterThan(Integer.MAX_VALUE.toDouble())
      assertThat(tileIndex.xAsDouble()).isEqualTo(Integer.MAX_VALUE * 1000.0 + 999)
    }

    //Estimate integer duration

    assertThat(TileChartCalculator(chartState, TileIndex(MainIndex.Max, SubIndex.Max, MainIndex.Zero, SubIndex.Zero), tileSize).visibleTimeRangeXinTile(contentAreaTimeRange).format()).isEqualTo("+1288028-01-20T01:59:22.200Z - +1288028-01-20T01:59:41.096Z")
    assertThat(TileChartCalculator(chartState, TileIndex(MainIndex.Min, SubIndex.Min, MainIndex.Zero, SubIndex.Zero), tileSize).visibleTimeRangeXinTile(contentAreaTimeRange).format()).isEqualTo("-1283981-12-12T22:00:18.896Z - -1283981-12-12T22:00:37.792Z")
  }
}
