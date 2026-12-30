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
package com.meistercharts.algorithms.layers.gesture

import assertk.*
import assertk.assertions.*
import com.meistercharts.algorithms.layers.handle
import com.meistercharts.canvas.ChartSupport
import com.meistercharts.canvas.MockCanvas
import com.meistercharts.events.EventConsumption
import com.meistercharts.model.Zoom
import com.meistercharts.zoom.UpdateReason
import com.meistercharts.zoom.ZoomAndTranslationModifiersBuilder
import it.neckar.events.KeyCode
import it.neckar.events.KeyDownEvent
import it.neckar.events.KeyStroke
import it.neckar.events.ModifierCombination
import it.neckar.events.MouseButton
import it.neckar.events.MouseDoubleClickEvent
import it.neckar.events.MouseDownEvent
import it.neckar.events.MouseDragEvent
import it.neckar.events.MouseUpEvent
import it.neckar.events.MouseWheelEvent
import it.neckar.events.Touch
import it.neckar.events.TouchEndEvent
import it.neckar.events.TouchId
import it.neckar.events.TouchMoveEvent
import it.neckar.events.TouchStartEvent
import it.neckar.events.UiEvent
import it.neckar.geometry.AxisSelection
import it.neckar.geometry.Coordinates
import it.neckar.geometry.Distance
import it.neckar.geometry.Size
import it.neckar.open.test.utils.WithVirtualTime
import org.junit.jupiter.api.Test

/**
 * What the events of a user do to zoom and translation of a chart of 1000 x 500 px, wired by [ZoomAndTranslationConfiguration].
 */
@WithVirtualTime(0.0)
class ZoomAndTranslationLayerTest {
  private val chartSupport = ChartSupport(MockCanvas().also { it.size = Size(1000.0, 500.0) }, zoomChangeFactor = 2.0).also {
    it.rootChartState.contentAreaSize = Size(1000.0, 500.0)
  }
  private val chartState = chartSupport.rootChartState
  private val pointer = Coordinates(300.0, 200.0)

  @Test
  fun `the wheel zooms the axes its modifier names`() {
    val layer = layer()

    assertThat(layer.send(wheel(-1.0, ModifierCombination.Control))).isEqualTo(EventConsumption.Consumed)
    assertThat(chartState.zoom).isEqualTo(Zoom(2.0, 1.0))
    assertThat(layer.send(wheel(-1.0, ModifierCombination.Shift))).isEqualTo(EventConsumption.Consumed)
    assertThat(chartState.zoom).isEqualTo(Zoom(2.0, 2.0))
    assertThat(layer.send(wheel(1.0, ModifierCombination.CtrlShift))).isEqualTo(EventConsumption.Consumed)
    assertThat(chartState.zoom).isEqualTo(Zoom(1.0, 1.0))
  }

  @Test
  fun `the wheel keeps the location below the pointer`() {
    val below = chartSupport.chartCalculator.window2contentAreaRelative(pointer)

    layer().send(wheel(-1.0, ModifierCombination.CtrlShift))

    assertThat(chartSupport.chartCalculator.window2contentAreaRelative(pointer)).isEqualTo(below)
  }

  @Test
  fun `a wheel event without its modifier or without a distance is left to others`() {
    val layer = layer()

    assertThat(layer.send(wheel(-1.0, ModifierCombination.None))).isEqualTo(EventConsumption.Ignored)
    assertThat(layer.send(wheel(0.0, ModifierCombination.Control))).isEqualTo(EventConsumption.Ignored)
    assertThat(layer.send(wheel(-0.0, ModifierCombination.Control))).isEqualTo(EventConsumption.Ignored)

    assertThat(chartState.zoom).isEqualTo(Zoom.default)
  }

  @Test
  fun `the wheel never zooms an axis that is not selected`() {
    val layer = layer { mouseWheelZoomConfiguration = MouseWheelZoomConfiguration(zoomAxisSelection = AxisSelection.X) }

    assertThat(layer.send(wheel(-1.0, ModifierCombination.Shift))).isEqualTo(EventConsumption.Ignored)
    assertThat(layer.send(wheel(-1.0, ModifierCombination.CtrlShift))).isEqualTo(EventConsumption.Consumed)

    assertThat(chartState.zoom).isEqualTo(Zoom(2.0, 1.0))
  }

