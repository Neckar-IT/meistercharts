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
package com.meistercharts.algorithms.painter.stripe.enums

import com.meistercharts.algorithms.layers.LayerPaintingContext
import com.meistercharts.annotations.Window
import com.meistercharts.annotations.Zoomed
import com.meistercharts.canvas.ConfigurationDsl
import com.meistercharts.canvas.DebugFeature
import com.meistercharts.canvas.SnapConfiguration
import com.meistercharts.canvas.fill
import com.meistercharts.canvas.snapPhysicalTranslation
import com.meistercharts.color.Color
import com.meistercharts.design.Theme
import com.meistercharts.history.EnumDataSeriesIndex
import com.meistercharts.history.HistoryEnum
import com.meistercharts.history.HistoryEnumOrdinal
import com.meistercharts.history.HistoryEnumSet
import com.meistercharts.history.MayBeNoValueOrPending
import it.neckar.geometry.Direction
import it.neckar.open.annotations.HotPath
import it.neckar.open.annotations.HotPathAllocation
import it.neckar.open.unit.number.MayBeNaN
import it.neckar.open.unit.si.ms

/**
 * Paints stripes using colored (filled) rectangles
 */
class RectangleEnumStripePainter(
  additionalConfiguration: Configuration.() -> Unit = {},
) : AbstractEnumStripePainter() {

  override val configuration: Configuration = Configuration().also(additionalConfiguration)

  @HotPath
  override fun paintSegment(
    paintingContext: LayerPaintingContext,
    dataSeriesIndex: EnumDataSeriesIndex,
    segment: EnumStripePainterPaintingVariablesForOneDataSeries.Segment,
  ) {
    @Window val startX = segment.startX
    @Window val endX = segment.endX
    val valueToPaint: @MayBeNoValueOrPending HistoryEnumSet = HistoryEnumSet(segment.enumSet)
    val valueMostTimeToPaint: @MayBeNoValueOrPending HistoryEnumOrdinal = HistoryEnumOrdinal(segment.ordinal)

    if (valueToPaint == HistoryEnumSet.NoValue) {
      //the value is NoValue, do *not* paint anything
      return
    }

    //value has changed, paint the rect
    require(startX.isFinite()) {
      "Start value is missing $startX"
    }
    require(endX.isFinite()) {
      "End value is missing $endX"
    }

    val gc = paintingContext.gc

    @Zoomed val rectangleHeight = forDataSeriesIndex(dataSeriesIndex).height
    @Zoomed val rectangleWidth = endX - startX

    if (valueToPaint.isNoValue()) {
      if (gc.debug[DebugFeature.HistoryGaps]) {
        gc.fill(Color.red)
        gc.fillRect(startX, 0.0, rectangleWidth, rectangleHeight)
        gc.fill(Color.white)
        @HotPathAllocation("DebugFeature.HistoryGaps only - text rendering allocates")
        gc.fillText("-", startX + rectangleWidth / 2.0, rectangleHeight / 2.0, Direction.Center, maxWidth = rectangleWidth, maxHeight = rectangleHeight)
      }
      return
    }

    if (valueToPaint.isPending()) {
      if (gc.debug[DebugFeature.HistoryGaps]) {
        gc.fill(Color.orange)
        gc.fillRect(startX, 0.0, rectangleWidth, rectangleHeight)
        gc.fill(Color.white)
        @HotPathAllocation("DebugFeature.HistoryGaps only - text rendering allocates")
        gc.fillText("?", startX + rectangleWidth / 2.0, rectangleHeight / 2.0, Direction.Center, maxWidth = rectangleWidth, maxHeight = rectangleHeight)
      }
      return
    }

    //Which ordinal should be painted?
    val ordinalToPaint: HistoryEnumOrdinal = when (configuration.aggregationMode) {
      EnumAggregationMode.ByOrdinal -> valueToPaint.firstSetOrdinal()
      EnumAggregationMode.MostTime -> valueMostTimeToPaint
    }

    val paintingVariables: EnumStripePainterPaintingVariables = paintingVariables()

    gc.fill(configuration.fillProvider(ordinalToPaint, paintingVariables.historyEnum))
    val snapConfiguration = configuration.snapConfiguration()
    gc.snapPhysicalTranslation(snapConfiguration)
    gc.fillRect(startX, 0.0, snapConfiguration.snapXSize(rectangleWidth), snapConfiguration.snapYSize(rectangleHeight))

    //Paint the label
    if (gc.debug[DebugFeature.ShowValues]) {
      gc.fill(Color.white)
      @HotPathAllocation("DebugFeature.ShowValues only - toString and text rendering allocate")
      gc.fillText(valueToPaint.toString(), startX + rectangleWidth / 2.0, rectangleHeight / 2.0, Direction.Center, maxWidth = rectangleWidth, maxHeight = rectangleHeight)
    }
  }


  companion object {
    /**
     * Uses ordinal
     */
    fun enumFillProvider(): (value: HistoryEnumOrdinal, historyEnum: HistoryEnum) -> Color {
      return { value, _ ->
        Theme.enumColors.resolve().valueAt(value.value)
      }
    }

    /**
     * Uses the state colors.
     */
    fun enumStateFillProvider(): (value: HistoryEnumOrdinal, historyEnum: HistoryEnum) -> Color {
      return { value, _ ->
        Theme.stateColors.resolve().valueAt(value.value)
      }
    }
  }

  @ConfigurationDsl
  class Configuration : AbstractEnumStripePainter.Configuration() {
    /**
     * The snap configuration for the stripes
     */
    var snapConfiguration: () -> SnapConfiguration = { SnapConfiguration.OnlyX }

    /**
     * Provides the fill color for the given value
     */
    var fillProvider: (value: HistoryEnumOrdinal, historyEnum: HistoryEnum) -> Color = enumFillProvider()
  }
}
