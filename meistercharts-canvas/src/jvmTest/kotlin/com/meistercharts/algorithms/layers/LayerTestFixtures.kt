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

import com.meistercharts.canvas.ChartSupport
import com.meistercharts.canvas.events.CanvasKeyEventHandler
import com.meistercharts.canvas.events.CanvasMouseEventHandler
import com.meistercharts.canvas.events.CanvasPointerEventHandler
import com.meistercharts.canvas.events.CanvasTouchEventHandler
import com.meistercharts.events.EventConsumption
import it.neckar.events.KeyCode
import it.neckar.events.KeyDownEvent
import it.neckar.events.KeyStroke
import it.neckar.events.KeyTypeEvent
import it.neckar.events.KeyUpEvent
import it.neckar.events.MouseButton
import it.neckar.events.MouseClickEvent
import it.neckar.events.MouseDoubleClickEvent
import it.neckar.events.MouseDownEvent
import it.neckar.events.MouseDragEvent
import it.neckar.events.MouseMoveEvent
import it.neckar.events.MouseUpEvent
import it.neckar.events.MouseWheelEvent
import it.neckar.events.Pointer
import it.neckar.events.PointerCancelEvent
import it.neckar.events.PointerDownEvent
import it.neckar.events.PointerEnterEvent
import it.neckar.events.PointerId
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
import it.neckar.geometry.Coordinates

private val keyStroke = KeyStroke(KeyCode('A'))
private val pointer = Pointer(PointerId(1), Coordinates.origin)

/**
 * One event for each method of the four event handlers of a [Layer]
 */
internal val oneEventPerHandlerMethod: List<UiEvent> = listOf(
  MouseClickEvent(1.0, Coordinates.origin, MouseButton.Primary),
  MouseDownEvent(1.0, Coordinates.origin, MouseButton.Primary),
  MouseUpEvent(1.0, Coordinates.origin, MouseButton.Primary),
  MouseDoubleClickEvent(1.0, Coordinates.origin, MouseButton.Primary),
  MouseMoveEvent(1.0, Coordinates.origin),
  MouseDragEvent(1.0, Coordinates.origin, MouseButton.Primary),
  MouseWheelEvent(1.0, Coordinates.origin, 1.0),
  KeyDownEvent(1.0, "A", keyStroke),
  KeyUpEvent(1.0, "A", keyStroke),
  KeyTypeEvent(1.0, "A", keyStroke),
  PointerOverEvent(1.0, pointer),
  PointerEnterEvent(1.0, pointer),
  PointerDownEvent(1.0, pointer),
  PointerMoveEvent(1.0, pointer),
  PointerUpEvent(1.0, pointer),
  PointerCancelEvent(1.0, pointer),
  PointerOutEvent(1.0, pointer),
  PointerLeaveEvent(1.0, pointer),
  TouchStartEvent(1.0, emptyList(), emptyList(), emptyList()),
  TouchEndEvent(1.0, emptyList(), emptyList(), emptyList()),
  TouchMoveEvent(1.0, emptyList(), emptyList(), emptyList()),
  TouchCancelEvent(1.0, emptyList(), emptyList(), emptyList()),
)

/**
 * Passes the event to the handler method of this layer that takes it. Returns null if the layer has no such handler.
 */
@Suppress("DEPRECATION") // pointer events and mouse clicks are still forwarded
internal fun Layer.handle(event: UiEvent, chartSupport: ChartSupport): EventConsumption? = when (event) {
  is MouseClickEvent -> mouseEventHandler?.onClick(event, chartSupport)
  is MouseDownEvent -> mouseEventHandler?.onDown(event, chartSupport)
  is MouseUpEvent -> mouseEventHandler?.onUp(event, chartSupport)
  is MouseDoubleClickEvent -> mouseEventHandler?.onDoubleClick(event, chartSupport)
  is MouseMoveEvent -> mouseEventHandler?.onMove(event, chartSupport)
  is MouseDragEvent -> mouseEventHandler?.onDrag(event, chartSupport)
  is MouseWheelEvent -> mouseEventHandler?.onWheel(event, chartSupport)
  is KeyDownEvent -> keyEventHandler?.onDown(event, chartSupport)
  is KeyUpEvent -> keyEventHandler?.onUp(event, chartSupport)
  is KeyTypeEvent -> keyEventHandler?.onType(event, chartSupport)
  is PointerOverEvent -> pointerEventHandler?.onOver(event, chartSupport)
  is PointerEnterEvent -> pointerEventHandler?.onEnter(event, chartSupport)
  is PointerDownEvent -> pointerEventHandler?.onDown(event, chartSupport)
  is PointerMoveEvent -> pointerEventHandler?.onMove(event, chartSupport)
  is PointerUpEvent -> pointerEventHandler?.onUp(event, chartSupport)
  is PointerCancelEvent -> pointerEventHandler?.onCancel(event, chartSupport)
  is PointerOutEvent -> pointerEventHandler?.onOut(event, chartSupport)
  is PointerLeaveEvent -> pointerEventHandler?.onLeave(event, chartSupport)
  is TouchStartEvent -> touchEventHandler?.onStart(event, chartSupport)
  is TouchEndEvent -> touchEventHandler?.onEnd(event, chartSupport)
  is TouchMoveEvent -> touchEventHandler?.onMove(event, chartSupport)
  is TouchCancelEvent -> touchEventHandler?.onCancel(event, chartSupport)
  else -> error("No handler method takes $event")
}

