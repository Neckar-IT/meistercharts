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
package com.meistercharts.canvas.paintable

import assertk.*
import assertk.assertions.*
import com.meistercharts.canvas.ChartSupport
import com.meistercharts.canvas.MockCanvas
import it.neckar.geometry.Coordinates
import org.junit.jupiter.api.Test

class ButtonTest {
  private val chartSupport = ChartSupport(MockCanvas())
  private val location = Coordinates(3.0, 4.0)
  private val events = mutableListOf<ButtonPressedEvent>()

  private val button = Button(buttonPainter = { _, _, _, _ -> }, width = 40.0, height = 20.0).apply {
    action { events.add(it) }
  }

  @Test
  fun `a press and a release fire the action once`() {
    button.onDown()
    assertThat(button.state.pressed).isTrue()
    assertThat(events).isEmpty()

    button.onUp(chartSupport, location)
    assertThat(button.state.pressed).isFalse()
    assertThat(events).containsExactly(ButtonPressedEvent(chartSupport, location, button))
  }

  @Test
  fun `a release without a press fires nothing`() {
    button.onUp(chartSupport, location)

    assertThat(events).isEmpty()
  }

  @Test
  fun `a pointer that leaves the pressed button cancels the press`() {
    button.hover()
    button.onDown()
    button.noHover()
    assertThat(button.state).isEqualTo(ButtonState.default)

    button.onUp(chartSupport, location)
    assertThat(events).isEmpty()
  }

  @Test
  fun `leaving cancels a press that no move preceded`() {
    button.onDown()
    button.noHover()
    assertThat(button.state).isEqualTo(ButtonState.default)

    button.onUp(chartSupport, location)
    assertThat(events).isEmpty()
  }

  @Test
  fun `a disabled button cannot be pressed`() {
    button.state = ButtonState.disabled

    button.onDown()
    button.onUp(chartSupport, location)

    assertThat(button.state).isEqualTo(ButtonState.disabled)
    assertThat(events).isEmpty()
  }

  @Test
  fun `releasing a button that was disabled during the press ends the press without firing`() {
    button.onDown()
    button.state = button.state.copy(enabled = false)
    button.onUp(chartSupport, location)

    button.state = button.state.copy(enabled = true)
    assertThat(button.state.pressed).isFalse()

    button.onUp(chartSupport, location)
    assertThat(events).isEmpty()
  }

  @Test
  fun `an action can disable its own button`() {
    button.action { it.target.state = it.target.state.copy(enabled = false) }

    button.onDown()
    button.onUp(chartSupport, location)

    assertThat(button.state).isEqualTo(ButtonState.disabled)
  }

  @Test
  fun `selected follows the state and changes only its selected flag`() {
    button.hover()

    button.toggleSelected()
    assertThat(button.state).isEqualTo(ButtonState(hover = true, selected = true))

    button.state = ButtonState(focused = true)
    assertThat(button.selected).isFalse()
  }
}
