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
import com.meistercharts.algorithms.layers.zoomedPaintingContext
import com.meistercharts.canvas.mock.MockChartFactory
import com.meistercharts.model.category.Category
import com.meistercharts.model.category.CategoryIndex
import com.meistercharts.model.category.DefaultCategorySeriesModel
import com.meistercharts.model.category.DefaultSeries
import it.neckar.events.MouseMoveEvent
import it.neckar.geometry.Coordinates
import it.neckar.open.i18n.TextKey
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/**
 * The chart is zoomed: the centers of the four categories lie at -50, 50, 150 and 250 in the window, see [zoomedPaintingContext].
 */
class CategoryCrossWireTest {
  private val previousFactory = Meistercharts.meisterchartFactory
  private val paintingContext = zoomedPaintingContext()

  private val model = DefaultCategorySeriesModel(
    List(4) { Category(TextKey.simple("category $it")) },
    listOf(DefaultSeries("series", listOf(1.0, 2.0, 3.0, 4.0))),
  )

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
  fun `the cross wire of a line chart stands at the category below the mouse`() {
    val gestalt = CategoryLineChartGestalt(model)
    gestalt.categoryLinesLayer.layout(paintingContext)

    val _ = gestalt.tooltipInteractionLayer.mouseEventHandler.onMove(MouseMoveEvent(1.0, Coordinates(110.0, 0.0)), paintingContext.chartSupport)

    assertThat(gestalt.activeCategoryIndexOrNull).isEqualTo(CategoryIndex(2))
    assertThat(gestalt.crossWireLineLayer.configuration.locationX(paintingContext)).isEqualTo(150.0)
  }

  @Test
  fun `the cross wire of a grouped bar chart stands beside the bars of the category below the mouse`() {
    val gestalt = BarChartGroupedGestalt(model)
    gestalt.categoryLayer.configuration.layoutCalculator = DefaultCategoryLayouter()
    gestalt.categoryLayer.configuration.activeCategoryBackgroundSize = { 20.0 }
    gestalt.categoryLayer.layout(paintingContext)

    val _ = gestalt.toolbarInteractionLayer.mouseEventHandler.onMove(MouseMoveEvent(1.0, Coordinates(10.0, 0.0)), paintingContext.chartSupport)
    assertThat(gestalt.activeCategoryIndexOrNull).isEqualTo(CategoryIndex(1))
    assertThat(gestalt.crossWireLayerVertical.configuration.locationX(paintingContext)).isEqualTo(60.0)

    //the labels need 150 px, right of the bars are only 140 px
    val _ = gestalt.toolbarInteractionLayer.mouseEventHandler.onMove(MouseMoveEvent(1.0, Coordinates(110.0, 0.0)), paintingContext.chartSupport)
    assertThat(gestalt.crossWireLayerVertical.configuration.locationX(paintingContext)).isEqualTo(140.0)
  }
}
