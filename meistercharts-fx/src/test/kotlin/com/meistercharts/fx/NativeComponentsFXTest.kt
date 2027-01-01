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

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import com.meistercharts.canvas.components.Choice
import com.meistercharts.canvas.components.NativeComponentsSupport
import it.neckar.open.javafx.test.JavaFxTest
import javafx.scene.control.ChoiceBox
import org.junit.jupiter.api.Test

@JavaFxTest
class NativeComponentsFXTest {
  private val support = NativeComponentsSupport()
  private val components = NativeComponentsFX(support)

  @Suppress("UNCHECKED_CAST") // NativeComponentsFX creates the only child of these tests as ChoiceBox<Choice>
  private fun choiceBox(): ChoiceBox<Choice> = components.children.single() as ChoiceBox<Choice>

  @Test
  fun `new choices keep a selection they still contain`() {
    val comboBox = support.addComboBox {
      choices = listOf(Choice("a"), Choice("b"))
      selected = Choice("b")
    }

    comboBox.choices = listOf(Choice("b"), Choice("c"))

    assertThat(comboBox.selected).isEqualTo(Choice("b"))
    assertThat(choiceBox().value).isEqualTo(Choice("b"))
  }

  @Test
  fun `new choices without the selected one clear the selection`() {
    val comboBox = support.addComboBox {
      choices = listOf(Choice("a"), Choice("b"))
      selected = Choice("a")
    }

    comboBox.choices = listOf(Choice("b"), Choice("c"))

    assertThat(comboBox.selected).isNull()
    assertThat(choiceBox().value).isNull()
  }
}
