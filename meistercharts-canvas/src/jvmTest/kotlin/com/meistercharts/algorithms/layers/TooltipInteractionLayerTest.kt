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
import com.meistercharts.algorithms.layout.BoxLayoutCalculator
import com.meistercharts.algorithms.layout.LayoutDirection
import com.meistercharts.events.EventConsumption
import com.meistercharts.model.category.CategoryIndex
import it.neckar.events.KeyCode
import it.neckar.events.KeyDownEvent
import it.neckar.events.KeyStroke
import it.neckar.events.MouseMoveEvent
import it.neckar.events.Touch
import it.neckar.events.TouchId
import it.neckar.events.TouchStartEvent
import it.neckar.geometry.Coordinates
import it.neckar.geometry.Orientation
import org.junit.jupiter.api.Test

/**
 * The chart is zoomed, see [zoomedPaintingContext]. The boxes of 95 px have a gap of 5 px between them.
 */
class TooltipInteractionLayerTest {
  private val chartSupport = zoomedPaintingContext().chartSupport
  private val layout = BoxLayoutCalculator.layout(395.0, 4, LayoutDirection.LeftToRight, minBoxSize = 95.0, maxBoxSize = 95.0, gapSize = 5.0)

  private val selections = mutableListOf<CategoryIndex?>()

  @Test
  fun `the painted category below the mouse is selected`() {
    val layer = forCategories(Orientation.Horizontal)

    assertThat(layer.mouseEventHandler.onMove(MouseMoveEvent(1.0, Coordinates(94.0, 280.0)), chartSupport)).isEqualTo(EventConsumption.Ignored)
    val _ = layer.mouseEventHandler.onMove(MouseMoveEvent(1.0, Coordinates(101.0, 280.0)), chartSupport)

    assertThat(selections).containsExactly(CategoryIndex(1), CategoryIndex(2))
  }

  @Test
  fun `categories above each other are selected by the y value`() {
    val layer = forCategories(Orientation.Vertical)

    val _ = layer.mouseEventHandler.onMove(MouseMoveEvent(1.0, Coordinates(280.0, 94.0)), chartSupport)
    val _ = layer.mouseEventHandler.onMove(MouseMoveEvent(1.0, Coordinates(280.0, 101.0)), chartSupport)

    assertThat(selections).containsExactly(CategoryIndex(1), CategoryIndex(2))
  }

  @Test
  fun `the gap, a location beside the categories and a mouse outside the window select nothing`() {
    val layer = forCategories(Orientation.Horizontal)

    listOf(Coordinates(97.0, 0.0), Coordinates(299.0, 0.0), null).forEach {
      val _ = layer.mouseEventHandler.onMove(MouseMoveEvent(1.0, it), chartSupport)
    }

    assertThat(selections).containsExactly(null, null, null)
  }

  @Test
  fun `one finger selects, two fingers do not change the selection`() {
    val layer = forCategories(Orientation.Horizontal)
    val first = Touch(TouchId(1), Coordinates(150.0, 0.0))
    val second = Touch(TouchId(2), Coordinates(50.0, 0.0))

    listOf(listOf(first), listOf(first, second)).forEach { touches ->
      assertThat(layer.touchEventHandler.onStart(TouchStartEvent(1.0, touches, touches, touches), chartSupport)).isEqualTo(EventConsumption.Ignored)
    }

    assertThat(selections).containsExactly(CategoryIndex(2))
  }

  @Test
  fun `only escape clears the selection`() {
    val layer = forCategories(Orientation.Horizontal)

    assertThat(layer.keyEventHandler.onDown(KeyDownEvent(1.0, "A", KeyStroke(KeyCode('A'))), chartSupport)).isEqualTo(EventConsumption.Ignored)
    assertThat(selections).isEmpty()

    assertThat(layer.keyEventHandler.onDown(KeyDownEvent(1.0, "Escape", KeyStroke(KeyCode.Escape)), chartSupport)).isEqualTo(EventConsumption.Consumed)
    assertThat(selections).containsExactly(null)
  }

  @Test
  fun `a discrete data series is selected with the time below the mouse`() {
    val discreteSelections = mutableListOf<Pair<Double?, BoxIndex?>>()
    val layer = TooltipInteractionLayer.forDiscreteDataSeries({ layout }) { relativeTime, boxIndex, _ -> discreteSelections.add(relativeTime to boxIndex) }

    listOf(Coordinates(100.0, 94.0), Coordinates(200.0, 101.0), Coordinates(0.0, 97.0), null).forEach {
      val _ = layer.mouseEventHandler.onMove(MouseMoveEvent(1.0, it), chartSupport)
    }

    assertThat(discreteSelections).containsExactly(0.5 to BoxIndex(1), 0.75 to BoxIndex(2), 0.25 to null, null to null)
  }

  private fun forCategories(orientation: Orientation) = TooltipInteractionLayer.forCategories({ orientation }, { layout }) { selection, _ -> selections.add(selection) }
}