/**
 * Writes its [name] and what happened to it to [log], which several layers can share to show their order.
 * Answers every event with [answer].
 */
internal class RecordingLayer(
  private val name: String,
  private val log: MutableList<String>,
  private val answer: EventConsumption = EventConsumption.Ignored,
  override val type: LayerType = LayerType.Content,
) : AbstractLayer() {

  private fun record(event: UiEvent): EventConsumption {
    log.add("$name ${event::class.simpleName}")
    return answer
  }

  override fun layout(paintingContext: LayerPaintingContext) {
    super.layout(paintingContext)
    log.add("$name layout")
  }

  override fun paint(paintingContext: LayerPaintingContext) {
    log.add("$name paint")
  }

  override fun removed() {
    super.removed()
    log.add("$name removed")
  }

  override val mouseEventHandler: CanvasMouseEventHandler = object : CanvasMouseEventHandler {
    @Deprecated("In most cases onDown and onUp should be used instead")
    override fun onClick(event: MouseClickEvent, chartSupport: ChartSupport): EventConsumption = record(event)
    override fun onDown(event: MouseDownEvent, chartSupport: ChartSupport): EventConsumption = record(event)
    override fun onUp(event: MouseUpEvent, chartSupport: ChartSupport): EventConsumption = record(event)
    override fun onDoubleClick(event: MouseDoubleClickEvent, chartSupport: ChartSupport): EventConsumption = record(event)
    override fun onMove(event: MouseMoveEvent, chartSupport: ChartSupport): EventConsumption = record(event)
    override fun onDrag(event: MouseDragEvent, chartSupport: ChartSupport): EventConsumption = record(event)
    override fun onWheel(event: MouseWheelEvent, chartSupport: ChartSupport): EventConsumption = record(event)
  }

  override val keyEventHandler: CanvasKeyEventHandler = object : CanvasKeyEventHandler {
    override fun onDown(event: KeyDownEvent, chartSupport: ChartSupport): EventConsumption = record(event)
    override fun onUp(event: KeyUpEvent, chartSupport: ChartSupport): EventConsumption = record(event)
    override fun onType(event: KeyTypeEvent, chartSupport: ChartSupport): EventConsumption = record(event)
  }

  @Deprecated("Pointer events are not supported")
  override val pointerEventHandler: CanvasPointerEventHandler = object : CanvasPointerEventHandler {
    override fun onOver(event: PointerOverEvent, chartSupport: ChartSupport): EventConsumption = record(event)
    override fun onEnter(event: PointerEnterEvent, chartSupport: ChartSupport): EventConsumption = record(event)
    override fun onDown(event: PointerDownEvent, chartSupport: ChartSupport): EventConsumption = record(event)
    override fun onMove(event: PointerMoveEvent, chartSupport: ChartSupport): EventConsumption = record(event)
    override fun onUp(event: PointerUpEvent, chartSupport: ChartSupport): EventConsumption = record(event)
    override fun onCancel(event: PointerCancelEvent, chartSupport: ChartSupport): EventConsumption = record(event)
    override fun onOut(event: PointerOutEvent, chartSupport: ChartSupport): EventConsumption = record(event)
    override fun onLeave(event: PointerLeaveEvent, chartSupport: ChartSupport): EventConsumption = record(event)
  }

  override val touchEventHandler: CanvasTouchEventHandler = object : CanvasTouchEventHandler {
    override fun onStart(event: TouchStartEvent, chartSupport: ChartSupport): EventConsumption = record(event)
    override fun onEnd(event: TouchEndEvent, chartSupport: ChartSupport): EventConsumption = record(event)
    override fun onMove(event: TouchMoveEvent, chartSupport: ChartSupport): EventConsumption = record(event)
    override fun onCancel(event: TouchCancelEvent, chartSupport: ChartSupport): EventConsumption = record(event)
  }
}

/**
 * A layer without any event handler
 */
internal class LayerWithoutHandlers : AbstractLayer() {
  override val type: LayerType = LayerType.Content

  override fun paint(paintingContext: LayerPaintingContext) {
  }
}
