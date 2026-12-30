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
package com.meistercharts.events.gesture

import assertk.*
import assertk.assertions.*
import com.meistercharts.canvas.ChartSupport
import com.meistercharts.canvas.MockCanvas
import com.meistercharts.events.EventConsumption
import it.neckar.events.Touch
import it.neckar.events.TouchCancelEvent
import it.neckar.events.TouchEndEvent
import it.neckar.events.TouchId
import it.neckar.events.TouchMoveEvent
import it.neckar.events.TouchStartEvent
import it.neckar.geometry.Coordinates
import it.neckar.geometry.Distance
import it.neckar.open.test.utils.WithVirtualTime
import org.junit.jupiter.api.Test

/**
 * The gestures of two fingers and the double tap, as the handlers see them.
 */
@WithVirtualTime(0.0)
class CanvasTouchZoomAndPanSupportTest {
  private val chartSupport = ChartSupport(MockCanvas())
  private val handler = RecordingHandler()
  private val support = CanvasTouchZoomAndPanSupport().also { it.addHandler(handler) }
  private val touchEventHandler = support.connectedTouchEventHandler()

  @Test
  fun `two fingers that move and spread translate by their center and zoom each axis on its own`() {
    assertThat(start(finger(1, 100.0, 100.0), finger(2, 200.0, 200.0))).isEqualTo(EventConsumption.Consumed)
    assertThat(support.isTwoTouchGestureActive).isTrue()

    assertThat(move(finger(1, 110.0, 100.0), finger(2, 230.0, 200.0))).isEqualTo(EventConsumption.Consumed)

    assertThat(handler.translations).containsExactly(Translation(Coordinates(150.0, 150.0), Coordinates(170.0, 150.0), Distance(20.0, 0.0)))
    assertThat(handler.zoomChanges).containsExactly(
      ZoomChange(Coordinates(150.0, 150.0), Coordinates(170.0, 150.0), Distance(-100.0, -100.0), Distance(-120.0, -100.0), 1.2, 1.0)
    )
  }

  @Test
  fun `every move is measured from the move before`() {
    start(finger(1, 100.0, 100.0), finger(2, 200.0, 200.0))
    move(finger(1, 100.0, 100.0), finger(2, 300.0, 200.0))
    move(finger(1, 100.0, 100.0), finger(2, 200.0, 200.0))

    assertThat(handler.translations.map { it.deltaCenter }).containsExactly(Distance(50.0, 0.0), Distance(-50.0, 0.0))
    assertThat(handler.zoomChanges.map { it.factorX }).containsExactly(2.0, 0.5)
  }

  @Test
  fun `a pinch around a fixed center does not translate`() {
    start(finger(1, 100.0, 100.0), finger(2, 200.0, 200.0))
    move(finger(1, 50.0, 100.0), finger(2, 250.0, 200.0))

    assertThat(handler.translations).isEmpty()
    assertThat(handler.zoomChanges.map { it.factorX to it.factorY }).containsExactly(2.0 to 1.0)
  }

  /**
   * The minimum distance is 25 px: 10 to 20 px lies below it, 20 to 50 px counts from 25 px on
   */
  @Test
  fun `a distance below the minimum counts as the minimum`() {
    start(finger(1, 100.0, 100.0), finger(2, 110.0, 200.0))
    move(finger(1, 100.0, 100.0), finger(2, 120.0, 200.0))
    move(finger(1, 100.0, 100.0), finger(2, 150.0, 200.0))
    move(finger(1, 100.0, 100.0), finger(2, 120.0, 200.0))

    assertThat(handler.zoomChanges.map { it.factorX }).containsExactly(1.0, 2.0, 0.5)
  }

  @Test
  fun `one finger neither translates nor zooms`() {
    assertThat(start(finger(1, 100.0, 100.0))).isEqualTo(EventConsumption.Ignored)
    assertThat(move(finger(1, 150.0, 100.0))).isEqualTo(EventConsumption.Ignored)

    assertThat(handler.translations).isEmpty()
    assertThat(handler.zoomChanges).isEmpty()
  }

  @Test
  fun `a third finger ends the gesture, lifting it starts a new one`() {
    val third = finger(3, 300.0, 300.0)
    start(finger(1, 100.0, 100.0), finger(2, 200.0, 200.0))
    assertThat(start(finger(1, 100.0, 100.0), finger(2, 200.0, 200.0), third)).isEqualTo(EventConsumption.Ignored)
    assertThat(move(finger(1, 150.0, 100.0), finger(2, 250.0, 200.0), third)).isEqualTo(EventConsumption.Ignored)
    assertThat(handler.translations).isEmpty()

    assertThat(end(third, finger(1, 150.0, 100.0), finger(2, 250.0, 200.0))).isEqualTo(EventConsumption.Consumed)
    assertThat(move(finger(1, 160.0, 100.0), finger(2, 260.0, 200.0))).isEqualTo(EventConsumption.Consumed)

    assertThat(handler.translations.map { it.deltaCenter }).containsExactly(Distance(10.0, 0.0))
  }

  @Test
  fun `lifting one of two fingers is consumed and ends the gesture`() {
    start(finger(1, 100.0, 100.0), finger(2, 200.0, 200.0))

    assertThat(end(finger(2, 200.0, 200.0), finger(1, 100.0, 100.0))).isEqualTo(EventConsumption.Consumed)
    assertThat(support.isTwoTouchGestureActive).isFalse()
    assertThat(move(finger(1, 150.0, 100.0))).isEqualTo(EventConsumption.Ignored)
    assertThat(end(finger(1, 150.0, 100.0))).isEqualTo(EventConsumption.Ignored)

    assertThat(handler.translations).isEmpty()
  }

