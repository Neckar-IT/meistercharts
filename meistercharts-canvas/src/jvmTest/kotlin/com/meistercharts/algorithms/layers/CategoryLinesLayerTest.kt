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

import assertk.*
import assertk.assertions.*
import com.meistercharts.algorithms.layout.BoxIndex
import com.meistercharts.canvas.CanvasRenderingContext
import com.meistercharts.canvas.whatsAt
import com.meistercharts.model.category.Category
import com.meistercharts.model.category.CategoryIndex
import com.meistercharts.model.category.CategorySeriesModel
import com.meistercharts.model.category.DefaultCategorySeriesModel
import com.meistercharts.model.category.DefaultSeries
import com.meistercharts.model.category.SeriesIndex
import com.meistercharts.painter.CategoryLinePainter
import com.meistercharts.painter.CategoryPointPainter
import com.meistercharts.range.ValueRange
import com.meistercharts.whatsat.ResultElementType
import com.meistercharts.whatsat.WhatsAtSupport
import it.neckar.geometry.Coordinates
import it.neckar.open.i18n.TextKey
import it.neckar.open.provider.MultiProvider
import org.junit.jupiter.api.Test

/**
 * The values are painted from top to bottom: the value 0 lies at -100, the value 10 at 300. See [zoomedPaintingContext].
 */
class CategoryLinesLayerTest {
  private val paintingContext = zoomedPaintingContext()

  private val lines = RecordingLinePainter()
  private val points = mutableListOf<Coordinates>()

  @Test
  fun `a line connects the values at the centers of the categories`() {
    paint(layer(model(0.0, 5.0, 10.0, 2.5)))

    val expected = listOf(Coordinates(-50.0, -100.0), Coordinates(50.0, 100.0), Coordinates(150.0, 300.0), Coordinates(250.0, 0.0))
    assertThat(lines.finished).containsExactly(expected)
    assertThat(points).isEqualTo(expected)
  }

  @Test
  fun `a missing value has no point and the line connects its neighbours`() {
    paint(layer(model(0.0, Double.NaN, 10.0, 2.5)))

    val expected = listOf(Coordinates(-50.0, -100.0), Coordinates(150.0, 300.0), Coordinates(250.0, 0.0))
    assertThat(lines.finished).containsExactly(expected)
    assertThat(points).isEqualTo(expected)
  }

  @Test
  fun `a value without a finite location interrupts the line and has no point`() {
    paint(layer(model(0.0, 5.0, Double.POSITIVE_INFINITY, 2.5)))

    assertThat(lines.finished).containsExactly(
      listOf(Coordinates(-50.0, -100.0), Coordinates(50.0, 100.0)),
      listOf(Coordinates(250.0, 0.0)),
    )
    assertThat(points).containsExactly(Coordinates(-50.0, -100.0), Coordinates(50.0, 100.0), Coordinates(250.0, 0.0))
  }

  @Test
  fun `every series has a line, a series without a point painter has no points`() {
    val twoSeries = model(listOf(0.0, 0.0, 0.0, 0.0), listOf(10.0, 10.0, 10.0, 10.0))
    paint(layer(twoSeries) {
      val pointsOfAll = pointPainters
      pointPainters = MultiProvider { index -> if (index == 1) pointsOfAll.valueAt(index) else null }
    })

    assertThat(lines.finished.map { line -> line.map { it.y }.distinct() }).containsExactly(listOf(-100.0), listOf(300.0))
    assertThat(points.map { it.y }).containsExactly(300.0, 300.0, 300.0, 300.0)
  }

  @Test
  fun `whatsAt names the painted category and the location of its values`() {
    paint(layer(model(listOf(0.0, 5.0, 10.0, 2.5), listOf(1.0, 10.0, 1.0, 1.0))))

    val elements = whatsAt(99.0)
    assertThat(elements.map { it.type }).containsExactly(ResultElementType.category, ResultElementType.pointOfInterest, ResultElementType.pointOfInterest)
    assertThat(elements.first().data).isEqualTo(BoxIndex(1))
    assertThat(elements.drop(1).map { it.location }).containsExactly(Coordinates(50.0, 100.0), Coordinates(50.0, 300.0))
    assertThat(elements.drop(1).map { it.value }).containsExactly(5.0, 10.0)

    assertThat(whatsAt(101.0).first().data).isEqualTo(BoxIndex(2))
  }

  @Test
  fun `whatsAt names a category without a value and nothing beside the categories`() {
    paint(layer(model(0.0, Double.NaN, 10.0, 2.5)))

    assertThat(whatsAt(50.0).map { it.type }).containsExactly(ResultElementType.category)
    assertThat(whatsAt(301.0)).isEmpty()
    assertThat(whatsAt(-101.0)).isEmpty()
  }

  private fun whatsAt(x: Double) = paintingContext.chartSupport.let { chartSupport ->
    chartSupport.whatsAt.whatsAt(Coordinates(x, 0.0), WhatsAtSupport.Exact, chartSupport)?.elements.orEmpty()
  }

  private fun paint(layer: CategoryLinesLayer) {
    layer.layout(paintingContext)
    layer.paint(paintingContext)
  }

  private fun layer(model: CategorySeriesModel, additionalConfiguration: CategoryLinesLayer.Configuration.() -> Unit = {}) = CategoryLinesLayer(model) {
    valueRange = ValueRange.linear(0.0, 10.0)
    linePainters = MultiProvider.always(lines)
    pointPainters = MultiProvider.always(CategoryPointPainter { _, x, y, _, _, _ -> points.add(Coordinates(x, y)) })
    additionalConfiguration()
  }

  private fun model(vararg values: Double): CategorySeriesModel = model(values.toList())

  private fun model(vararg series: List<Double>): CategorySeriesModel = DefaultCategorySeriesModel(
    List(4) { Category(TextKey.simple("category $it")) },
    series.map { DefaultSeries("series", it) },
  )

  /**
   * Records the coordinates between `begin` and `finish`
   */
  private class RecordingLinePainter : CategoryLinePainter {
    val finished: MutableList<List<Coordinates>> = mutableListOf()
    private val current: MutableList<Coordinates> = mutableListOf()

    override fun begin(gc: CanvasRenderingContext) {
      current.clear()
    }

    override fun addCoordinate(gc: CanvasRenderingContext, x: Double, y: Double, categoryIndex: CategoryIndex, seriesIndex: SeriesIndex, value: Double) {
      current.add(Coordinates(x, y))
    }

    override fun finish(gc: CanvasRenderingContext) {
      finished.add(current.toList())
    }
  }
}
