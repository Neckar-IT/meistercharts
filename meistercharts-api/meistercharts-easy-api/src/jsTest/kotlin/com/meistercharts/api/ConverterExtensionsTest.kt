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
package com.meistercharts.api

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import assertk.assertions.isSameInstanceAs
import assertk.assertions.isTrue
import com.meistercharts.algorithms.layers.LayerPaintingContext
import com.meistercharts.algorithms.layers.axis.ConstantTicksProvider
import com.meistercharts.algorithms.layers.axis.TickProvider
import com.meistercharts.algorithms.layers.axis.ValueAxisLayer
import com.meistercharts.algorithms.layers.axis.withMaxNumberOfTicks
import com.meistercharts.algorithms.layers.barchart.CategoryAxisLayer
import com.meistercharts.algorithms.layers.barchart.DefaultCategoryAxisLabelPainter
import com.meistercharts.algorithms.layers.barchart.GreedyCategoryAxisLabelPainter
import com.meistercharts.axis.AxisEndConfiguration
import com.meistercharts.canvas.paintable.Paintable
import com.meistercharts.color.Color
import com.meistercharts.font.FontFamily
import com.meistercharts.font.FontSize
import com.meistercharts.font.FontWeight
import com.meistercharts.font.GenericFontFamily
import com.meistercharts.model.category.CategoryIndex
import it.neckar.open.charting.api.sanitizing.SanitizingFailedException
import it.neckar.open.provider.MultiProvider
import it.neckar.open.provider.SizedProvider1
import kotlin.test.Test
import com.meistercharts.font.FontStyle as ModelFontStyle
import com.meistercharts.model.Insets as ModelInsets
import it.neckar.geometry.Size as ModelSize

/**
 * The styles are plain objects as a JavaScript caller passes them: an enum value is its name.
 */
class ConverterExtensionsTest {
  private val configuration = ValueAxisLayer.Configuration()

  @Test
  fun aLaterStyleRaisesTheMaximumTickCount() {
    configuration.applyValueAxisStyle(js("({ maxTickCount: 3 })").unsafeCast<ValueAxisStyle>())
    assertThat(ticksFrom0To100()).containsExactly(0.0, 50.0, 100.0)

    configuration.applyValueAxisStyle(js("({ maxTickCount: 11 })").unsafeCast<ValueAxisStyle>())
    assertThat(ticksFrom0To100()).containsExactly(0.0, 10.0, 20.0, 30.0, 40.0, 50.0, 60.0, 70.0, 80.0, 90.0, 100.0)
  }

  @Test
  fun aStyleRaisesTheMaximumTickCountOfTheChart() {
    configuration.ticks = TickProvider.linear.withMaxNumberOfTicks(3)

    configuration.applyValueAxisStyle(js("({ maxTickCount: 11 })").unsafeCast<ValueAxisStyle>())

    assertThat(ticksFrom0To100().size).isEqualTo(11)
  }

  @Test
  fun aStyleWithoutMaximumTickCountKeepsTheEarlierOne() {
    configuration.applyValueAxisStyle(js("({ maxTickCount: 3 })").unsafeCast<ValueAxisStyle>())

    configuration.applyValueAxisStyle(js("({ axisSize: 80 })").unsafeCast<ValueAxisStyle>())

    assertThat(ticksFrom0To100()).containsExactly(0.0, 50.0, 100.0)
  }

  @Test
  fun thePresentationTypeDefaultShowsAllTicksAgainAfterOnly0() {
    configuration.applyValueAxisStyle(js("({ presentationType: 'Only0', maxTickCount: 3 })").unsafeCast<ValueAxisStyle>())
    assertThat(ticksFrom0To100()).containsExactly(0.0)

    configuration.applyValueAxisStyle(js("({ presentationType: 'Default' })").unsafeCast<ValueAxisStyle>())
    assertThat(ticksFrom0To100()).containsExactly(0.0, 50.0, 100.0)
  }

  @Test
  fun thePresentationTypeDefaultKeepsTheLogarithmicTicks() {
    configuration.ticks = TickProvider.logarithmic

    configuration.applyValueAxisStyle(js("({ presentationType: 'Default' })").unsafeCast<ValueAxisStyle>())
    assertThat(configuration.ticks).isSameInstanceAs(TickProvider.logarithmic)
  }

  @Test
  fun thePresentationTypeOnly0WithoutMaximumTickCountShowsOnly0() {
    configuration.applyValueAxisStyle(js("({ presentationType: 'Only0' })").unsafeCast<ValueAxisStyle>())

    assertThat(configuration.ticks).isSameInstanceAs(ConstantTicksProvider.only0)
  }

  @Test
  fun anUnknownPresentationTypeIsRefused() {
    assertFailure { configuration.applyValueAxisStyle(js("({ presentationType: 'Only1' })").unsafeCast<ValueAxisStyle>()) }
      .isInstanceOf(SanitizingFailedException::class)
  }

