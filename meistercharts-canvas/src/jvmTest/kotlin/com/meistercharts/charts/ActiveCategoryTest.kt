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

import assertk.*
import assertk.assertions.*
import com.meistercharts.Meistercharts
import com.meistercharts.algorithms.layers.DefaultCategoryLayouter
import com.meistercharts.algorithms.layers.TooltipInteractionLayer
import com.meistercharts.algorithms.layers.zoomedPaintingContext
import com.meistercharts.canvas.mock.MockChartFactory
import com.meistercharts.charts.bullet.BulletChartGestalt
import com.meistercharts.model.category.Category
import com.meistercharts.model.category.CategoryIndex
import com.meistercharts.model.category.CategorySeriesModel
import com.meistercharts.model.category.DefaultCategorySeriesModel
import com.meistercharts.model.category.DefaultSeries
import it.neckar.events.MouseMoveEvent
import it.neckar.geometry.Coordinates
import it.neckar.open.i18n.TextKey
import it.neckar.open.provider.DoublesProvider
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/**
 * The mouse rests at x = 210 above the last of four categories, see [zoomedPaintingContext].
 */
class ActiveCategoryTest {
  private val previousFactory = Meistercharts.meisterchartFactory
  private val paintingContext = zoomedPaintingContext()

  @BeforeEach
  fun setUp() {
    Meistercharts.meisterchartFactory = MockChartFactory
  }

  @AfterEach
  fun tearDown() {
    paintingContext.chartSupport.dispose()
    Meistercharts.meisterchartFactory = previousFactory
  }

  @Test
  fun `the category below the mouse is no longer active in a grouped bar chart with fewer categories`() {
    val gestalt = hoveredBarChart()

    gestalt.configuration.categorySeriesModel = model(3)
    assertThat(gestalt.activeCategoryIndexOrNull).isNull()

    gestalt.configuration.categorySeriesModel = model(4)
    assertThat(gestalt.activeCategoryIndexOrNull).isEqualTo(CategoryIndex(3))
  }

  @Test
  fun `the category below the mouse is no longer active in a line chart with fewer categories`() {
    val gestalt = hoveredLineChart()

    gestalt.configuration.categorySeriesModel = model(3)

    assertThat(gestalt.activeCategoryIndexOrNull).isNull()
  }

  @Test
  fun `the category below the mouse is no longer active in a bullet chart with fewer categories`() {
    val gestalt = hoveredBulletChart()

    gestalt.configuration.currentValues = DoublesProvider.forValues(1.0, 2.0, 3.0)

    assertThat(gestalt.configuration.activeCategoryIndexOrNull).isNull()
  }

  @Test
  fun `the mouse leaving resets a category the model has lost for the moment`() {
    val bars = hoveredBarChart()
    bars.configuration.categorySeriesModel = model(3)
    bars.toolbarInteractionLayer.leaveCanvas()
    bars.configuration.categorySeriesModel = model(4)
    assertThat(bars.activeCategoryIndexOrNull).isNull()

    val lines = hoveredLineChart()
    lines.configuration.categorySeriesModel = model(3)
    lines.tooltipInteractionLayer.leaveCanvas()
    lines.configuration.categorySeriesModel = model(4)
    assertThat(lines.activeCategoryIndexOrNull).isNull()

    val bullets = hoveredBulletChart()
    bullets.configuration.currentValues = DoublesProvider.forValues(1.0, 2.0, 3.0)
    bullets.toolbarInteractionLayer.leaveCanvas()
    bullets.configuration.currentValues = DoublesProvider.forValues(1.0, 2.0, 3.0, 4.0)
    assertThat(bullets.configuration.activeCategoryIndexOrNull).isNull()
  }

  @Test
  fun `no category stays active once the tooltips are switched off`() {
    val bars = hoveredBarChart()
    bars.configuration.showTooltip = false
    assertThat(bars.activeCategoryIndexOrNull).isNull()

    val lines = hoveredLineChart()
    lines.configuration.showTooltip = false
    assertThat(lines.activeCategoryIndexOrNull).isNull()

    val bullets = hoveredBulletChart()
    bullets.configuration.showTooltips = false
    assertThat(bullets.configuration.activeCategoryIndexOrNull).isNull()
  }

  @Test
  fun `the tooltips can be switched off at the creation`() {
    assertThat(BarChartGroupedGestalt { showTooltip = false }.configuration.showTooltip).isFalse()
    assertThat(CategoryLineChartGestalt { showTooltip = false }.configuration.showTooltip).isFalse()
    assertThat(BulletChartGestalt { showTooltips = false }.configuration.showTooltips).isFalse()
  }

  private fun hoveredBarChart(): BarChartGroupedGestalt {
    val gestalt = BarChartGroupedGestalt(model(4))
    gestalt.categoryLayer.configuration.layoutCalculator = DefaultCategoryLayouter()
    gestalt.categoryLayer.layout(paintingContext)

    gestalt.toolbarInteractionLayer.moveMouse()
    assertThat(gestalt.activeCategoryIndexOrNull).isEqualTo(CategoryIndex(3))
    return gestalt
  }

  private fun hoveredLineChart(): CategoryLineChartGestalt {
    val gestalt = CategoryLineChartGestalt(model(4))
    gestalt.categoryLinesLayer.layout(paintingContext)

    gestalt.tooltipInteractionLayer.moveMouse()
    assertThat(gestalt.activeCategoryIndexOrNull).isEqualTo(CategoryIndex(3))
    return gestalt
  }

  private fun hoveredBulletChart(): BulletChartGestalt {
    val gestalt = BulletChartGestalt(DoublesProvider.forValues(1.0, 2.0, 3.0, 4.0))
    gestalt.categoryLayer.configuration.layoutCalculator = DefaultCategoryLayouter()
    gestalt.categoryLayer.layout(paintingContext)

    gestalt.toolbarInteractionLayer.moveMouse()
    assertThat(gestalt.configuration.activeCategoryIndexOrNull).isEqualTo(CategoryIndex(3))
    return gestalt
  }

  private fun TooltipInteractionLayer<CategoryIndex>.moveMouse() {
    val _ = mouseEventHandler.onMove(MouseMoveEvent(1.0, Coordinates(210.0, 0.0)), paintingContext.chartSupport)
  }

  private fun TooltipInteractionLayer<CategoryIndex>.leaveCanvas() {
    val _ = mouseEventHandler.onMove(MouseMoveEvent(2.0, null), paintingContext.chartSupport)
  }

  private fun model(numberOfCategories: Int): CategorySeriesModel = DefaultCategorySeriesModel(
    List(numberOfCategories) { Category(TextKey.simple("category $it")) },
    listOf(DefaultSeries("series", List(numberOfCategories) { it.toDouble() })),
  )
}
