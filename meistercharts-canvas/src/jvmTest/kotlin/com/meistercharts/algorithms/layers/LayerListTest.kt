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
package com.meistercharts.algorithms.layers

import assertk.*
import assertk.assertions.*
import com.meistercharts.canvas.ChartSupport
import com.meistercharts.canvas.MockCanvas
import com.meistercharts.canvas.mock.MockLayerPaintingContext
import com.meistercharts.events.EventConsumption
import org.junit.jupiter.api.Test

class LayerListTest {
  private val chartSupport = ChartSupport(MockCanvas())
  private val log = mutableListOf<String>()

  @Test
  fun `every event reaches the layer painted last first, then the layers below`() {
    val layerList = LayerList(RecordingLayer("bottom", log), LayerWithoutHandlers(), RecordingLayer("top", log))

    val answers = oneEventPerHandlerMethod.map { layerList.handle(it, chartSupport) }

    assertThat(log).isEqualTo(oneEventPerHandlerMethod.flatMap { listOf("top ${it::class.simpleName}", "bottom ${it::class.simpleName}") })
    assertThat(answers).each { it.isEqualTo(EventConsumption.Ignored) }
  }

  @Test
  fun `a layer that consumes an event hides it from the layers below`() {
    val layerList = LayerList(RecordingLayer("bottom", log), RecordingLayer("top", log, EventConsumption.Consumed))

    val answers = oneEventPerHandlerMethod.map { layerList.handle(it, chartSupport) }

    assertThat(log).isEqualTo(oneEventPerHandlerMethod.map { "top ${it::class.simpleName}" })
    assertThat(answers).each { it.isEqualTo(EventConsumption.Consumed) }
  }

  @Test
  fun `the layers are laid out and painted from bottom to top`() {
    val layerList = LayerList(RecordingLayer("bottom", log), RecordingLayer("top", log))
    val paintingContext = MockLayerPaintingContext()

    layerList.layout(paintingContext)
    layerList.paint(paintingContext)

    assertThat(log).containsExactly("bottom layout", "top layout", "bottom paint", "top paint")
  }

  @Test
  fun `removing the list removes each of its layers`() {
    LayerList(RecordingLayer("bottom", log), RecordingLayer("top", log)).removed()

    assertThat(log).containsExactlyInAnyOrder("bottom removed", "top removed")
  }
}