  @Test
  fun theIconsOfTheCategoryAxisSurviveEveryChangeOfTheJustification() {
    val axis = CategoryAxisLayer.Configuration(labelsProvider = SizedProvider1.empty(), layoutProvider = { null })
    val images = MultiProvider<CategoryIndex, Paintable?> { null }
    axis.axisLabelPainter.setImagesProvider(images)
    axis.applyCategoryAxisStyle(js("({ iconSize: 48 })").unsafeCast<CategoryAxisStyle>())

    axis.applyCategoryAxisStyle(js("({ justifyTickContent: 'SpaceGreedily' })").unsafeCast<CategoryAxisStyle>())
    val greedy = (axis.axisLabelPainter as GreedyCategoryAxisLabelPainter).style
    assertThat(greedy.imageSize).isEqualTo(ModelSize(48.0, 48.0))
    assertThat(greedy.imagesProvider).isSameInstanceAs(images)

    axis.applyCategoryAxisStyle(js("({ justifyTickContent: 'SpaceEvenly' })").unsafeCast<CategoryAxisStyle>())
    val even = (axis.axisLabelPainter as DefaultCategoryAxisLabelPainter).style
    assertThat(even.imageSize).isEqualTo(ModelSize(48.0, 48.0))
    assertThat(even.imagesProvider).isSameInstanceAs(images)

    axis.applyCategoryAxisStyle(js("({ justifyTickContent: 'SpaceGreedilyPreferRoundIndices' })").unsafeCast<CategoryAxisStyle>())
    val preferringRoundIndices = (axis.axisLabelPainter as GreedyCategoryAxisLabelPainter).style
    assertThat(preferringRoundIndices.imageSize).isEqualTo(ModelSize(48.0, 48.0))
    assertThat(preferringRoundIndices.imagesProvider).isSameInstanceAs(images)
  }

  @Test
  fun emptyBoxStylesChangeNeitherBoxesNorTextColors() {
    assertThat(toBoxStyles<Any>(emptyArray())).isNull()
    assertThat(toColors<Any>(emptyArray())).isNull()
  }

  @Test
  fun theBoxStylesStartAgainAtTheirEnd() {
    val styles = js("([{ backgroundColor: 'red', color: 'blue' }, { padding: { top: 3 } }])").unsafeCast<Array<BoxStyle>>()

    val boxes = checkNotNull(toBoxStyles<Any>(styles))
    val colors = checkNotNull(toColors<Any>(styles))

    assertThat(List(3) { boxes.valueAt(it).fill?.invoke() }).containsExactly(Color.unparsed("red"), null, Color.unparsed("red"))
    assertThat(List(2) { boxes.valueAt(it).padding }).containsExactly(ModelInsets(5.0, 7.0, 5.0, 7.0), ModelInsets(3.0, 0.0, 0.0, 0.0))
    assertThat(List(3) { colors.valueAt(it) }).containsExactly(Color.unparsed("blue"), Color.white(), Color.unparsed("blue"))
  }

  @Test
  fun aFontStyleSetsOnlyWhatItNames() {
    val font = js("({ family: 'Open Sans, Arial, sans-serif', style: 'italic', size: 14, weight: 700 })").unsafeCast<FontStyle>().toFontDescriptorFragment()

    assertThat(font.families).isEqualTo(listOf(FontFamily("Open Sans"), FontFamily("Arial")))
    assertThat(font.genericFamily).isEqualTo(GenericFontFamily.SansSerif)
    assertThat(font.style).isEqualTo(ModelFontStyle.Italic)
    assertThat(font.size).isEqualTo(FontSize(14.0))
    assertThat(font.weight).isEqualTo(FontWeight(700))
    assertThat(js("({ style: 'unknown' })").unsafeCast<FontStyle>().toFontDescriptorFragment().isEmpty()).isTrue()
    assertThat((null as FontStyle?).toFontDescriptorFragment().isEmpty()).isTrue()
  }

  @Test
  fun everySamplingPeriodOfTheApiKeepsItsMeaningInBothDirections() {
    SamplingPeriod.entries.forEach { period ->
      val model = js("(function(name) { return name })")(period.name).unsafeCast<SamplingPeriod>().toModel()

      assertThat(model.name).isEqualTo(period.name)
      assertThat(model.toJs()).isEqualTo(period)
    }
  }

  @Test
  fun aThresholdLabelIsSplitIntoLines() {
    val thresholds = js("([{ value: 7, label: 'Max\\n7' }, { value: 3 }])").unsafeCast<Array<Threshold>>()

    val values = thresholds.toThresholdValuesProvider()

    assertThat(List(values.size()) { values.valueAt(it) }).containsExactly(7.0, 3.0)
    assertThat(List(2) { thresholds.toThresholdLabelsProvider().valueAt(it, js("({})").unsafeCast<LayerPaintingContext>()) }).containsExactly(listOf("Max", "7"), emptyList<String>())
    assertThat((null as Array<Threshold>?).toThresholdValuesProvider().size()).isEqualTo(0)
  }

  private fun ticksFrom0To100(): List<Double> {
    return configuration.ticks.getTicks(0.0, 100.0, maxTickCount = 100, minTickDistance = 10.0, axisEndConfiguration = AxisEndConfiguration.Default).toList()
  }
}