  @Test
  fun `the wheel zooms both axes without a modifier once configured`() {
    assertThat(layer { zoomWithoutModifier() }.send(wheel(-1.0, ModifierCombination.None))).isEqualTo(EventConsumption.Consumed)

    assertThat(chartState.zoom).isEqualTo(Zoom(2.0, 2.0))
  }

  @Test
  fun `plus and minus zoom, control and zero resets`() {
    val layer = layer()

    assertThat(layer.send(key(KeyStroke(KeyCode.Plus)))).isEqualTo(EventConsumption.Consumed)
    assertThat(layer.send(key(KeyStroke(KeyCode.PlusNumPad)))).isEqualTo(EventConsumption.Consumed)
    assertThat(chartState.zoom).isEqualTo(Zoom(4.0, 4.0))
    assertThat(layer.send(key(KeyStroke(KeyCode.Minus)))).isEqualTo(EventConsumption.Consumed)
    assertThat(chartState.zoom).isEqualTo(Zoom(2.0, 2.0))
    assertThat(layer.send(key(KeyStroke(KeyCode('0'))))).isEqualTo(EventConsumption.Ignored)
    assertThat(chartState.zoom).isEqualTo(Zoom(2.0, 2.0))
    assertThat(layer.send(key(KeyStroke.ctrl(KeyCode('0'))))).isEqualTo(EventConsumption.Consumed)
    assertThat(chartState.zoom).isEqualTo(Zoom.default)
    assertThat(chartState.windowTranslation).isEqualTo(Distance.zero)
  }

  @Test
  fun `a mouse drag translates the selected axis`() {
    val layer = layer { translateAxisSelection = AxisSelection.X }

    assertThat(layer.send(down(100.0, 100.0))).isEqualTo(EventConsumption.Consumed)
    assertThat(layer.send(drag(130.0, 140.0))).isEqualTo(EventConsumption.Consumed)

    assertThat(chartState.windowTranslation).isEqualTo(Distance(30.0, 0.0))
  }

  @Test
  fun `a mouse drag without the configured modifier does not translate`() {
    val layer = layer { translateOnMouseDragModifier = ModifierCombination.Shift }

    assertThat(layer.send(down(100.0, 100.0))).isEqualTo(EventConsumption.Ignored)
    assertThat(layer.send(drag(130.0, 140.0))).isEqualTo(EventConsumption.Ignored)
    assertThat(chartState.windowTranslation).isEqualTo(Distance.zero)

    assertThat(layer.send(down(100.0, 100.0, ModifierCombination.Shift))).isEqualTo(EventConsumption.Consumed)
    assertThat(layer.send(drag(130.0, 140.0))).isEqualTo(EventConsumption.Consumed)
    assertThat(chartState.windowTranslation).isEqualTo(Distance(30.0, 40.0))
  }

  @Test
  fun `two fingers translate and zoom around their center`() {
    val layer = layer()
    layer.send(TouchStartEvent(1.0, listOf(finger(2, 400.0, 300.0)), listOf(finger(1, 200.0, 100.0), finger(2, 400.0, 300.0)), emptyList()))
    val below = chartSupport.chartCalculator.window2contentAreaRelative(Coordinates(300.0, 200.0))

    val moved = listOf(finger(1, 150.0, 60.0), finger(2, 550.0, 460.0))
    assertThat(layer.send(TouchMoveEvent(1.0, moved, moved, emptyList()))).isEqualTo(EventConsumption.Consumed)

    assertThat(chartState.zoom).isEqualTo(Zoom(2.0, 2.0))
    assertThat(chartSupport.chartCalculator.window2contentAreaRelative(Coordinates(350.0, 260.0))).isEqualTo(below)
  }

  @Test
  fun `a double click and a double tap reset zoom and translation`() {
    val layer = layer()

    moveAway()
    assertThat(layer.send(MouseDoubleClickEvent(1.0, pointer, MouseButton.Primary))).isEqualTo(EventConsumption.Consumed)
    assertThat(chartState.zoom to chartState.windowTranslation).isEqualTo(Zoom.default to Distance.zero)

    moveAway()
    assertThat(layer.doubleTap()).isEqualTo(EventConsumption.Consumed)
    assertThat(chartState.zoom to chartState.windowTranslation).isEqualTo(Zoom.default to Distance.zero)
  }

