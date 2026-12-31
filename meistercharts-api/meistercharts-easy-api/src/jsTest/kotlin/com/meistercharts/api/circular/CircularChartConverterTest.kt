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

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import com.meistercharts.color.Color
import it.neckar.open.i18n.TextKey
import kotlin.test.Test

class CircularChartConverterTest {
  @Test
  fun everySegmentKeepsItsCaptionAndColorBehindOneWithoutValue() {
    val data = js(
      """({ segments: [
        { value: 10, caption: 'Solar', color: '#ff0000' },
        { caption: 'Wind', color: '#00ff00', icon: 'https://example.com/wind.png' },
        { value: 30, caption: 'Grid', color: '#0000ff' }
      ] })"""
    ).unsafeCast<CircularChartData>()

    val values = CircularChartConverter.toValues(data)
    assertThat(values).containsExactly(10.0, 30.0)

    val labels = CircularChartConverter.toSegmentsLabelProvider(data)
    assertThat(values.indices.map { labels.valueAt(it) }).containsExactly(TextKey.simple("Solar"), TextKey.simple("Grid"))

    val colors = CircularChartConverter.toSegmentsColorProvider(data)
    assertThat(values.indices.map { colors.valueAt(it) }).containsExactly(Color.web("#ff0000"), Color.web("#0000ff"))

    val images = CircularChartConverter.toSegmentsImageProvider(data)
    assertThat(values.indices.map { images.valueAt(it) }).containsExactly(null, null)
  }

  @Test
  fun aSegmentWithoutCaptionAndColorShowsAQuestionMarkInSilver() {
    val data = js("({ segments: [{ value: 10 }] })").unsafeCast<CircularChartData>()

    assertThat(CircularChartConverter.toSegmentsLabelProvider(data).valueAt(0)).isEqualTo(TextKey.simple("?"))
    assertThat(CircularChartConverter.toSegmentsColorProvider(data).valueAt(0)).isEqualTo(Color.silver())
  }

  @Test
  fun dataWithoutSegmentsHasNoValues() {
    assertThat(CircularChartConverter.toValues(js("({})").unsafeCast<CircularChartData>())).isEmpty()
  }
}
