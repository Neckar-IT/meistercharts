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
import com.meistercharts.algorithms.layers.linechart.LineStyle
import com.meistercharts.canvas.CanvasRenderingContext
import com.meistercharts.canvas.mock.MockLayerPaintingContext
import com.meistercharts.canvas.paintingProperties
import com.meistercharts.charts.ChartId
import com.meistercharts.history.DataSeriesId
import com.meistercharts.history.DecimalDataSeriesIndex
import com.meistercharts.history.DecimalDataSeriesIndexProvider
import com.meistercharts.history.HistoryBucketDescriptor
import com.meistercharts.history.InMemoryHistoryStorage
import com.meistercharts.history.SamplingPeriod
import com.meistercharts.history.historyConfiguration
import com.meistercharts.history.impl.historyChunk
import com.meistercharts.model.Zoom
import com.meistercharts.painter.AreaBetweenLinesPainter
import com.meistercharts.painter.LinePainter
import com.meistercharts.painter.PointPainter
import com.meistercharts.range.ValueRange
import com.meistercharts.tile.TileIndex
import com.meistercharts.time.TimeRange
import it.neckar.geometry.AxisOrientationX
import it.neckar.geometry.AxisOrientationY
import it.neckar.geometry.Size
import it.neckar.open.i18n.TextKey
import it.neckar.open.provider.MultiProvider
import it.neckar.datetime.minimal.TimeConstants
import org.junit.jupiter.api.Test
import kotlin.math.roundToInt

/**
 * The tile covers the content area: 100 px for 10 seconds, so a sample each second lies 10 px behind the one before, and 100 px for
 * the values 0..100 from the bottom to the top. The border between two history buckets lies in the middle. Samples more than 1.5
 * seconds apart have a gap between them.
 */
class AverageMinMaxHistoryCanvasTilePainterTest {
  private val firstBucket = HistoryBucketDescriptor.forTimestamp(TimeConstants.ReferenceTimestamp, SamplingPeriod.EverySecond)
  private val start = firstBucket.end - 5_000.0

  private val series = DecimalDataSeriesIndex(0)
  private val historyConfiguration = historyConfiguration {
    decimalDataSeries(DataSeriesId(1), TextKey.simple("series"))
  }
  private val storage = InMemoryHistoryStorage()

  private val paintingContext = MockLayerPaintingContext().also {
    with(it.chartSupport.rootChartState) {
      windowSize = Size(100.0, 100.0)
      contentAreaSize = Size(100.0, 100.0)
      axisOrientationX = AxisOrientationX.OriginAtLeft
      axisOrientationY = AxisOrientationY.OriginAtBottom
    }
    it.chartSupport.paintingProperties.store(PaintingPropertyKey.SamplingPeriod, SamplingPeriod.EverySecond)
    it.chartSupport.paintingProperties.store(PaintingPropertyKey.MinGapDistance, 1_500.0)
  }

  private val lines = PathRecorder<Pair<Int, Int>>()
  private val areas = PathRecorder<Triple<Int, Int, Int>>()
  private val points = mutableListOf<Pair<Int, Int>>()

  private var valueRange: ValueRange = ValueRange.linear(0.0, 100.0)
  private var visibleSeries = DecimalDataSeriesIndexProvider.forList(listOf(series))

  private val painter = AverageMinMaxHistoryCanvasTilePainter(
    AverageMinMaxHistoryCanvasTilePainter.Configuration(
      historyStorage = storage,
      contentAreaTimeRange = { TimeRange(start, start + 10_000.0) },
      valueRanges = MultiProvider { valueRange },
      visibleDecimalSeriesIndices = { visibleSeries },
      averageLineStyles = MultiProvider.always(LineStyle()),
      averageLinePainters = MultiProvider.always(
        object : LinePainter {
          override fun begin(gc: CanvasRenderingContext) = lines.begin()
          override fun addCoordinates(gc: CanvasRenderingContext, x: Double, y: Double) = lines.add(x.roundToInt() to y.roundToInt())
          override fun paint(gc: CanvasRenderingContext) = lines.paint()
        },
      ),
      pointPainters = MultiProvider.always(PointPainter { _, x, y -> points.add(x.roundToInt() to y.roundToInt()) }),
      minMaxAreaPainters = MultiProvider.always(
        object : AreaBetweenLinesPainter {
          override fun begin(gc: CanvasRenderingContext) = areas.begin()
          override fun addCoordinates(gc: CanvasRenderingContext, x: Double, y1: Double, y2: Double) = areas.add(Triple(x.roundToInt(), y1.roundToInt(), y2.roundToInt()))
          override fun paint(gc: CanvasRenderingContext, strokeLines: Boolean) = areas.paint()
        },
      ),
    ),
  )

  @Test
  fun `the averages are one line across the border of two buckets`() {
    store(Sample(4, 40.0))
    store(Sample(5, 50.0), Sample(6, 60.0))

    assertThat(paint().isEmpty).isFalse()

    assertThat(lines.painted).containsExactly(listOf(40 to 60, 50 to 50, 60 to 40))
    assertThat(points).containsExactly(40 to 60, 50 to 50, 60 to 40)
    assertThat(areas.painted).isEmpty()
  }

