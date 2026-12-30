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
package com.meistercharts.algorithms.layers.toolbar

import assertk.*
import assertk.assertions.*
import com.meistercharts.canvas.MouseCursor
import com.meistercharts.canvas.mock.MockCanvasRenderingContext
import com.meistercharts.canvas.mock.MockLayerPaintingContext
import com.meistercharts.canvas.paintable.Button
import com.meistercharts.canvas.paintable.ButtonPriority
import com.meistercharts.canvas.saved
import com.meistercharts.events.EventConsumption
import it.neckar.events.MouseButton
import it.neckar.events.MouseDoubleClickEvent
import it.neckar.events.MouseDownEvent
import it.neckar.events.MouseDragEvent
import it.neckar.events.MouseMoveEvent
import it.neckar.events.MouseUpEvent
import it.neckar.geometry.Coordinates
import it.neckar.geometry.Direction
import it.neckar.geometry.Orientation
import it.neckar.geometry.Rectangle
import it.neckar.geometry.Size
import org.junit.jupiter.api.Test

class ToolbarLayerTest {
  private val paintingContext = MockLayerPaintingContext()
  private val chartSupport = paintingContext.chartSupport

  /**
   * Where each visible button has been painted, by its name
   */
  private val paintedAreas = mutableMapOf<String, Rectangle>()
  private val pressed = mutableListOf<String>()

  private val first = button("first")
  private val optional = button("optional", ButtonPriority.MayBeHidden)
  private val last = button("last")

  private val layer = ToolbarLayer(listOf(first, optional, last))

  @Test
  fun `the buttons stand in a row at the center of the upper edge`() {
    showOn(canvasWidth = 800.0)

    assertThat(paintedAreas).isEqualTo(
      mapOf(
        "first" to Rectangle(336.0, 5.0, 40.0, 40.0),
        "optional" to Rectangle(380.0, 5.0, 40.0, 40.0),
        "last" to Rectangle(424.0, 5.0, 40.0, 40.0),
      )
    )
  }

  @Test
  fun `the buttons stand in a column at the right edge`() {
    layer.configuration.anchorDirection = Direction.CenterRight
    layer.configuration.layoutOrientation = Orientation.Vertical

    showOn(canvasWidth = 800.0)

    assertThat(paintedAreas).isEqualTo(
      mapOf(
        "first" to Rectangle(755.0, 236.0, 40.0, 40.0),
        "optional" to Rectangle(755.0, 280.0, 40.0, 40.0),
        "last" to Rectangle(755.0, 324.0, 40.0, 40.0),
      )
    )
  }

  @Test
  fun `a narrow canvas hides the optional button and keeps the others at the anchor`() {
    showOn(canvasWidth = 100.0)

    assertThat(paintedAreas).isEqualTo(
      mapOf(
        "first" to Rectangle(8.0, 5.0, 40.0, 40.0),
        "last" to Rectangle(52.0, 5.0, 40.0, 40.0),
      )
    )
  }

  @Test
  fun `a click reaches the button below the pointer`() {
    showOn(canvasWidth = 800.0)

    assertThat(click(Coordinates(430.0, 20.0))).containsExactly(EventConsumption.Consumed, EventConsumption.Consumed)
    assertThat(pressed).containsExactly("last")
  }

  @Test
  fun `a click reaches the button below the pointer while the optional button is hidden`() {
    showOn(canvasWidth = 100.0)

    assertThat(click(Coordinates(60.0, 20.0))).containsExactly(EventConsumption.Consumed, EventConsumption.Consumed)
    assertThat(pressed).containsExactly("last")
  }

  @Test
  fun `clicks beside the buttons are left to the other layers`() {
    showOn(canvasWidth = 800.0)
    val gapBetweenButtons = Coordinates(378.0, 20.0)

    assertThat(click(gapBetweenButtons)).containsExactly(EventConsumption.Ignored, EventConsumption.Ignored)
    assertThat(doubleClick(gapBetweenButtons)).isEqualTo(EventConsumption.Ignored)
    assertThat(doubleClick(Coordinates(350.0, 20.0))).isEqualTo(EventConsumption.Consumed)
    assertThat(pressed).isEmpty()
  }

