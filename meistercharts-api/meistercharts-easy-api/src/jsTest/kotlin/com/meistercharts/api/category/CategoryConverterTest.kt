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
package com.meistercharts.api.category

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import com.meistercharts.api.bullet.BulletChartConfiguration
import com.meistercharts.color.Color
import com.meistercharts.model.category.CategoryIndex
import com.meistercharts.model.category.CategorySeriesModel
import com.meistercharts.model.category.DefaultCategorySeriesModel
import com.meistercharts.model.category.SeriesIndex
import com.meistercharts.range.ValueRange
import it.neckar.open.i18n.TextKey
import kotlin.test.Test

/**
 * The data are plain objects as a JavaScript caller passes them.
 */
class CategoryConverterTest {
  @Test
  fun aSeriesHoldsTheValuesOfOneIndexOverAllCategories() {
    val data = js("({ categories: [{ label: 'A', values: [1, 2] }, { values: [3, 4] }] })").unsafeCast<CategoriesSeriesData>()

    val model = checkNotNull(CategoryConverter.toCategoryModel(data))

    assertThat(model.valuesBySeries()).containsExactly(listOf(1.0, 3.0), listOf(2.0, 4.0))
    assertThat(List(2) { (model as DefaultCategorySeriesModel).categoryAt(CategoryIndex(it)).name }).containsExactly(TextKey.simple("A"), TextKey.empty)
  }

  @Test
  fun aCategoryWithFewerValuesMissesTheOthers() {
    val data = js("({ categories: [{ values: [1] }, { values: [3, 4] }] })").unsafeCast<CategoriesSeriesData>()

    val model = checkNotNull(CategoryConverter.toCategoryModel(data))

    assertThat(model.valuesBySeries()).containsExactly(listOf(1.0, 3.0), listOf(Double.NaN, 4.0))
  }

  @Test
  fun theFirstCategoryWithoutValuesEndsTheCategories() {
    val data = js("({ categories: [{ values: [1] }, null, { values: [3, 4] }] })").unsafeCast<CategoriesSeriesData>()

    val model = checkNotNull(CategoryConverter.toCategoryModel(data))

    assertThat(model.valuesBySeries()).containsExactly(listOf(1.0))
  }

  @Test
  fun dataWithoutCategoriesChangeNothing() {
    assertThat(CategoryConverter.toCategoryModel(js("({})").unsafeCast<CategoriesSeriesData>())).isNull()
    assertThat(CategoryConverter.toCurrentValuesProvider(js("({})").unsafeCast<BulletChartConfiguration>())).isNull()
    assertThat(CategoryConverter.toAreaValueRangesProvider(js("({})").unsafeCast<BulletChartConfiguration>())).isNull()
  }

  @Test
  fun anAreaNeedsAStartBelowItsEnd() {
    val configuration = js(
      """({ categories: [
        { current: 5, barStart: 1, barEnd: 2 },
        { current: 6, barStart: 2, barEnd: 2 },
        { current: 7, barStart: 3, barEnd: 2 },
        { current: 8, barStart: NaN, barEnd: 2 },
        { current: 9, barStart: 1, barEnd: Infinity }
      ] })"""
    ).unsafeCast<BulletChartConfiguration>()

    val areas = checkNotNull(CategoryConverter.toAreaValueRangesProvider(configuration))
    val currentValues = checkNotNull(CategoryConverter.toCurrentValuesProvider(configuration))

    assertThat(List(5) { areas.valueAt(it) }).containsExactly(ValueRange.linear(1.0, 2.0), null, null, null, null)
    assertThat(List(currentValues.size()) { currentValues.valueAt(it) }).containsExactly(5.0, 6.0, 7.0, 8.0, 9.0)
  }

  @Test
  fun theColorsOfGroupsAndBarsStartAgainAtTheirEnd() {
    val provider = checkNotNull(CategoryConverter.toCategoryModelColorsProvider(arrayOf(arrayOf("red", "blue"), arrayOf("green"))))

    fun colorsOfGroup(category: Int) = List(3) { provider.color(CategoryIndex(category), SeriesIndex(it)) }

    val red = Color.unparsed("red")
    assertThat(colorsOfGroup(0)).containsExactly(red, Color.unparsed("blue"), red)
    assertThat(colorsOfGroup(1).distinct()).containsExactly(Color.unparsed("green"))
    assertThat(colorsOfGroup(2)).isEqualTo(colorsOfGroup(0))
  }

  @Test
  fun withoutAnyColorTheChartKeepsItsColors() {
    assertThat(CategoryConverter.toCategoryModelColorsProvider(null)).isNull()
    assertThat(CategoryConverter.toCategoryModelColorsProvider(arrayOf(null, arrayOf(null)))).isNull()
    assertThat(CategoryConverter.toCategoryColorProvider(null)).isNull()
    assertThat(CategoryConverter.toCategoryColorProvider(emptyArray())).isNull()
  }

  private fun CategorySeriesModel.valuesBySeries(): List<List<Double>> = List(numberOfSeries) { series ->
    List(numberOfCategories) { category -> valueAt(CategoryIndex(category), SeriesIndex(series)) }
  }
}
