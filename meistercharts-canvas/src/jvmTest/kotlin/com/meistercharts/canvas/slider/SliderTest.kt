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
package com.meistercharts.canvas.slider

import assertk.*
import assertk.assertions.*
import com.meistercharts.canvas.CanvasRenderingContext
import com.meistercharts.canvas.ChartSupport
import com.meistercharts.canvas.MockCanvas
import com.meistercharts.canvas.MouseCursor
import com.meistercharts.canvas.MouseCursorSupport
import com.meistercharts.canvas.mock.MockLayerPaintingContext
import com.meistercharts.canvas.mock.TextRecordingContext
import com.meistercharts.canvas.mouseCursorSupport
import com.meistercharts.events.EventConsumption
import com.meistercharts.loop.PaintingLoopIndex
import it.neckar.events.MouseButton
import it.neckar.events.MouseDownEvent
import it.neckar.events.MouseDragEvent
import it.neckar.events.MouseMoveEvent
import it.neckar.events.MouseUpEvent
import it.neckar.geometry.Coordinates
import it.neckar.geometry.Rectangle
import it.neckar.open.provider.DoublesProvider
import it.neckar.open.provider.MultiProvider
import org.junit.jupiter.api.Test

/**
 * The slider is 200 pixels wide and painted at 100/50. Its handle has a diameter of 15 pixels and starts in the center, at 200/50.
 */
class SliderTest {
  private val chartSupport = ChartSupport(MockCanvas())

  private var handlePosition = 0.5

  private val slider = Slider(
    Slider.Configuration(width = { 200.0 }, handlePosition = { handlePosition }, handlePositionChanged = { handlePosition = it })
  ) {
    sliderAreaHeight = 6.0
  }

  private val cursor: MouseCursor?
    get() = chartSupport.mouseCursorSupport.cursorProperty(slider, MouseCursorSupport.Priority.High).value

  private var nextLoopIndex = 0

  @Test
  fun `the bounding box encloses the handle above and below the origin`() {
    assertThat(boundingBox()).isEqualTo(Rectangle.withLTRB(0.0, -7.5, 200.0, 7.5))
  }

  @Test
  fun `the bounding box encloses a slider area that is higher than the handle`() {
    slider.configuration.sliderAreaHeight = 40.0

    assertThat(boundingBox()).isEqualTo(Rectangle.withLTRB(0.0, -20.0, 200.0, 20.0))
  }

  @Test
  fun `handle and ticks are centered at the painted location`() {
    slider.configuration.tickLocations = DoublesProvider.forDoubles(0.0, 0.25)
    slider.configuration.ticksLabels = MultiProvider { index -> if (index == 1) "25" else null }

    val gc = paint()

    assertThat(gc.filledOvals).containsExactly(
      Coordinates(100.0, 50.0),
      Coordinates(150.0, 50.0),
      Coordinates(200.0, 50.0),
    )
    assertThat(gc.texts.paintedTexts.map { it.text }).containsExactly("25")
    assertThat(gc.texts.paintedTexts.single().area.center().x).isEqualTo(150.0)
  }

  @Test
  fun `the whole height of the slider area takes a click`() {
    slider.configuration.sliderAreaHeight = 40.0

    listOf(30.0, 70.0).forEach { y ->
      handlePosition = 0.5
      paint()

      assertThat(press(150.0, y)).isEqualTo(EventConsumption.Consumed)
      assertThat(release(150.0, y)).isEqualTo(EventConsumption.Consumed)
      assertThat(handlePosition).isEqualTo(0.25)
    }
  }

  @Test
  fun `a press beside the slider is ignored`() {
    paint()

    listOf(150.0 to 46.0, 150.0 to 54.0, 99.0 to 50.0, 301.0 to 50.0).forEach { (x, y) ->
      assertThat(press(x, y), "press at $x/$y").isEqualTo(EventConsumption.Ignored)
      assertThat(release(x, y), "release at $x/$y").isEqualTo(EventConsumption.Ignored)
    }
    assertThat(handlePosition).isEqualTo(0.5)
  }

  @Test
  fun `a press on the slider area that is released elsewhere moves nothing`() {
    paint()

    press(150.0, 50.0)
    drag(170.0, 50.0)
    assertThat(release(170.0, 50.0)).isEqualTo(EventConsumption.Ignored)

    assertThat(handlePosition).isEqualTo(0.5)
  }

