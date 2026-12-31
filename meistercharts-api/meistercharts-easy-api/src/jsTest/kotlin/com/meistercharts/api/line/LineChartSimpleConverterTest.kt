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
package com.meistercharts.api.line

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isSameInstanceAs
import com.meistercharts.algorithms.painter.DirectLinePainter
import com.meistercharts.algorithms.painter.SplineLinePainter
import com.meistercharts.model.category.SeriesIndex
import com.meistercharts.painter.CategoryLinePainter
import com.meistercharts.painter.DelegatingCategoryLinePainter
import com.meistercharts.painter.NoLinePainter
import com.meistercharts.painter.emptyCategoryLinePainter
import it.neckar.open.provider.MultiProvider
import kotlin.test.Test

/**
 * The styles are plain objects as a JavaScript caller passes them: an enum value is its name.
 */
class LineChartSimpleConverterTest {
  @Test
  fun thePointConnectionTypeSelectsTheLinePainter() {
    val lineStyles = js(
      """([
        { lineStyle: { type: 'Continuous' } },
        { lineStyle: { type: 'Dotted' }, pointConnectionType: 'Direct' },
        { lineStyle: { type: 'Continuous' }, pointConnectionType: 'Spline' }
      ])"""
    ).unsafeCast<Array<LineChartLineStyle?>>()

    assertThat(linePaintersOf(lineStyles)).containsExactly(DirectLinePainter::class, DirectLinePainter::class, SplineLinePainter::class)
  }

  @Test
  fun aLineOfTypeNoneIsNotPaintedWhateverConnectsItsPoints() {
    val lineStyles = js(
      """([
        { lineStyle: { type: 'None' } },
        { lineStyle: { type: 'None' }, pointConnectionType: 'Direct' },
        { lineStyle: { type: 'None' }, pointConnectionType: 'Spline' }
      ])"""
    ).unsafeCast<Array<LineChartLineStyle?>>()

    assertThat(linePaintersOf(lineStyles)).containsExactly(NoLinePainter::class, NoLinePainter::class, NoLinePainter::class)
  }

  @Test
  fun noLineStylesPaintNoLine() {
    assertThat(linePaintersFor(emptyArray()).valueAt(0)).isSameInstanceAs(emptyCategoryLinePainter)
  }

  private fun linePaintersOf(lineStyles: Array<LineChartLineStyle?>) = lineStyles.indices.map { index ->
    (linePaintersFor(lineStyles).valueAt(index) as DelegatingCategoryLinePainter).delegate::class
  }

  /** The line painters a line chart uses for [lineStyles], built in the two steps of `CategoryLineChartGestalt.applyStyle`. */
  private fun linePaintersFor(lineStyles: Array<LineChartLineStyle?>): MultiProvider<SeriesIndex, CategoryLinePainter> {
    return LineChartSimpleConverter.toLinePainters(LineChartSimpleConverter.toLinePainters(lineStyles), lineStyles)
  }
}
