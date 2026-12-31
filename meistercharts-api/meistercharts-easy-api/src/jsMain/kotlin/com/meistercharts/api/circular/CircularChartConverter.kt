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
package com.meistercharts.api.circular

import com.meistercharts.algorithms.layers.circular.CircularChartLegendLayer.CircleSegmentIndex
import com.meistercharts.algorithms.painter.UrlPaintable
import com.meistercharts.canvas.paintable.Paintable
import com.meistercharts.color.Color
import it.neckar.open.http.Url
import it.neckar.open.i18n.TextKey
import it.neckar.open.provider.MultiProvider

/**
 * Converts the circular chart data.
 *
 * A segment without value is left out of the values, colors, labels and images, so one index names the same segment in all of them.
 */
object CircularChartConverter {
  fun toSegmentsColorProvider(data: CircularChartData): MultiProvider<CircleSegmentIndex, Color> {
    val colors: List<Color> = data.segmentsWithValue().map { it.color?.let { color -> Color.web(color) } ?: Color.silver() }
    return MultiProvider.forListModulo(colors, Color.silver())
  }

  fun toSegmentsLabelProvider(data: CircularChartData): MultiProvider<CircleSegmentIndex, TextKey?> {
    return MultiProvider.forListOrNull(data.segmentsWithValue().map { TextKey.simple(it.caption ?: "?") })
  }

  fun toSegmentsImageProvider(data: CircularChartData): MultiProvider<CircleSegmentIndex, Paintable?> {
    return MultiProvider.forListOrNull(data.segmentsWithValue().map { it.icon?.let { icon -> UrlPaintable.naturalSize(Url.parse(icon)) } })
  }

  fun toValues(data: CircularChartData): List<Double> {
    return data.segmentsWithValue().mapNotNull { it.value }
  }

  private fun CircularChartData.segmentsWithValue(): List<CircularChartSegment> {
    return segments.orEmpty().filter { it.value != null }
  }
}
