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
package com.meistercharts.algorithms.layers

import com.meistercharts.algorithms.layers.HistoryEnumLayer.Companion.guessFillColor
import com.meistercharts.algorithms.painter.stripe.enums.EnumStripePainter
import com.meistercharts.algorithms.painter.stripe.enums.RectangleEnumStripePainter
import com.meistercharts.annotations.ContentArea
import com.meistercharts.canvas.ConfigurationDsl
import com.meistercharts.color.Color
import com.meistercharts.history.EnumDataSeriesIndex
import com.meistercharts.history.EnumDataSeriesIndexProvider
import com.meistercharts.history.HistoryConfiguration
import com.meistercharts.history.HistoryEnum
import com.meistercharts.history.HistoryEnumOrdinal
import com.meistercharts.history.HistoryEnumSet
import com.meistercharts.history.HistoryStorage
import com.meistercharts.history.TimestampIndex
import com.meistercharts.history.impl.HistoryChunk
import com.meistercharts.history.valueAt
import com.meistercharts.provider.TimeRangeProvider
import com.meistercharts.style.BoxStyle
import com.meistercharts.style.withFillIfNull
import it.neckar.open.annotations.HotPath
import it.neckar.open.provider.MultiProvider

/**
 * Paints the history enumerations
 */
class HistoryEnumLayer(
  configuration: Configuration,
  additionalConfiguration: Configuration.() -> Unit = {},
) : AbstractHistoryStripeLayer<EnumDataSeriesIndexProvider, EnumDataSeriesIndex, EnumStripePainter, HistoryEnumSet, HistoryEnumOrdinal, Unit, Unit>(
  configuration.also(additionalConfiguration)
) {

  @HotPath
  override fun paintingVariables(): HistoryEnumPaintingVariables {
    return paintingVariables
  }

  private val paintingVariables = object : DefaultHistoryStripeLayerPaintingVariables(), HistoryEnumPaintingVariables {
  }

  override fun dataSeriesCount(): Int {
    return configuration.historyConfiguration().enumDataSeriesCount.value
  }

  @HotPath
  override fun HistoryChunk.getValue1(visibleDataSeriesIndex: EnumDataSeriesIndex, timestampIndex: TimestampIndex): HistoryEnumSet {
    return this.getEnumValue(visibleDataSeriesIndex, timestampIndex)
  }

  @HotPath
  override fun HistoryChunk.getValue2(visibleDataSeriesIndex: EnumDataSeriesIndex, timestampIndex: TimestampIndex): HistoryEnumOrdinal {
    return getEnumOrdinalMostTime(visibleDataSeriesIndex, timestampIndex)
  }

  @HotPath
  override fun HistoryChunk.getValue3(visibleDataSeriesIndex: EnumDataSeriesIndex, timestampIndex: TimestampIndex) {
    return //do nothing
  }

  @HotPath
  override fun HistoryChunk.getValue4(visibleDataSeriesIndex: EnumDataSeriesIndex, timestampIndex: TimestampIndex) {
    return //do nothing
  }

  @HotPath
  override fun layoutDataPoint(
    paintingContext: LayerPaintingContext,
    stripePainter: EnumStripePainter,
    dataSeriesIndex: EnumDataSeriesIndex,
    chunk: HistoryChunk,
    timestampIndex: TimestampIndex,
    startX: Double,
    endX: Double,
    startTime: Double,
    endTime: Double,
    activeTimeStamp: Double,
  ): Double {
    val enumSet = chunk.getEnumValue(dataSeriesIndex, timestampIndex)
    val mostTimeOrdinal = chunk.getEnumOrdinalMostTime(dataSeriesIndex, timestampIndex)
    return stripePainter.layoutValueChange(paintingContext, dataSeriesIndex, startX, endX, startTime, endTime, activeTimeStamp, enumSet, mostTimeOrdinal)
  }

  @HotPath
  override fun value1Default(): HistoryEnumSet {
    return HistoryEnumSet.NoValue
  }

  @HotPath
  override fun value2Default(): HistoryEnumOrdinal {
    return HistoryEnumOrdinal.NoValue
  }

  @HotPath
  override fun value3Default() {
    //do nothing
  }

  @HotPath
  override fun value4Default() {
    //do nothing
  }

  @ConfigurationDsl
  class Configuration(
    /**
     * Where the history is stored
     */
    historyStorage: HistoryStorage,

    historyConfiguration: () -> HistoryConfiguration,

    /**
     * The visible indices
     *
     * ATTENTION: This might contain indices that do *not* exist.
     * Therefore, it is necessary to check whether the data series for the given index does exist
     */
    requestedVisibleIndices: EnumDataSeriesIndexProvider,

    /**
     * Provides the time range of the content area
     */
    contentAreaTimeRange: @ContentArea TimeRangeProvider,
  ) : AbstractHistoryStripeLayer.Configuration<EnumDataSeriesIndexProvider, EnumDataSeriesIndex, EnumStripePainter, HistoryEnumSet, HistoryEnumOrdinal, Unit, Unit>(
    historyStorage = historyStorage,
    historyConfiguration = historyConfiguration,
    requestedVisibleIndices = requestedVisibleIndices,
    contentAreaTimeRange = contentAreaTimeRange,
    stripePainters = MultiProvider.always(RectangleEnumStripePainter()),
  )

  companion object {
    /**
     * Guesses the fill color for the given data series index and values
     */
    fun HistoryEnumLayer.guessFillColor(
      dataSeriesIndex: EnumDataSeriesIndex,
      firstSetOrdinal: HistoryEnumOrdinal,
      historyEnum: HistoryEnum,
    ): Color {
      val painter = this.configuration.stripePainters.valueAt(dataSeriesIndex)

      return if (painter is RectangleEnumStripePainter) {
        painter.configuration.fillProvider(firstSetOrdinal, historyEnum)
      } else {
        Color.silver()
      }
    }
  }
}

interface HistoryEnumPaintingVariables : AbstractHistoryStripeLayer.HistoryStripeLayerPaintingVariables<EnumDataSeriesIndex, HistoryEnumSet, HistoryEnumOrdinal, Unit, Unit> {
}
