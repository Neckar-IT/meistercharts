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
import com.meistercharts.color.Color
import org.junit.jupiter.api.Test

class JavaFxColorTest {
  @Test
  fun testConversion() {
    assertThat(Color.web("#123456").toJavaFx().toString()).isEqualTo("0x123456ff")
    assertThat(Color.web("rgba(255, 0, 0, 0.3)").toJavaFx().toString()).isEqualTo("0xff00004d")
    assertThat(Color.web("rgb(255, 0, 0)").toJavaFx().toString()).isEqualTo("0xff0000ff")
  }

  @Test
  fun `a JavaFX color keeps its opacity`() {
    assertThat(javafx.scene.paint.Color.rgb(255, 0, 0, 0.25).toColor()).isEqualTo(Color.rgba(255, 0, 0, 0.25))
  }
}
