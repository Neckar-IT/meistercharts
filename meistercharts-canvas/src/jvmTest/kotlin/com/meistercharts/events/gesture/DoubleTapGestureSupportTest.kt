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
import it.neckar.open.test.utils.WithVirtualTime
import it.neckar.open.time.VirtualNowProvider
import it.neckar.open.unit.si.ms
import org.junit.jupiter.api.Test

/**
 * The limits are 250 ms for a press, 400 ms between the taps and 20 px between their locations.
 */
@WithVirtualTime(0.0)
class DoubleTapGestureSupportTest {
  private val chartSupport = ChartSupport(MockCanvas())
  private val location = Coordinates(100.0, 100.0)

  private val doubleTaps = mutableListOf<Coordinates>()
  private val support = DoubleTapGestureSupport(maxPressDuration = 250.0, maxDelayDuration = 400.0, maxDistanceBetweenTaps = 20.0).also {
    it.onDoubleTap { tapLocation ->
      doubleTaps.add(tapLocation)
      EventConsumption.Consumed
    }
  }

  @Test
  fun `reports the location of the first tap and consumes only the end of the second`() {
    assertThat(start(location)).isEqualTo(EventConsumption.Ignored)
    assertThat(end(location)).isEqualTo(EventConsumption.Ignored)
    assertThat(start(Coordinates(110.0, 100.0))).isEqualTo(EventConsumption.Ignored)
    assertThat(doubleTaps).isEmpty()
    assertThat(end(Coordinates(110.0, 100.0))).isEqualTo(EventConsumption.Consumed)

    assertThat(doubleTaps).containsExactly(location)
  }

  @Test
  fun `a third tap starts a new gesture`() {
    repeat(3) { tap(location) }
    assertThat(doubleTaps).containsExactly(location)

    tap(location)
    assertThat(doubleTaps).containsExactly(location, location)
  }

  @Test
  fun `accepts taps at all three limits`(nowProvider: VirtualNowProvider) {
    tap(location, nowProvider, pressDuration = 250.0)
    nowProvider.advanceBy(400.0)
    tap(Coordinates(120.0, 100.0), nowProvider, pressDuration = 250.0)

    assertThat(doubleTaps).containsExactly(location)
  }

  @Test
  fun `a first press that is too long is no tap`(nowProvider: VirtualNowProvider) {
    tap(location, nowProvider, pressDuration = 251.0)
    tap(location)
    assertThat(doubleTaps).isEmpty()

    tap(location)
    assertThat(doubleTaps).containsExactly(location)
  }

  @Test
  fun `a second press that is too long ends the gesture`(nowProvider: VirtualNowProvider) {
    tap(location)
    tap(location, nowProvider, pressDuration = 251.0)
    tap(location)

    assertThat(doubleTaps).isEmpty()
  }

  @Test
  fun `a tap after too long a delay is the first tap of a new gesture`(nowProvider: VirtualNowProvider) {
    val secondLocation = Coordinates(105.0, 100.0)
    tap(location)
    nowProvider.advanceBy(401.0)
    tap(secondLocation)
    assertThat(doubleTaps).isEmpty()

    tap(location)
    assertThat(doubleTaps).containsExactly(secondLocation)
  }

  @Test
  fun `a tap too far away is the first tap of a new gesture`() {
    val farAway = Coordinates(121.0, 100.0)
    tap(location)
    tap(farAway)
    assertThat(doubleTaps).isEmpty()

    tap(farAway)
    assertThat(doubleTaps).containsExactly(farAway)
  }

  @Test
  fun `a move between the taps ends the gesture`() {
    tap(location)
    assertThat(support.onMove(TouchMoveEvent(1.0, listOf(touch(location)), listOf(touch(location)), emptyList()), chartSupport)).isEqualTo(EventConsumption.Ignored)
    tap(location)

    assertThat(doubleTaps).isEmpty()
  }

  @Test
  fun `a cancelled touch ends the gesture`() {
    tap(location)
    assertThat(support.onCancel(TouchCancelEvent(1.0, listOf(touch(location)), emptyList(), emptyList()), chartSupport)).isEqualTo(EventConsumption.Ignored)
    tap(location)

    assertThat(doubleTaps).isEmpty()
  }

  @Test
  fun `a second finger ends the gesture`() {
    val secondFinger = Touch(TouchId(2), Coordinates(110.0, 100.0))
    tap(location)
    start(location)
    assertThat(support.onStart(TouchStartEvent(1.0, listOf(secondFinger), listOf(touch(location), secondFinger), emptyList()), chartSupport)).isEqualTo(EventConsumption.Ignored)
    assertThat(support.onEnd(TouchEndEvent(1.0, listOf(secondFinger), listOf(touch(location)), emptyList()), chartSupport)).isEqualTo(EventConsumption.Ignored)
    end(location)

    assertThat(doubleTaps).isEmpty()
  }

  @Test
  fun `asks the actions in order until one consumes the double tap`() {
    val asked = mutableListOf<String>()
    val support = DoubleTapGestureSupport()
    support.onDoubleTap { asked.add("ignores"); EventConsumption.Ignored }
    support.onDoubleTap { asked.add("consumes"); EventConsumption.Consumed }
    support.onDoubleTap { asked.add("never asked"); EventConsumption.Consumed }

    assertThat(support.onStart(startEvent(location), chartSupport)).isEqualTo(EventConsumption.Ignored)
    assertThat(support.onEnd(endEvent(location), chartSupport)).isEqualTo(EventConsumption.Ignored)
    assertThat(support.onStart(startEvent(location), chartSupport)).isEqualTo(EventConsumption.Ignored)
    assertThat(support.onEnd(endEvent(location), chartSupport)).isEqualTo(EventConsumption.Consumed)

    assertThat(asked).containsExactly("ignores", "consumes")
  }

  private fun tap(coordinates: Coordinates) {
    start(coordinates)
    end(coordinates)
  }

  private fun tap(coordinates: Coordinates, nowProvider: VirtualNowProvider, pressDuration: @ms Double) {
    start(coordinates)
    nowProvider.advanceBy(pressDuration)
    end(coordinates)
  }

  @IgnorableReturnValue
  private fun start(coordinates: Coordinates): EventConsumption = support.onStart(startEvent(coordinates), chartSupport)

  @IgnorableReturnValue
  private fun end(coordinates: Coordinates): EventConsumption = support.onEnd(endEvent(coordinates), chartSupport)

  private fun startEvent(coordinates: Coordinates) = TouchStartEvent(1.0, listOf(touch(coordinates)), listOf(touch(coordinates)), emptyList())

  private fun endEvent(coordinates: Coordinates) = TouchEndEvent(1.0, listOf(touch(coordinates)), emptyList(), emptyList())

  private fun touch(coordinates: Coordinates) = Touch(TouchId(1), coordinates)
}