  @Test
  fun `only the button below the pointer is hovered`() {
    showOn(canvasWidth = 800.0)

    move(Coordinates(350.0, 20.0))
    assertThat(hoveredButtons()).containsExactly(first)
    assertThat(cursor()).isEqualTo(MouseCursor.Hand)

    move(Coordinates(390.0, 20.0))
    assertThat(hoveredButtons()).containsExactly(optional)

    move(Coordinates(390.0, 200.0))
    assertThat(hoveredButtons()).isEmpty()
    assertThat(cursor()).isEqualTo(MouseCursor.Default)
  }

  @Test
  fun `a pointer that leaves the canvas ends the hover`() {
    showOn(canvasWidth = 800.0)
    move(Coordinates(350.0, 20.0))

    move(null)

    assertThat(hoveredButtons()).isEmpty()
    assertThat(cursor()).isEqualTo(MouseCursor.Default)
  }

  @Test
  fun `the next move ends the hover of a button that has been hidden meanwhile`() {
    showOn(canvasWidth = 800.0)
    move(Coordinates(390.0, 20.0))

    showOn(canvasWidth = 100.0)
    move(Coordinates(50.0, 200.0))

    assertThat(hoveredButtons()).isEmpty()
    assertThat(cursor()).isEqualTo(MouseCursor.Default)
  }

  @Test
  fun `dragging away from a pressed button cancels the press`() {
    showOn(canvasWidth = 800.0)
    val onFirst = Coordinates(350.0, 20.0)

    assertThat(press(onFirst)).isEqualTo(EventConsumption.Consumed)
    assertThat(layer.mouseEventHandler.onDrag(MouseDragEvent(1.0, Coordinates(350.0, 200.0), MouseButton.Primary), chartSupport)).isEqualTo(EventConsumption.Ignored)
    assertThat(release(onFirst)).isEqualTo(EventConsumption.Consumed)

    assertThat(pressed).isEmpty()
  }

  private fun button(name: String, priority: ButtonPriority = ButtonPriority.AlwaysVisible): Button = Button(
    buttonPainter = { context, _, width, height ->
      paintedAreas[name] = Rectangle(context.gc.translationPhysicalX, context.gc.translationPhysicalY, width, height)
    },
    width = 40.0,
    height = 40.0,
    priority = priority,
  ).apply {
    action { pressed.add(name) }
  }

  /**
   * Lays out and paints the toolbar on a canvas with a height of 600
   */
  private fun showOn(canvasWidth: Double) {
    (paintingContext.gc as MockCanvasRenderingContext).canvasSize = Size.of(canvasWidth, 600.0)
    paintedAreas.clear()

    layer.layout(paintingContext)
    paintingContext.gc.saved {
      layer.paint(paintingContext)
    }
  }

  /**
   * Moves the pointer. The toolbar leaves every move to the other layers, too.
   */
  private fun move(location: Coordinates?) {
    assertThat(layer.mouseEventHandler.onMove(MouseMoveEvent(1.0, location), chartSupport)).isEqualTo(EventConsumption.Ignored)
  }

  private fun press(location: Coordinates): EventConsumption {
    return layer.mouseEventHandler.onDown(MouseDownEvent(1.0, location, MouseButton.Primary), chartSupport)
  }

  private fun release(location: Coordinates): EventConsumption {
    return layer.mouseEventHandler.onUp(MouseUpEvent(1.0, location, MouseButton.Primary), chartSupport)
  }

  /**
   * Returns the answers to the press and to the release
   */
  private fun click(location: Coordinates): List<EventConsumption> = listOf(press(location), release(location))

  private fun doubleClick(location: Coordinates): EventConsumption {
    return layer.mouseEventHandler.onDoubleClick(MouseDoubleClickEvent(1.0, location, MouseButton.Primary), chartSupport)
  }

  private fun hoveredButtons(): List<Button> = layer.configuration.buttons.filter { it.state.hover }

  private fun cursor(): MouseCursor = chartSupport.canvas.mouseCursor.value
}
