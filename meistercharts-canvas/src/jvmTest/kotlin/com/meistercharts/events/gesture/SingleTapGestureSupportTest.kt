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
import org.junit.jupiter.api.Test

@WithVirtualTime(0.0)
class SingleTapGestureSupportTest {
  private val chartSupport = ChartSupport(MockCanvas())
  private val location = Coordinates(100.0, 100.0)

  private val taps = mutableListOf<Coordinates>()
  private val support = SingleTapGestureSupport(maxTapDuration = 250.0).also {
    it.onTap { tapLocation ->
      taps.add(tapLocation)
      EventConsumption.Consumed
    }
  }

  @Test
  fun `reports the location where the finger was lifted and consumes only the end`() {
    val lifted = Coordinates(101.0, 100.0)

    assertThat(start(location)).isEqualTo(EventConsumption.Ignored)
    assertThat(taps).isEmpty()
    assertThat(end(lifted)).isEqualTo(EventConsumption.Consumed)

    assertThat(taps).containsExactly(lifted)
  }

  @Test
  fun `a press of exactly the maximum duration is a tap`(nowProvider: VirtualNowProvider) {
    start(location)
    nowProvider.advanceBy(250.0)

    assertThat(end(location)).isEqualTo(EventConsumption.Consumed)
    assertThat(taps).containsExactly(location)
  }

  @Test
  fun `a longer press is no tap`(nowProvider: VirtualNowProvider) {
    start(location)
    nowProvider.advanceBy(251.0)

    assertThat(end(location)).isEqualTo(EventConsumption.Ignored)
    assertThat(taps).isEmpty()
  }

  @Test
  fun `a move ends the gesture`() {
    start(location)
    assertThat(support.onMove(TouchMoveEvent(1.0, listOf(touch(location)), listOf(touch(location)), emptyList()), chartSupport)).isEqualTo(EventConsumption.Ignored)

    assertThat(end(location)).isEqualTo(EventConsumption.Ignored)
    assertThat(taps).isEmpty()
  }

  @Test
  fun `a cancelled touch ends the gesture`() {
    start(location)
    assertThat(support.onCancel(TouchCancelEvent(1.0, listOf(touch(location)), emptyList(), emptyList()), chartSupport)).isEqualTo(EventConsumption.Ignored)

    assertThat(end(location)).isEqualTo(EventConsumption.Ignored)
    assertThat(taps).isEmpty()
  }

  @Test
  fun `a second finger ends the gesture`() {
    val secondFinger = Touch(TouchId(2), Coordinates(110.0, 100.0))
    start(location)
    assertThat(support.onStart(TouchStartEvent(1.0, listOf(secondFinger), listOf(touch(location), secondFinger), emptyList()), chartSupport)).isEqualTo(EventConsumption.Ignored)
    assertThat(support.onEnd(TouchEndEvent(1.0, listOf(secondFinger), listOf(touch(location)), emptyList()), chartSupport)).isEqualTo(EventConsumption.Ignored)

    assertThat(end(location)).isEqualTo(EventConsumption.Ignored)
    assertThat(taps).isEmpty()
  }

  /**
   * The start of the second touch is missing if a layer above consumed it
   */
  @Test
  fun `an end without a start of its own is no second tap`() {
    start(location)
    end(location)

    assertThat(end(location)).isEqualTo(EventConsumption.Ignored)
    assertThat(taps).containsExactly(location)
  }

  @Test
  fun `asks the actions in order until one consumes the tap`() {
    val asked = mutableListOf<String>()
    val support = SingleTapGestureSupport()
    support.onTap { asked.add("ignores"); EventConsumption.Ignored }
    support.onTap { asked.add("consumes"); EventConsumption.Consumed }
    support.onTap { asked.add("never asked"); EventConsumption.Consumed }

    assertThat(support.onStart(startEvent(location), chartSupport)).isEqualTo(EventConsumption.Ignored)
    assertThat(support.onEnd(endEvent(location), chartSupport)).isEqualTo(EventConsumption.Consumed)

    assertThat(asked).containsExactly("ignores", "consumes")
  }

  @IgnorableReturnValue
  private fun start(coordinates: Coordinates): EventConsumption = support.onStart(startEvent(coordinates), chartSupport)

  @IgnorableReturnValue
  private fun end(coordinates: Coordinates): EventConsumption = support.onEnd(endEvent(coordinates), chartSupport)

  private fun startEvent(coordinates: Coordinates) = TouchStartEvent(1.0, listOf(touch(coordinates)), listOf(touch(coordinates)), emptyList())

  private fun endEvent(coordinates: Coordinates) = TouchEndEvent(1.0, listOf(touch(coordinates)), emptyList(), emptyList())

  private fun touch(coordinates: Coordinates) = Touch(TouchId(1), coordinates)
}
