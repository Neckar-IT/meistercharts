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

import com.meistercharts.algorithms.painter.RectangleAreaPainter
import com.meistercharts.annotations.DomainRelative
import com.meistercharts.annotations.Window
import com.meistercharts.canvas.ConfigurationDsl
import com.meistercharts.color.Color
import com.meistercharts.color.ColorProviderNullable
import com.meistercharts.model.SidesSelection
import com.meistercharts.provider.LimitsProvider
import it.neckar.geometry.AxisOrientationX
import it.neckar.geometry.AxisOrientationY
import it.neckar.geometry.Orientation
import it.neckar.open.annotations.HotPath
import it.neckar.open.provider.fastForEach
import it.neckar.open.unit.other.px
import kotlin.jvm.JvmOverloads

/**
 * Visualizes limits (as area with a border) horizontally or vertically
 *
 */
class LimitsLayer @JvmOverloads constructor(
  val configuration: Configuration,
  additionalConfiguration: Configuration.() -> Unit = {}
) : AbstractLayer() {

  constructor(
    limitsProvider: LimitsProvider,
    additionalConfiguration: Configuration.() -> Unit = {}
  ): this(Configuration(limitsProvider), additionalConfiguration)

  init {
    configuration.additionalConfiguration()
  }

  override val type: LayerType
    get() = LayerType.Content

  private val areaPainter = RectangleAreaPainter(snapXValues = false, snapYValues = false)

  @HotPath
  override fun paint(paintingContext: LayerPaintingContext) {
    areaPainter.apply {
      fill = configuration.fill
      borderColor = configuration.stroke
      borderWidth = configuration.strokeWidth
    }

    configuration.limitsProvider.fastForEach {
      when (configuration.orientation) {
        Orientation.Vertical -> {
          paintVertical(paintingContext, it, areaPainter)
        }

        Orientation.Horizontal -> {
          paintHorizontal(paintingContext, it, areaPainter)
        }
      }
    }
  }

  /**
   * Limits have horizontal borders:
   * ```
   * XXXXXXX
   * ━━━━━━━
   *
   * ━━━━━━━
   * XXXXXXX
   *```
   */
  @HotPath
  private fun paintVertical(paintingContext: LayerPaintingContext, limit: Limit, areaPainter: RectangleAreaPainter) {
    val gc = paintingContext.gc
    @Window val limitWindow = paintingContext.chartCalculator.domainRelative2windowY(limit.limit)

    fun paintLimitAtBottom() {
      areaPainter.borderSides = SidesSelection.onlyTop
      areaPainter.paintArea(gc, 0.0, limitWindow, gc.width, gc.height)
    }

    fun paintLimitAtTop() {
      areaPainter.borderSides = SidesSelection.onlyBottom
      areaPainter.paintArea(gc, 0.0, 0.0, gc.width, limitWindow)
    }

    when (limit) {
      is UpperLimit -> {
        when (paintingContext.chartState.axisOrientationY) {
          AxisOrientationY.OriginAtBottom -> paintLimitAtTop()
          AxisOrientationY.OriginAtTop -> paintLimitAtBottom()
        }
      }

      is LowerLimit -> {
        when (paintingContext.chartState.axisOrientationY) {
          AxisOrientationY.OriginAtBottom -> paintLimitAtBottom()
          AxisOrientationY.OriginAtTop -> paintLimitAtTop()
        }
      }
    }
  }


  /**
   * Limits have vertical borders:
   * ```
   *  X┃   ┃X
   *  X┃   ┃X
   *  X┃   ┃X
   *```
   */
  @HotPath
  private fun paintHorizontal(paintingContext: LayerPaintingContext, limit: Limit, areaPainter: RectangleAreaPainter) {
    val gc = paintingContext.gc
    @Window val limitWindow = paintingContext.chartCalculator.domainRelative2windowX(limit.limit)

    fun paintLimitAtLeft() {
      areaPainter.borderSides = SidesSelection.onlyRight
      areaPainter.paintArea(gc, 0.0, 0.0, limitWindow, gc.height)
    }

    fun paintLimitAtRight() {
      areaPainter.borderSides = SidesSelection.onlyLeft
      areaPainter.paintArea(gc, limitWindow, 0.0, gc.width, gc.height)
    }

    when (limit) {
      is LowerLimit -> {
        when (paintingContext.chartState.axisOrientationX) {
          AxisOrientationX.OriginAtLeft -> paintLimitAtLeft()
          AxisOrientationX.OriginAtRight -> paintLimitAtRight()
        }
      }

      is UpperLimit -> {
        when (paintingContext.chartState.axisOrientationX) {
          AxisOrientationX.OriginAtLeft -> paintLimitAtRight()
          AxisOrientationX.OriginAtRight -> paintLimitAtLeft()
        }
      }
    }
  }

  @ConfigurationDsl
  open class Configuration(
    /**
     * Provides the limits
     */
    val limitsProvider: LimitsProvider
  ) {
    /**
     * The color for the lines
     */
    var stroke: ColorProviderNullable = Color.gray

    /**
     * The width of the stroke
     */
    var strokeWidth: @px Double = 1.0

    /**
     * The color for the area
     */
    var fill: ColorProviderNullable = Color.silver

    /**
     * The orientation of this layer:
     *  * [Orientation.Vertical]: the limits are drawn horizontally
     *  * [Orientation.Horizontal]: the limits are drawn vertically
     */
    var orientation: Orientation = Orientation.Vertical
  }
}

/**
 * Describes limits
 */
sealed class Limit(@DomainRelative val limit: Double)

/**
 * An upper limit
 */
class UpperLimit(@DomainRelative limit: Double) : Limit(limit)

/**
 * A lower limit
 */
class LowerLimit(@DomainRelative limit: Double) : Limit(limit)