  @Test
  fun `everything that is switched off leaves its event to others`() {
    val layer = layer {
      resetOnDoubleClick = false
      resetOnDoubleTap = false
      mouseWheelZoom = false
      keyboardZoom = false
      translateOnMouseDrag = false
    }
    moveAway()

    assertThat(layer.send(MouseDoubleClickEvent(1.0, pointer, MouseButton.Primary))).isEqualTo(EventConsumption.Ignored)
    assertThat(layer.doubleTap()).isEqualTo(EventConsumption.Ignored)
    assertThat(layer.send(wheel(-1.0, ModifierCombination.Control))).isEqualTo(EventConsumption.Ignored)
    assertThat(layer.send(key(KeyStroke(KeyCode.Plus)))).isEqualTo(EventConsumption.Ignored)
    assertThat(layer.send(down(100.0, 100.0))).isEqualTo(EventConsumption.Ignored)
    assertThat(layer.send(drag(130.0, 140.0))).isEqualTo(EventConsumption.Ignored)

    assertThat(chartState.zoom to chartState.windowTranslation).isEqualTo(Zoom(4.0, 4.0) to Distance(7.0, 9.0))
  }

  @Test
  fun `two fingers change nothing once translation and zoom are switched off`() {
    val layer = layer {
      translateOnTouchDrag = false
      zoomOnPinch = false
    }

    val fingers = listOf(finger(1, 200.0, 100.0), finger(2, 400.0, 300.0))
    layer.send(TouchStartEvent(1.0, fingers, fingers, emptyList()))
    val moved = listOf(finger(1, 150.0, 60.0), finger(2, 550.0, 460.0))
    layer.send(TouchMoveEvent(1.0, moved, moved, emptyList()))

    assertThat(chartState.zoom to chartState.windowTranslation).isEqualTo(Zoom.default to Distance.zero)
  }

  @Test
  fun `the window shows the area of the rubber band`() {
    val layer = layer { enableRubberBandZoom() }

    layer.dragRubberBand(Coordinates(100.0, 100.0), Coordinates(200.0, 150.0))

    assertThat(chartState.zoom).isEqualTo(Zoom(10.0, 10.0))
    assertThatWindowShows(left = 0.1, top = 0.2, right = 0.2, bottom = 0.3)
  }

  @Test
  fun `a rubber band in a zoomed chart zooms further into its area`() {
    val layer = layer { enableRubberBandZoom() }

    layer.dragRubberBand(Coordinates(0.0, 0.0), Coordinates(500.0, 250.0))
    layer.dragRubberBand(Coordinates(1000.0, 500.0), Coordinates(500.0, 250.0))

    assertThat(chartState.zoom).isEqualTo(Zoom(4.0, 4.0))
    assertThatWindowShows(left = 0.25, top = 0.25, right = 0.5, bottom = 0.5)
  }

  /**
   * 100 x 200 px grows to 400 x 200 px, the shape of the window, around its center
   */
  @Test
  fun `a rubber band of another shape than the window keeps the ratio of the zoom factors`() {
    val layer = layer { enableRubberBandZoom() }

    layer.dragRubberBand(Coordinates(450.0, 100.0), Coordinates(550.0, 300.0))

    assertThat(chartState.zoom).isEqualTo(Zoom(2.5, 2.5))
    assertThatWindowShows(left = 0.3, top = 0.2, right = 0.7, bottom = 0.6)
  }

  @Test
  fun `a rubber band beyond the maximum zoom is centered at the maximum`() {
    chartSupport.zoomAndTranslationSupport.zoomAndTranslationModifier = ZoomAndTranslationModifiersBuilder().maxZoom(4.0, 4.0).build()
    val layer = layer { enableRubberBandZoom() }

    layer.dragRubberBand(Coordinates(400.0, 200.0), Coordinates(500.0, 250.0))

    assertThat(chartState.zoom).isEqualTo(Zoom(4.0, 4.0))
    assertThatWindowShows(left = 0.325, top = 0.325, right = 0.575, bottom = 0.575)
  }

  @Test
  fun `a click and a rubber band drawn back to its start leave the zoom as it is`() {
    val layer = layer { enableRubberBandZoom() }

    layer.send(down(100.0, 100.0))
    assertThat(layer.send(up(100.0, 100.0))).isEqualTo(EventConsumption.Consumed)
    layer.dragRubberBand(Coordinates(100.0, 100.0), Coordinates(200.0, 150.0), Coordinates(100.0, 100.0))

    assertThat(chartState.zoom to chartState.windowTranslation).isEqualTo(Zoom.default to Distance.zero)
    assertThat(layer.rubberBandStartLocation).isNull()
    assertThat(layer.rubberBandCurrentLocation).isNull()
  }

