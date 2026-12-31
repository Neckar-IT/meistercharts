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
package com.meistercharts.fx

import assertk.*
import assertk.assertions.*
import it.neckar.events.KeyCode
import it.neckar.events.KeyStroke
import it.neckar.events.ModifierCombination
import it.neckar.events.MouseButton
import javafx.event.EventTarget
import javafx.event.EventType
import javafx.scene.canvas.Canvas
import javafx.scene.input.KeyEvent
import javafx.scene.input.MouseEvent
import javafx.scene.input.TouchEvent
import javafx.scene.input.TouchPoint
import org.junit.jupiter.api.Test
import javafx.scene.input.KeyCode as FxKeyCode

class ChartingUtilsFXTest {
  /**
   * The touch point that is released is *not* the one on the canvas.
   * Therefore, the remaining touch point on the canvas must be reported as target touch.
   */
  @Test
  fun testConvertEndKeepsRemainingTouchOnCanvas() {
    val canvas = Canvas()
    val otherNode = Canvas()

    val released = touchPoint(id = 1, state = TouchPoint.State.RELEASED, target = otherNode)
    val stillDown = touchPoint(id = 2, state = TouchPoint.State.MOVED, target = canvas)

    val converted = touchReleasedEvent(released, stillDown).convertEnd(canvas)

    assertThat(converted.touches.map { it.touchId.id }).containsExactly(2)
    assertThat(converted.changedTouches.map { it.touchId.id }).isEmpty()
    assertThat(converted.targetTouches.map { it.touchId.id }).containsExactly(2)
  }

  /**
   * The touch point that is released is the one on the canvas.
   * The remaining touch point belongs to another node and must therefore not be reported as target touch.
   */
  @Test
  fun testConvertEndSkipsRemainingTouchOnOtherNode() {
    val canvas = Canvas()
    val otherNode = Canvas()

    val released = touchPoint(id = 1, state = TouchPoint.State.RELEASED, target = canvas)
    val stillDown = touchPoint(id = 2, state = TouchPoint.State.MOVED, target = otherNode)

    val converted = touchReleasedEvent(released, stillDown).convertEnd(canvas)

    assertThat(converted.touches.map { it.touchId.id }).containsExactly(2)
    assertThat(converted.changedTouches.map { it.touchId.id }).containsExactly(1)
    assertThat(converted.targetTouches.map { it.touchId.id }).isEmpty()
  }

  /**
   * An entry is caused by no button at all, so [extractButton] throws on it - only the held-button flags answer which
   * button carries the gesture that is re-entering.
   */
  @Test
  fun testExtractHeldButtonReadsTheFlagsNotTheCause() {
    assertThat(mouseEnteredEvent(primaryButtonDown = true).extractHeldButton()).isEqualTo(MouseButton.Primary)
    assertThat(mouseEnteredEvent(secondaryButtonDown = true).extractHeldButton()).isEqualTo(MouseButton.Secondary)
    assertThat(mouseEnteredEvent(middleButtonDown = true).extractHeldButton()).isEqualTo(MouseButton.Middle)
  }

  @Test
  fun testExtractHeldButtonWithoutAnyButton() {
    assertThat(mouseEnteredEvent().extractHeldButton()).isNull()
  }

  /**
   * [KeyCode] holds HTML codes. JavaFX gives several of these keys the HTML code of another key: its period has the code of the HTML delete key.
   */
  @Test
  fun `a pressed or released key has its HTML key code`() {
    val htmlCodes = mapOf(
      FxKeyCode.A to 65,
      FxKeyCode.ADD to 107,
      FxKeyCode.ENTER to 13,
      FxKeyCode.INSERT to 45,
      FxKeyCode.DELETE to 46,
      FxKeyCode.SEMICOLON to 186,
      FxKeyCode.PLUS to 187,
      FxKeyCode.EQUALS to 187,
      FxKeyCode.COMMA to 188,
      FxKeyCode.MINUS to 189,
      FxKeyCode.PERIOD to 190,
      FxKeyCode.SLASH to 191,
      FxKeyCode.OPEN_BRACKET to 219,
      FxKeyCode.BACK_SLASH to 220,
      FxKeyCode.CLOSE_BRACKET to 221,
    )

    assertThat(htmlCodes.mapValues { (key, _) -> keyEvent(KeyEvent.KEY_PRESSED, key).convertDown().keyStroke.keyCode.code }).isEqualTo(htmlCodes)
    assertThat(htmlCodes.mapValues { (key, _) -> keyEvent(KeyEvent.KEY_RELEASED, key).convertUp().keyStroke.keyCode.code }).isEqualTo(htmlCodes)
  }

  @Test
  fun `a pressed key keeps its modifiers`() {
    val converted = keyEvent(KeyEvent.KEY_PRESSED, FxKeyCode.D, control = true).convertDown()

    assertThat(converted.keyStroke).isEqualTo(KeyStroke(KeyCode('D'), ModifierCombination.Control))
  }

  private fun keyEvent(type: EventType<KeyEvent>, code: FxKeyCode, control: Boolean = false): KeyEvent {
    return KeyEvent(type, "", "", code, false, control, false, false)
  }

  private fun mouseEnteredEvent(
    primaryButtonDown: Boolean = false,
    middleButtonDown: Boolean = false,
    secondaryButtonDown: Boolean = false,
  ): MouseEvent {
    return MouseEvent(
      MouseEvent.MOUSE_ENTERED, 0.0, 0.0, 0.0, 0.0, javafx.scene.input.MouseButton.NONE, 0,
      false, false, false, false,
      primaryButtonDown, middleButtonDown, secondaryButtonDown,
      false, false, false, null
    )
  }

  private fun touchPoint(id: Int, state: TouchPoint.State, target: EventTarget): TouchPoint {
    return TouchPoint(id, state, 0.0, 0.0, 0.0, 0.0, target, null)
  }

  private fun touchReleasedEvent(vararg touchPoints: TouchPoint): TouchEvent {
    return TouchEvent(TouchEvent.TOUCH_RELEASED, touchPoints.first(), touchPoints.toList(), 1, false, false, false, false)
  }
}
