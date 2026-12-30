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

import com.meistercharts.algorithms.painter.BinaryPainter
import com.meistercharts.annotations.DomainRelative
import com.meistercharts.canvas.ConfigurationDsl
import com.meistercharts.color.Color
import com.meistercharts.color.ColorProvider
import com.meistercharts.color.ColorProviderNullable
import com.meistercharts.range.BinaryValueRange
import it.neckar.open.annotations.HotPath
import it.neckar.open.kotlin.lang.asProvider
import it.neckar.open.provider.BooleanValuesProvider

/**
 * Paints a binary curve (0..1)
 */
class BinaryLayer(
  val configuration: Configuration,
  additionalConfiguration: Configuration.() -> Unit = {}
) : AbstractLayer() {

  constructor(
    valuesProvider: BooleanValuesProvider,
    additionalConfiguration: Configuration.() -> Unit = {}
  ): this(Configuration(valuesProvider), additionalConfiguration)

  init {
    configuration.additionalConfiguration()
  }

  override val type: LayerType = LayerType.Content

  /**
   * Reused across frames - reconfigured via [BinaryPainter.reset] in every [paint] call.
   */
  private val binaryPainter = BinaryPainter(false, false, 0.0, 0.0, 0.0)

  @HotPath
  override fun paint(paintingContext: LayerPaintingContext) {
    val gc = paintingContext.gc
    val chartCalculator = paintingContext.chartCalculator

    //Translate to the origin of the content area
    gc.translate(chartCalculator.contentAreaRelative2windowX(0.0), chartCalculator.contentAreaRelative2windowY(0.0))

    val baseLine = chartCalculator.domainRelative2zoomedY(0.0)

    val maxHeight = chartCalculator.contentAreaRelative2zoomedY(1.0)
    val maxWidth = chartCalculator.contentAreaRelative2zoomedX(1.0)

    binaryPainter.reset(baseLine, maxWidth, maxHeight)
    binaryPainter.also {
      it.lineWidth = configuration.lineWidth
      it.stroke = configuration.stroke
      it.shadow = configuration.shadow
      it.areaFill = configuration.areaFill
      it.shadowOffsetX = configuration.shadowOffset
      it.shadowOffsetY = configuration.shadowOffset
    }

    for (i in 0 until configuration.valuesProvider.size()) {
      val value = configuration.valuesProvider.valueAt(i)

      @DomainRelative val domainRelativeY = BinaryValueRange.toDomainRelative(value)
      val y = chartCalculator.domainRelative2zoomedY(domainRelativeY)

      binaryPainter.addCoordinate(gc, chartCalculator.domainRelative2zoomedX(0.1 * i), y)
    }

    binaryPainter.finish(gc)
  }

  @ConfigurationDsl
  class Configuration(
    val valuesProvider: BooleanValuesProvider
  ) {
    var lineWidth: Double = 5.0
    var stroke: ColorProvider = Color.rgba(10, 10, 10, 0.5).asProvider()
    var shadow: ColorProviderNullable = { null }
    var areaFill: ColorProviderNullable = { null }
    var shadowOffset: Double = 4.0
  }

}
