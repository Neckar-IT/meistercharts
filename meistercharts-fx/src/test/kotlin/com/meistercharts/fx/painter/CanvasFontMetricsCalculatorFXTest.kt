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
package com.meistercharts.fx.painter

import assertk.*
import assertk.assertions.*
import com.meistercharts.font.FontDescriptor
import com.meistercharts.font.FontSize
import com.meistercharts.fx.font.CanvasFontMetricsCalculatorFX
import it.neckar.open.javafx.JavaFxTimer
import it.neckar.open.javafx.test.JavaFxTest
import org.junit.jupiter.api.Test

@JavaFxTest
class CanvasFontMetricsCalculatorFXTest {
  @Test
  fun testPLineDescent() {
    val fontSizes = listOf(200.0, 201.1874, 201.189, 203.0, 203.89)

    val descents = JavaFxTimer.runAndWait {
      val calculator = CanvasFontMetricsCalculatorFX()
      fontSizes.map { calculator.calculatePLineDescent(FontDescriptor(size = FontSize(it))) }
    }

    descents.forEach { assertThat(it).isBetween(30.0, 50.0) }
  }
}