  /**
   * The release of the first band is missing if the button was released outside the canvas
   */
  @Test
  fun `a press starts a new rubber band without the end of an unfinished one`() {
    val layer = layer { enableRubberBandZoom() }

    layer.send(down(100.0, 100.0))
    layer.send(drag(200.0, 150.0))
    assertThat(layer.rubberBandStartLocation to layer.rubberBandCurrentLocation).isEqualTo(Coordinates(100.0, 100.0) to Coordinates(200.0, 150.0))

    layer.send(down(600.0, 300.0))
    assertThat(layer.rubberBandStartLocation to layer.rubberBandCurrentLocation).isEqualTo(Coordinates(600.0, 300.0) to null)

    layer.send(up(600.0, 300.0))
    assertThat(chartState.zoom).isEqualTo(Zoom.default)
  }

  private fun layer(configure: ZoomAndTranslationConfiguration.() -> Unit = {}): ZoomAndTranslationLayer {
    return ZoomAndTranslationLayer(chartSupport.zoomAndTranslationSupport).also { ZoomAndTranslationConfiguration().apply(configure).configure(it) }
  }

  private fun moveAway() {
    chartSupport.zoomAndTranslationSupport.setZoom(4.0, 4.0, reason = UpdateReason.UserInteraction)
    chartSupport.zoomAndTranslationSupport.setWindowTranslation(Distance(7.0, 9.0), reason = UpdateReason.UserInteraction)
  }

  private fun assertThatWindowShows(left: Double, top: Double, right: Double, bottom: Double) {
    val topLeft = chartSupport.chartCalculator.window2contentAreaRelative(0.0, 0.0)
    val bottomRight = chartSupport.chartCalculator.window2contentAreaRelative(1000.0, 500.0)
    assertThat(topLeft.x, "left").isCloseTo(left, 1.0E-9)
    assertThat(topLeft.y, "top").isCloseTo(top, 1.0E-9)
    assertThat(bottomRight.x, "right").isCloseTo(right, 1.0E-9)
    assertThat(bottomRight.y, "bottom").isCloseTo(bottom, 1.0E-9)
  }

  private fun ZoomAndTranslationLayer.dragRubberBand(from: Coordinates, vararg over: Coordinates) {
    send(down(from.x, from.y))
    over.forEach { send(drag(it.x, it.y)) }
    send(up(over.last().x, over.last().y))
  }

  private fun ZoomAndTranslationLayer.doubleTap(): EventConsumption {
    send(TouchStartEvent(1.0, listOf(finger(1, 50.0, 50.0)), listOf(finger(1, 50.0, 50.0)), emptyList()))
    send(TouchEndEvent(1.0, listOf(finger(1, 50.0, 50.0)), emptyList(), emptyList()))
    send(TouchStartEvent(1.0, listOf(finger(1, 50.0, 50.0)), listOf(finger(1, 50.0, 50.0)), emptyList()))
    return send(TouchEndEvent(1.0, listOf(finger(1, 50.0, 50.0)), emptyList(), emptyList()))
  }

  @IgnorableReturnValue
  private fun ZoomAndTranslationLayer.send(event: UiEvent): EventConsumption = requireNotNull(handle(event, chartSupport))

  private fun wheel(delta: Double, modifierCombination: ModifierCombination) = MouseWheelEvent(1.0, pointer, delta, modifierCombination)

  private fun key(keyStroke: KeyStroke) = KeyDownEvent(1.0, "", keyStroke)

  private fun down(x: Double, y: Double, modifierCombination: ModifierCombination = ModifierCombination.None) = MouseDownEvent(1.0, Coordinates(x, y), MouseButton.Primary, modifierCombination)

  private fun drag(x: Double, y: Double) = MouseDragEvent(1.0, Coordinates(x, y), MouseButton.Primary)

  private fun up(x: Double, y: Double) = MouseUpEvent(1.0, Coordinates(x, y), MouseButton.Primary)

  private fun finger(id: Int, x: Double, y: Double) = Touch(TouchId(id), Coordinates(x, y))
}
