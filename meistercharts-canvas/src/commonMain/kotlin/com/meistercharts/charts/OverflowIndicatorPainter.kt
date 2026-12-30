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
package com.meistercharts.charts

import com.meistercharts.algorithms.layers.LayerPaintingContext
import com.meistercharts.algorithms.painter.ArrowHead
import com.meistercharts.annotations.Window
import com.meistercharts.calc.ChartCalculator
import com.meistercharts.canvas.StyleDsl
import com.meistercharts.canvas.paintable.Paintable
import com.meistercharts.canvas.saved
import com.meistercharts.color.Color
import com.meistercharts.color.ColorProviderNullable
import com.meistercharts.resources.svg.PathPaintable
import it.neckar.geometry.Coordinates
import it.neckar.geometry.Direction
import it.neckar.geometry.Distance
import it.neckar.geometry.Size
import it.neckar.open.unit.other.px

/**
 * Paints overflow indicators (e.g., for bars).
 */
class OverflowIndicatorPainter(
  styleConfiguration: Style.() -> Unit = {},
) {
  val style: Style = Style().also(styleConfiguration)

  /**
   * Paints the overflow marker at/to the top
   */
  fun paintOverflowMarkerTop(paintingContext: LayerPaintingContext, contentViewportMinY: @Window @px Double) {
    paintIndicator(style.topIndicator, paintingContext, 0.0, contentViewportMinY)
  }

  fun paintOverflowMarkerLeft(paintingContext: LayerPaintingContext, contentViewportMinX: @Window @px Double) {
    paintIndicator(style.leftIndicator, paintingContext, contentViewportMinX, 0.0)
  }

  fun paintOverflowMarkerRight(paintingContext: LayerPaintingContext, contentViewportMaxX: @Window @px Double) {
    paintIndicator(style.rightIndicator, paintingContext, contentViewportMaxX, 0.0)
  }

  /**
   * Paints the overflow marker at/to the bottom
   */
  fun paintOverflowMarkerBottom(paintingContext: LayerPaintingContext, contentViewportMaxY: @Window @px Double) {
    paintIndicator(style.bottomIndicator, paintingContext, 0.0, contentViewportMaxY)
  }

  /**
   * A [Paintable] may leave its translation behind, which would move the indicator painted after it
   */
  private fun paintIndicator(indicator: Paintable, paintingContext: LayerPaintingContext, x: @Window @px Double, y: @Window @px Double) {
    paintingContext.gc.saved {
      indicator.paint(paintingContext, x, y)
    }
  }

  fun paintIndicators(indicatorSelection: MutableOverflowIndicatorsSelection, paintingContext: LayerPaintingContext) {
    paintIndicators(indicatorSelection.top, indicatorSelection.right, indicatorSelection.bottom, indicatorSelection.left, paintingContext)
  }

  fun paintIndicators(top: Boolean, right: Boolean, bottom: Boolean, left: Boolean, paintingContext: LayerPaintingContext) {
    val chartCalculator = paintingContext.chartCalculator

    if (top) {
      paintOverflowMarkerTop(paintingContext, chartCalculator.contentViewportMinY())
    }
    if (right) {
      paintOverflowMarkerRight(paintingContext, chartCalculator.contentViewportMaxX())
    }
    if (bottom) {
      paintOverflowMarkerBottom(paintingContext, chartCalculator.contentViewportMaxY())
    }
    if (left) {
      paintOverflowMarkerLeft(paintingContext, chartCalculator.contentViewportMinX())
    }
  }

  /**
   * Identifies which indicators should be painted
   */
  class MutableOverflowIndicatorsSelection {
    var top: Boolean = false
    var right: Boolean = false
    var bottom: Boolean = false
    var left: Boolean = false

    /**
     * Resets the marker selection to false for all sides
     */
    fun reset() {
      this.top = false
      this.right = false
      this.bottom = false
      this.left = false
    }

    fun updateVertical(y: @Window @px Double, chartCalculator: ChartCalculator) {
      if (chartCalculator.isAboveViewportY(y)) {
        top = true
      }

      if (chartCalculator.isBelowViewportY(y)) {
        bottom = true
      }
    }

    fun updateHorizontal(x: @Window @px Double, chartCalculator: ChartCalculator) {
      if (chartCalculator.isLeftOfViewportX(x)) {
        left = true
      }

      if (chartCalculator.isRightOfViewportX(x)) {
        right = true
      }
    }
  }

  @StyleDsl
  class Style {
    /**
     * Applies the default indicators with the provided values
     */
    fun applyDefaultIndicators(fill: ColorProviderNullable, stroke: ColorProviderNullable, strokeWidth: @px Double?, arrowHeadLength: @px Double?, arrowHeadWidth: @px Double?) {
      this.topIndicator = topIndicatorTriangle(fill, stroke, strokeWidth, arrowHeadLength, arrowHeadWidth)
      this.rightIndicator = rightIndicatorTriangle(fill, stroke, strokeWidth, arrowHeadLength, arrowHeadWidth)
      this.bottomIndicator = bottomIndicatorTriangle(fill, stroke, strokeWidth, arrowHeadLength, arrowHeadWidth)
      this.leftIndicator = leftIndicatorTriangle(fill, stroke, strokeWidth, arrowHeadLength, arrowHeadWidth)
    }

    var topIndicator: Paintable = topIndicatorTriangle(Color.darkgray, Color.white)
    var bottomIndicator: Paintable = bottomIndicatorTriangle(Color.darkgray, Color.white)

    var leftIndicator: Paintable = leftIndicatorTriangle(Color.darkgray, Color.white)
    var rightIndicator: Paintable = rightIndicatorTriangle(Color.darkgray, Color.white)
  }

  companion object {
    /**
     * The top indicator triangle (pointing to the top)
     */
    fun topIndicatorTriangle(
      fill: ColorProviderNullable,
      stroke: ColorProviderNullable,
      strokeWidth: @px Double? = null,
      arrowHeadLength: Double? = null,
      arrowHeadWidth: Double? = null,
    ): PathPaintable {

      val actualStrokeWidth = strokeWidth ?: 1.0
      val actualArrowHeadLength = arrowHeadLength ?: 10.0
      val actualArrowHeadWidth = arrowHeadWidth ?: 15.0

      return PathPaintable(
        pathActions = ArrowHead.forOrientation(Direction.TopCenter, actualArrowHeadLength, actualArrowHeadWidth),
        size = Size(actualArrowHeadWidth, actualArrowHeadLength),
        scale = 1.0,
        offset = Distance.of(actualArrowHeadWidth / 2.0, 0.0),
        fill = fill,
        stroke = stroke,
        strokeWidth = actualStrokeWidth,
        alignmentPoint = Coordinates.of(-actualArrowHeadWidth / 2.0, 0.0),
      )
    }

    fun leftIndicatorTriangle(
      fill: ColorProviderNullable,
      stroke: ColorProviderNullable,
      strokeWidth: @px Double? = null,
      arrowHeadLength: Double? = null,
      arrowHeadWidth: Double? = null,
    ): PathPaintable {
      val actualStrokeWidth = strokeWidth ?: 1.0
      val actualArrowHeadLength = arrowHeadLength ?: 10.0
      val actualArrowHeadWidth = arrowHeadWidth ?: 15.0

      return PathPaintable(
        pathActions = ArrowHead.forOrientation(Direction.CenterLeft, actualArrowHeadLength, actualArrowHeadWidth),
        size = Size(actualArrowHeadLength, actualArrowHeadWidth),
        scale = 1.0,
        offset = Distance.of(0.0, actualArrowHeadWidth / 2.0),
        fill = fill,
        stroke = stroke,
        strokeWidth = actualStrokeWidth,
        alignmentPoint = Coordinates.of(0.0, -actualArrowHeadWidth / 2.0)
      )
    }

    fun rightIndicatorTriangle(
      fill: ColorProviderNullable,
      stroke: ColorProviderNullable,
      strokeWidth: @px Double? = null,
      arrowHeadLength: Double? = null,
      arrowHeadWidth: Double? = null,
    ): PathPaintable {
      val actualStrokeWidth = strokeWidth ?: 1.0
      val actualArrowHeadLength = arrowHeadLength ?: 10.0
      val actualArrowHeadWidth = arrowHeadWidth ?: 15.0

      return PathPaintable(
        pathActions = ArrowHead.forOrientation(Direction.CenterRight, actualArrowHeadLength, actualArrowHeadWidth),
        size = Size(actualArrowHeadLength, actualArrowHeadWidth),
        scale = 1.0,
        offset = Distance.of(actualArrowHeadLength, actualArrowHeadWidth / 2.0),
        fill = fill,
        stroke = stroke,
        strokeWidth = actualStrokeWidth,
        alignmentPoint = Coordinates.of(-actualArrowHeadLength, -actualArrowHeadWidth / 2.0)
      )
    }

    /**
     * Triangle that points to the bottom
     */
    fun bottomIndicatorTriangle(
      fill: ColorProviderNullable,
      stroke: ColorProviderNullable,
      strokeWidth: @px Double? = null,
      arrowHeadLength: Double? = null,
      arrowHeadWidth: Double? = null,
    ): PathPaintable {
      val actualStrokeWidth = strokeWidth ?: 1.0
      val actualArrowHeadLength = arrowHeadLength ?: 10.0
      val actualArrowHeadWidth = arrowHeadWidth ?: 15.0

      return PathPaintable(
        pathActions = ArrowHead.forOrientation(Direction.BottomCenter, actualArrowHeadLength, actualArrowHeadWidth),
        size = Size(actualArrowHeadWidth, actualArrowHeadLength),
        scale = 1.0,
        offset = Distance.of(actualArrowHeadWidth / 2.0, actualArrowHeadLength),
        fill = fill,
        stroke = stroke,
        strokeWidth = actualStrokeWidth,
        alignmentPoint = Coordinates.of(-actualArrowHeadWidth / 2.0, -actualArrowHeadLength)
      )
    }
  }
}
