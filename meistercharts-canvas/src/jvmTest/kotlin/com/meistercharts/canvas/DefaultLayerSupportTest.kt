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
package com.meistercharts.canvas

import assertk.*
import assertk.assertions.*
import com.meistercharts.algorithms.layers.LayerType
import com.meistercharts.algorithms.layers.LayerWithoutHandlers
import com.meistercharts.algorithms.layers.RecordingLayer
import com.meistercharts.algorithms.layers.oneEventPerHandlerMethod
import com.meistercharts.events.EventConsumption
import com.meistercharts.loop.PaintingLoopIndex
import it.neckar.events.KeyDownEvent
import it.neckar.events.KeyTypeEvent
import it.neckar.events.KeyUpEvent
import it.neckar.events.MouseClickEvent
import it.neckar.events.MouseDoubleClickEvent
import it.neckar.events.MouseDownEvent
import it.neckar.events.MouseDragEvent
import it.neckar.events.MouseMoveEvent
import it.neckar.events.MouseUpEvent
import it.neckar.events.MouseWheelEvent
import it.neckar.events.PointerCancelEvent
import it.neckar.events.PointerDownEvent
import it.neckar.events.PointerEnterEvent
import it.neckar.events.PointerLeaveEvent
import it.neckar.events.PointerMoveEvent
import it.neckar.events.PointerOutEvent
import it.neckar.events.PointerOverEvent
import it.neckar.events.PointerUpEvent
import it.neckar.events.TouchCancelEvent
import it.neckar.events.TouchEndEvent
import it.neckar.events.TouchMoveEvent
import it.neckar.events.TouchStartEvent
import it.neckar.events.UiEvent
import org.junit.jupiter.api.Test

class DefaultLayerSupportTest {
  private val canvas = MockCanvas()
  private val layerSupport = ChartSupport(canvas).layerSupport
  private val log = mutableListOf<String>()

  @Test
  fun `every event of the canvas reaches the topmost layer first, then the layers below`() {
    layerSupport.layers.addLayer(RecordingLayer("bottom", log))
    layerSupport.layers.addLayer(LayerWithoutHandlers())
    layerSupport.layers.addLayer(RecordingLayer("top", log))

    val answers = oneEventPerHandlerMethod.map { canvas.notify(it) }

    assertThat(log).isEqualTo(oneEventPerHandlerMethod.flatMap { listOf("top ${it::class.simpleName}", "bottom ${it::class.simpleName}") })
    assertThat(answers).each { it.isEqualTo(EventConsumption.Ignored) }
  }

  @Test
  fun `a layer that consumes an event hides it from the layers below`() {
    layerSupport.layers.addLayer(RecordingLayer("bottom", log))
    layerSupport.layers.addLayer(RecordingLayer("top", log, EventConsumption.Consumed))

    val answers = oneEventPerHandlerMethod.map { canvas.notify(it) }

    assertThat(log).isEqualTo(oneEventPerHandlerMethod.map { "top ${it::class.simpleName}" })
    assertThat(answers).each { it.isEqualTo(EventConsumption.Consumed) }
  }

  @Test
  fun `all layers are laid out before the first one is painted`() {
    layerSupport.layers.addLayer(RecordingLayer("content", log))
    layerSupport.layers.addLayer(RecordingLayer("background", log, type = LayerType.Background))

    paint()

    assertThat(log).containsExactly("background layout", "content layout", "background paint", "content paint")
    assertThat(layerSupport.paintStatisticsSupport.paintingStatsList).isEmpty()
  }

  @Test
  fun `recording the statistics paints in the same order and stores one duration per layer`() {
    layerSupport.recordPaintStatistics = true
    layerSupport.layers.addLayer(RecordingLayer("content", log))
    layerSupport.layers.addLayer(RecordingLayer("background", log, type = LayerType.Background))

    paint()

    assertThat(log).containsExactly("background layout", "content layout", "background paint", "content paint")
    val stats = layerSupport.paintStatisticsSupport.paintingStatsList.single()
    assertThat(stats.frameTimestamp).isEqualTo(1000.0)
    assertThat(stats.layerPaintDurations.paintDurations.map { it.key }).isEqualTo(layerSupport.layers.layers)
  }

  private fun paint() {
    layerSupport.paint(1000.0, 500.0, 16.0, PaintingLoopIndex(1), DirtyReasonBitSet.empty)
  }

  private fun MockCanvas.notify(event: UiEvent): EventConsumption = when (event) {
    is MouseClickEvent -> mouseEvents.notifyClick(event)
    is MouseDownEvent -> mouseEvents.notifyDown(event)
    is MouseUpEvent -> mouseEvents.notifyUp(event)
    is MouseDoubleClickEvent -> mouseEvents.notifyDoubleClick(event)
    is MouseMoveEvent -> mouseEvents.notifyMove(event)
    is MouseDragEvent -> mouseEvents.notifyDrag(event)
    is MouseWheelEvent -> mouseEvents.notifyWheel(event)
    is KeyDownEvent -> keyEvents.notifyDown(event)
    is KeyUpEvent -> keyEvents.notifyUp(event)
    is KeyTypeEvent -> keyEvents.notifyTyped(event)
    is PointerOverEvent -> pointerEvents.notifyOver(event)
    is PointerEnterEvent -> pointerEvents.notifyEnter(event)
    is PointerDownEvent -> pointerEvents.notifyDown(event)
    is PointerMoveEvent -> pointerEvents.notifyMove(event)
    is PointerUpEvent -> pointerEvents.notifyUp(event)
    is PointerCancelEvent -> pointerEvents.notifyCancel(event)
    is PointerOutEvent -> pointerEvents.notifyOut(event)
    is PointerLeaveEvent -> pointerEvents.notifyLeave(event)
    is TouchStartEvent -> touchEvents.notifyOnStart(event)
    is TouchEndEvent -> touchEvents.notifyOnEnd(event)
    is TouchMoveEvent -> touchEvents.notifyOnMove(event)
    is TouchCancelEvent -> touchEvents.notifyOnCancel(event)
    else -> error("The canvas has no broker for $event")
  }
}
