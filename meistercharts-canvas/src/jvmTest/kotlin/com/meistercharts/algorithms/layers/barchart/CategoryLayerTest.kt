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
package com.meistercharts.algorithms.layers.barchart

import assertk.*
import assertk.assertions.*
import com.meistercharts.algorithms.layers.LayerPaintingContext
import com.meistercharts.algorithms.layers.zoomedPaintingContext
import com.meistercharts.canvas.mock.RectangleRecordingContext
import com.meistercharts.model.Insets
import com.meistercharts.model.category.Category
import com.meistercharts.model.category.CategoryIndex
import com.meistercharts.model.category.CategoryModel
import com.meistercharts.model.category.DefaultCategorySeriesModel
import it.neckar.geometry.Orientation
import it.neckar.geometry.Rectangle
import it.neckar.open.i18n.TextKey
import org.junit.jupiter.api.Test

/**
 * The content area reaches from -100 to 300 in the window of 300 px, see [zoomedPaintingContext].
 */
class CategoryLayerTest {
  private val gc = RectangleRecordingContext()
  private val paintingContext = zoomedPaintingContext(gc)
  private val painter = RecordingCategoryPainter()

  @Test
  fun `vertical bars are painted at the horizontal centers of their categories`() {
    paint(layer(4, CategoryChartOrientation.VerticalLeft))

    assertThat(painter.layouts).containsExactly(100.0 to Orientation.Vertical)
    assertThat(painter.painted).containsExactly(
      "vertical 0 of 100.0 at -50.0, 0.0",
      "vertical 1 of 100.0 at 50.0, 0.0",
      "vertical 2 of 100.0 at 150.0, 0.0",
      "vertical 3 of 100.0 at 250.0, 0.0, last",
    )
  }

  @Test
  fun `horizontal bars are painted at the vertical centers of their categories`() {
    paint(layer(4, CategoryChartOrientation.HorizontalTop))

    assertThat(painter.layouts).containsExactly(100.0 to Orientation.Horizontal)
    assertThat(painter.painted).containsExactly(
      "horizontal 0 of 100.0 at 0.0, -50.0",
      "horizontal 1 of 100.0 at 0.0, 50.0",
      "horizontal 2 of 100.0 at 0.0, 150.0",
      "horizontal 3 of 100.0 at 0.0, 250.0, last",
    )
  }

  @Test
  fun `a category whose center lies behind the content area is not painted`() {
    //40 px is the minimum size: 12 categories need 480 px of the 400 px
    listOf(CategoryChartOrientation.VerticalLeft, CategoryChartOrientation.HorizontalTop).forEach { orientation ->
      painter.painted.clear()
      paint(layer(12, orientation) { activeCategoryIndex = CategoryIndex(10) })

      assertThat(painter.painted, name = orientation.name).hasSize(10)
      assertThat(gc.filledRectangles, name = orientation.name).isEmpty()
    }
  }

  @Test
  fun `the background of the active category fills the content viewport`() {
    paintingContext.chartSupport.rootChartState.contentViewportMargin = Insets.of(10.0, 20.0, 30.0, 40.0)

    paint(layer(4, CategoryChartOrientation.VerticalLeft) { activeCategoryIndex = CategoryIndex(2) })
    paint(layer(4, CategoryChartOrientation.HorizontalTop) {
      activeCategoryIndex = CategoryIndex(2)
      activeCategoryBackgroundSize = { it / 2.0 }
    })

    assertThat(gc.filledRectangles).containsExactly(Rectangle(100.0, 10.0, 100.0, 260.0), Rectangle(40.0, 125.0, 240.0, 50.0))
  }

  private fun paint(layer: CategoryLayer<CategoryModel>) {
    layer.layout(paintingContext)
    layer.paint(paintingContext)
  }

  private fun layer(numberOfCategories: Int, orientation: CategoryChartOrientation, additionalConfiguration: CategoryLayer.Configuration<CategoryModel>.() -> Unit = {}): CategoryLayer<CategoryModel> {
    val model = DefaultCategorySeriesModel(List(numberOfCategories) { Category(TextKey.simple("category $it")) }, emptyList())
    return CategoryLayer({ model }) {
      this.orientation = orientation
      categoryPainter = painter
      additionalConfiguration()
    }
  }

  /**
   * Records the calls with the translation of the canvas
   */
  private class RecordingCategoryPainter : CategoryPainter<CategoryModel> {
    val layouts: MutableList<Pair<Double, Orientation>> = mutableListOf()
    val painted: MutableList<String> = mutableListOf()

    override fun paintingVariables(): CategoryPainterPaintingVariables = error("not expected")

    override fun layout(paintingContext: LayerPaintingContext, categorySize: Double, categoryModel: CategoryModel, categoryOrientation: Orientation) {
      layouts.add(categorySize to categoryOrientation)
    }

    override fun paintCategoryVertical(paintingContext: LayerPaintingContext, categoryWidth: Double, categoryIndex: CategoryIndex, isLast: Boolean, categoryModel: CategoryModel) {
      record("vertical", paintingContext, categoryWidth, categoryIndex, isLast)
    }

    override fun paintCategoryHorizontal(paintingContext: LayerPaintingContext, categoryHeight: Double, categoryIndex: CategoryIndex, isLast: Boolean, categoryModel: CategoryModel) {
      record("horizontal", paintingContext, categoryHeight, categoryIndex, isLast)
    }

    private fun record(direction: String, paintingContext: LayerPaintingContext, size: Double, categoryIndex: CategoryIndex, isLast: Boolean) {
      val gc = paintingContext.gc
      painted.add("$direction ${categoryIndex.value} of $size at ${gc.translationX}, ${gc.translationY}${if (isLast) ", last" else ""}")
    }
  }
}