  @Test
  fun `the handle follows the mouse by the distance from the press`() {
    paint()

    press(203.0, 50.0)
    assertThat(slider.currentState).isEqualTo(Slider.State.Dragging)

    drag(223.0, 90.0)
    assertThat(handlePosition).isEqualTo(0.6)

    release(243.0, 90.0)
    assertThat(handlePosition).isEqualTo(0.7)
    assertThat(slider.currentState).isEqualTo(Slider.State.Default)
  }

  @Test
  fun `the handle stops at both ends of the slider`() {
    paint()

    press(200.0, 50.0)
    drag(1_000.0, 50.0)
    assertThat(handlePosition).isEqualTo(1.0)

    drag(-1_000.0, 50.0)
    assertThat(handlePosition).isEqualTo(0.0)
  }

  @Test
  fun `a release without a press leaves the handle after a drag`() {
    paint()
    press(200.0, 50.0)
    release(210.0, 50.0)
    assertThat(handlePosition).isEqualTo(0.55)

    assertThat(release(205.0, 60.0)).isEqualTo(EventConsumption.Ignored)
    assertThat(handlePosition).isEqualTo(0.55)
  }

  @Test
  fun `a press beside the slider leaves the handle after a click`() {
    paint()
    press(150.0, 50.0)
    release(150.0, 50.0)
    assertThat(handlePosition).isEqualTo(0.25)

    press(160.0, 65.0)
    assertThat(release(160.0, 65.0)).isEqualTo(EventConsumption.Ignored)
    assertThat(handlePosition).isEqualTo(0.25)
  }

  @Test
  fun `a move ends a press whose release never arrived`() {
    paint()
    press(150.0, 50.0)
    move(Coordinates(150.0, 80.0))

    assertThat(release(155.0, 60.0)).isEqualTo(EventConsumption.Ignored)
    assertThat(handlePosition).isEqualTo(0.5)
  }

  @Test
  fun `a press lasts while the mouse leaves the canvas and comes back`() {
    paint()
    press(150.0, 50.0)
    move(null)

    assertThat(release(150.0, 50.0)).isEqualTo(EventConsumption.Consumed)
    assertThat(handlePosition).isEqualTo(0.25)
  }

  @Test
  fun `the cursor is a hand while the mouse is over the handle`() {
    paint()
    assertThat(cursor).isNull()

    move(Coordinates(207.0, 57.0))
    assertThat(slider.currentState).isEqualTo(Slider.State.MouseOverHandle)
    assertThat(cursor).isEqualTo(MouseCursor.Hand)

    move(Coordinates(208.0, 50.0))
    assertThat(slider.currentState).isEqualTo(Slider.State.Default)
    assertThat(cursor).isNull()
  }

  @Test
  fun `the handle loses its hover state when the mouse leaves the canvas`() {
    paint()
    move(Coordinates(200.0, 50.0))

    move(null)

    assertThat(slider.currentState).isEqualTo(Slider.State.Default)
    assertThat(cursor).isNull()
  }

  private fun boundingBox(): Rectangle = slider.boundingBox(MockLayerPaintingContext())

  @IgnorableReturnValue
  private fun paint(): SliderRecordingContext {
    val gc = SliderRecordingContext()
    slider.paint(MockLayerPaintingContext(loopIndex = PaintingLoopIndex(nextLoopIndex++)).copy(gc = gc), 100.0, 50.0)
    return gc
  }

  @IgnorableReturnValue
  private fun press(x: Double, y: Double): EventConsumption {
    return slider.mouseEventHandler.onDown(MouseDownEvent(0.0, Coordinates(x, y), MouseButton.Primary), chartSupport)
  }

  @IgnorableReturnValue
  private fun drag(x: Double, y: Double): EventConsumption {
    return slider.mouseEventHandler.onDrag(MouseDragEvent(0.0, Coordinates(x, y), MouseButton.Primary), chartSupport)
  }

  @IgnorableReturnValue
  private fun release(x: Double, y: Double): EventConsumption {
    return slider.mouseEventHandler.onUp(MouseUpEvent(0.0, Coordinates(x, y), MouseButton.Primary), chartSupport)
  }

  @IgnorableReturnValue
  private fun move(coordinates: Coordinates?): EventConsumption {
    return slider.mouseEventHandler.onMove(MouseMoveEvent(0.0, coordinates), chartSupport)
  }
}

/**
 * Records the center of every filled oval on the canvas, and every painted text.
 */
private class SliderRecordingContext(
  val texts: TextRecordingContext = TextRecordingContext(),
) : CanvasRenderingContext by texts {
  val filledOvals: MutableList<Coordinates> = mutableListOf()

  override fun fillOvalCenter(x: Double, y: Double, width: Double, height: Double) {
    filledOvals.add(Coordinates(translationX + x, translationY + y))
  }
}