  @Test
  fun `the area reaches from the smallest to the largest value of each sample`() {
    store(Sample(1, 40.0, 30.0, 70.0), Sample(2, 50.0, 45.0, 55.0))

    assertThat(paint().isEmpty).isFalse()

    assertThat(areas.painted).containsExactly(listOf(Triple(10, 70, 30), Triple(20, 55, 45)))
  }

  @Test
  fun `a sample without a smallest and a largest value has its average as both`() {
    store(Sample(1, 40.0, Double.NaN, Double.NaN), Sample(2, 50.0, 45.0, 55.0))

    assertThat(paint().isEmpty).isFalse()

    assertThat(areas.painted).containsExactly(listOf(Triple(10, 60, 60), Triple(20, 55, 45)))
  }

  @Test
  fun `a gap between two samples and a missing value split the line and the area`() {
    store(Sample(0, 10.0, 5.0, 15.0), Sample(2, 20.0, 15.0, 25.0), Sample(3, Double.NaN, Double.NaN, Double.NaN), Sample(4, 30.0, 25.0, 35.0))

    assertThat(paint().isEmpty).isFalse()

    assertThat(lines.painted).containsExactly(listOf(0 to 90), listOf(20 to 80), listOf(40 to 70))
    assertThat(areas.painted).containsExactly(listOf(Triple(0, 95, 85)), listOf(Triple(20, 85, 75)), listOf(Triple(40, 75, 65)))
    assertThat(points).containsExactly(0 to 90, 20 to 80, 40 to 70)
  }

  @Test
  fun `the area is painted when the next bucket has only averages`() {
    store(Sample(3, 10.0, 5.0, 15.0), Sample(4, 20.0, 15.0, 25.0))
    store(Sample(6, 30.0), Sample(7, 40.0))
    assertThat(paint().isEmpty).isFalse()
    assertThat(areas.painted).containsExactly(listOf(Triple(30, 95, 85), Triple(40, 85, 75)))

    areas.painted.clear()
    store(Sample(5, Double.NaN), Sample(6, 30.0))
    assertThat(paint().isEmpty).isFalse()
    assertThat(areas.painted).containsExactly(listOf(Triple(30, 95, 85), Triple(40, 85, 75)))
  }

  @Test
  fun `a line continues up to the size of a gap beyond the edge of the tile`() {
    store(Sample(-2, 10.0), Sample(-1, 20.0), Sample(0, 30.0))
    store(Sample(10, 40.0), Sample(11, 50.0), Sample(12, 60.0))

    assertThat(paint().isEmpty).isFalse()

    assertThat(lines.painted).containsExactly(listOf(-10 to 80, 0 to 70), listOf(100 to 60, 110 to 50))
  }

  @Test
  fun `nothing is painted without a value range, a visible series or a sample`() {
    assertThat(paint().isEmpty).isTrue()

    store(Sample(1, 40.0), Sample(2, 50.0))
    visibleSeries = DecimalDataSeriesIndexProvider.empty()
    assertThat(paint().isEmpty).isTrue()

    //The second series does not exist
    visibleSeries = DecimalDataSeriesIndexProvider.forList(listOf(DecimalDataSeriesIndex(1)))
    assertThat(paint().isEmpty).isFalse()

    visibleSeries = DecimalDataSeriesIndexProvider.forList(listOf(series))
    valueRange = ValueRange.linear(5.0, 5.0)
    assertThat(paint().isEmpty).isFalse()

    assertThat(lines.painted).isEmpty()
    assertThat(points).isEmpty()
  }

  private fun paint(): TileCreationInfo {
    val creationInfo = painter.paint(TileIdentifier(ChartId(1), TileIndex.Origin, Zoom.default), paintingContext, Size(100.0, 100.0))
    assertThat(creationInfo.creationTime).isEqualTo(paintingContext.frameTimestamp)
    assertThat(creationInfo.creationMonotonicMillis).isEqualTo(paintingContext.frameMonotonicMillis)
    return creationInfo
  }

  /**
   * Replaces the bucket that contains the samples. The samples 0 to 4 lie in the first bucket, 5 to 9 in the second one.
   */
  private fun store(vararg samples: Sample) {
    val hasMinMax = samples.any { it.min != null }
    val chunk = historyChunk(historyConfiguration) {
      samples.forEach {
        addValues(
          timestamp = start + it.second * 1_000.0,
          decimalValues = doubleArrayOf(it.average),
          minValues = if (hasMinMax) doubleArrayOf(requireNotNull(it.min)) else null,
          maxValues = if (hasMinMax) doubleArrayOf(requireNotNull(it.max)) else null,
          enumValues = intArrayOf(),
          enumOrdinalsMostTime = null,
          referenceEntryIds = intArrayOf(),
          referenceEntryStatuses = intArrayOf(),
          referenceEntryIdsCount = null,
          entryDataSet = emptySet(),
        )
      }
    }
    storage.storeWithoutCache(chunk, SamplingPeriod.EverySecond)
  }

  private class Sample(val second: Int, val average: Double, val min: Double? = null, val max: Double? = null)

  /**
   * Records every painted path with at least one element
   */
  private class PathRecorder<T> {
    val painted: MutableList<List<T>> = mutableListOf()
    private val current: MutableList<T> = mutableListOf()

    fun begin() = current.clear()

    fun add(element: T) {
      current.add(element)
    }

    fun paint() {
      if (current.isNotEmpty()) painted.add(current.toList())
    }
  }
}
