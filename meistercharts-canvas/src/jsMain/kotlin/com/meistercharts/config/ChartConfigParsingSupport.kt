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
package com.meistercharts.config

import com.meistercharts.canvas.ChartSupport
import com.meistercharts.js.MeisterChartClasses
import com.meistercharts.js.MeisterchartJS
import it.neckar.open.forEach
import it.neckar.commons.kotlin.js.config.JsonScriptTagSupport
import it.neckar.logging.Logger
import it.neckar.logging.LoggerFactory
import it.neckar.logging.debug
import it.neckar.logging.trace
import it.neckar.open.kotlin.serializers.JsonFormat
import kotlinx.serialization.json.Json
import org.w3c.dom.HTMLElement
import org.w3c.dom.HTMLScriptElement

/**
 * Supports parsing of JSON data from script tags
 */
class ChartConfigParsingSupport(
  /**
   * The JSON parser used to parse the JSON data
   */
  json: Json = JsonFormat.Wire,
) {

  val jsonScriptTagSupport: JsonScriptTagSupport = JsonScriptTagSupport(json)

  /**
   * Parses the JSON data from a script tag with the given id.
   *
   * This can be used to find script tags that might be anywhere in the document.
   */
  inline fun <reified T> parseChartsConfig(id: String): T {
    return jsonScriptTagSupport.parseTagById(id)
  }

  /**
   * Returns the configuration for the chart represented by the provided [chartSupport].
   *
   * This method can be used to find the (first) script tag within the canvas holder with the class [MeisterChartClasses.Config]
   */
  inline fun <reified T> parseChartsConfig(chartSupport: ChartSupport): T {
    val jsonContent = getJsonContent(chartSupport)
    return jsonScriptTagSupport.decode(jsonContent)
  }

  /**
   * Returns the JSON configuration (unparsed) for the chart represented by the provided [chartSupport].
   */
  fun getJsonContent(chartSupport: ChartSupport): String {
    val meisterchart = chartSupport.meisterchart as MeisterchartJS
    logger.debug { "Looking for configuration script tag under ${meisterchart.holder}" }

    meisterchart.holder.childNodes.forEach {
      when (it) {
        is HTMLElement -> {
        }

        else -> {
          logger.trace { "Not a HTML element: $it" }
        }
      }

      logger.trace { "Found a child node: $it NodeName: [${it.nodeName}] ${it::class}" }

      if (it.nodeName == "SCRIPT") {
        val scriptElement = it as HTMLScriptElement
        require(scriptElement.type == "application/json") { "The script element must have the type 'application/json'" }
        require(scriptElement.className.contains(MeisterChartClasses.Config)) { "The script element must have the class '${MeisterChartClasses.Config}'" }

        return scriptElement.text

      } else {
        logger.trace { "Not a script tag: ${it.nodeName}" }
      }
    }

    throw IllegalStateException("No script tag found for chart with id [${chartSupport.chartId}]")
  }

  companion object {
    private val logger: Logger = LoggerFactory.getLogger("com.meistercharts.config.ChartConfigParsingSupport")
  }
}
