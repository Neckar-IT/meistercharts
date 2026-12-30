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

class DelegatingLayerTest {
  private val chartSupport = ChartSupport(MockCanvas())
  private val log = mutableListOf<String>()

  @Test
  fun `every event reaches the delegate and its answer comes back`() {
    val layer = RecordingLayer("delegate", log, EventConsumption.Consumed).visibleIf { true }

    val answers = oneEventPerHandlerMethod.map { layer.handle(it, chartSupport) }

    assertThat(log).isEqualTo(oneEventPerHandlerMethod.map { "delegate ${it::class.simpleName}" })
    assertThat(answers).each { it.isEqualTo(EventConsumption.Consumed) }
  }

  @Test
  fun `an invisible delegate receives no event`() {
    val layer = RecordingLayer("delegate", log, EventConsumption.Consumed).visibleIf { false }

    val answers = oneEventPerHandlerMethod.map { layer.handle(it, chartSupport) }

    assertThat(log).isEmpty()
    assertThat(answers).each { it.isEqualTo(EventConsumption.Ignored) }
  }

  @Test
  fun `an invisible delegate receives the events if delegateEventsIfInvisible is set`() {
    val layer = RecordingLayer("delegate", log, EventConsumption.Consumed).visibleIf(delegateEventsIfInvisible = true) { false }

    oneEventPerHandlerMethod.forEach { assertThat(layer.handle(it, chartSupport)).isEqualTo(EventConsumption.Consumed) }

    assertThat(log).hasSize(oneEventPerHandlerMethod.size)
  }

  @Test
  fun `events are ignored if the delegate has no handlers`() {
    val layer = LayerWithoutHandlers().visibleIf { true }

    val answers = oneEventPerHandlerMethod.map { layer.handle(it, chartSupport) }

    assertThat(answers).each { it.isEqualTo(EventConsumption.Ignored) }
  }

  @Test
  fun `only a visible delegate is laid out and painted`() {
    var visible = false
    val layer = RecordingLayer("delegate", log).visibleIf { visible }
    val paintingContext = MockLayerPaintingContext()

    layer.layout(paintingContext)
    layer.paint(paintingContext)
    assertThat(log).isEmpty()

    visible = true
    layer.layout(paintingContext)
    layer.paint(paintingContext)
    assertThat(log).containsExactly("delegate layout", "delegate paint")
  }

  @Test
  fun `removing the layer removes the delegate`() {
    RecordingLayer("delegate", log).visibleIf { true }.removed()

    assertThat(log).containsExactly("delegate removed")
  }

  @Test
  fun `a layer delegates to its delegate and to the delegate of its delegate`() {
    val innermost = LayerWithoutHandlers()
    val inner = innermost.visibleIf { true }
    val outer = inner.visibleIf { true }

    assertThat(outer.isDelegatingTo(inner)).isTrue()
    assertThat(outer.isDelegatingTo(innermost)).isTrue()
    assertThat(inner.isDelegatingTo(outer)).isFalse()
    assertThat(innermost.isDelegatingTo(innermost)).isFalse()
  }
}