  @Test
  fun `two fingers that stay after a cancelled third one are ignored until the next start`() {
    start(finger(1, 100.0, 100.0), finger(2, 200.0, 200.0), finger(3, 300.0, 300.0))
    assertThat(cancel(finger(3, 300.0, 300.0), finger(1, 100.0, 100.0), finger(2, 200.0, 200.0))).isEqualTo(EventConsumption.Ignored)

    assertThat(move(finger(1, 150.0, 100.0), finger(2, 250.0, 200.0))).isEqualTo(EventConsumption.Ignored)
    assertThat(handler.translations).isEmpty()

    start(finger(1, 150.0, 100.0), finger(2, 250.0, 200.0))
    assertThat(move(finger(1, 160.0, 100.0), finger(2, 260.0, 200.0))).isEqualTo(EventConsumption.Consumed)
    assertThat(handler.translations.map { it.deltaCenter }).containsExactly(Distance(10.0, 0.0))
  }

  @Test
  fun `a move of two fingers whose start a layer above consumed is ignored`() {
    start(finger(1, 100.0, 100.0))

    assertThat(move(finger(1, 110.0, 100.0), finger(2, 210.0, 200.0))).isEqualTo(EventConsumption.Ignored)

    assertThat(handler.translations).isEmpty()
    assertThat(handler.zoomChanges).isEmpty()
  }

  @Test
  fun `a finger that did not start the gesture ends it`() {
    start(finger(1, 100.0, 100.0), finger(2, 200.0, 200.0))

    repeat(2) {
      assertThat(move(finger(1, 110.0, 100.0), finger(3, 210.0, 200.0))).isEqualTo(EventConsumption.Ignored)
    }

    assertThat(handler.translations).isEmpty()
    assertThat(handler.zoomChanges).isEmpty()
  }

  @Test
  fun `every handler sees a translation and a zoom, a double tap ends at the handler that consumes it`() {
    val second = RecordingHandler()
    val third = RecordingHandler()
    handler.answer = EventConsumption.Ignored
    support.addHandler(second)
    support.addHandler(third)

    start(finger(1, 100.0, 100.0), finger(2, 200.0, 200.0))
    move(finger(1, 110.0, 100.0), finger(2, 210.0, 200.0))
    end(finger(1, 110.0, 100.0), finger(2, 210.0, 200.0))
    end(finger(2, 210.0, 200.0))
    repeat(2) {
      start(finger(1, 50.0, 60.0))
      end(finger(1, 50.0, 60.0))
    }

    assertThat(listOf(handler, second, third).map { it.translations.size }).containsExactly(1, 1, 1)
    assertThat(listOf(handler, second, third).map { it.zoomChanges.size }).containsExactly(1, 1, 1)
    assertThat(listOf(handler, second, third).map { it.doubleTaps }).containsExactly(listOf(Coordinates(50.0, 60.0)), listOf(Coordinates(50.0, 60.0)), emptyList<Coordinates>())
  }

  /**
   * The last finger is the one that touched the canvas
   */
  @IgnorableReturnValue
  private fun start(vararg fingers: Touch): EventConsumption {
    return touchEventHandler.onStart(TouchStartEvent(1.0, listOf(fingers.last()), fingers.toList(), emptyList()), chartSupport)
  }

  @IgnorableReturnValue
  private fun move(vararg fingers: Touch): EventConsumption {
    return touchEventHandler.onMove(TouchMoveEvent(1.0, fingers.toList(), fingers.toList(), emptyList()), chartSupport)
  }

  @IgnorableReturnValue
  private fun end(lifted: Touch, vararg remaining: Touch): EventConsumption {
    return touchEventHandler.onEnd(TouchEndEvent(1.0, listOf(lifted), remaining.toList(), emptyList()), chartSupport)
  }

  private fun cancel(cancelled: Touch, vararg remaining: Touch): EventConsumption {
    return touchEventHandler.onCancel(TouchCancelEvent(1.0, listOf(cancelled), remaining.toList(), emptyList()), chartSupport)
  }

  private fun finger(id: Int, x: Double, y: Double) = Touch(TouchId(id), Coordinates(x, y))

  private data class Translation(val oldCenter: Coordinates, val newCenter: Coordinates, val deltaCenter: Distance)

  private data class ZoomChange(
    val oldCenter: Coordinates,
    val newCenter: Coordinates,
    val oldDistance: Distance,
    val newDistance: Distance,
    val factorX: Double,
    val factorY: Double,
  )

  private class RecordingHandler : CanvasTouchZoomAndPanSupport.Handler {
    var answer: EventConsumption = EventConsumption.Consumed
    val translations = mutableListOf<Translation>()
    val zoomChanges = mutableListOf<ZoomChange>()
    val doubleTaps = mutableListOf<Coordinates>()

    override fun translate(oldCenter: Coordinates, newCenter: Coordinates, deltaCenter: Distance): EventConsumption {
      translations.add(Translation(oldCenter, newCenter, deltaCenter))
      return answer
    }

    override fun zoomChange(
      oldCenter: Coordinates,
      newCenter: Coordinates,
      oldDistanceBetweenTouches: Distance,
      newDistanceBetweenTouches: Distance,
      zoomFactorChangeX: Double,
      zoomFactorChangeY: Double,
    ): EventConsumption {
      zoomChanges.add(ZoomChange(oldCenter, newCenter, oldDistanceBetweenTouches, newDistanceBetweenTouches, zoomFactorChangeX, zoomFactorChangeY))
      return answer
    }

    override fun doubleTap(tapLocation: Coordinates): EventConsumption {
      doubleTaps.add(tapLocation)
      return answer
    }
  }
}
