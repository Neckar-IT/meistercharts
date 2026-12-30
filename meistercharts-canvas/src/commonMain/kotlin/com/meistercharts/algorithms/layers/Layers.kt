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

import com.meistercharts.canvas.LayerIndex
import com.meistercharts.canvas.LayerPaintDuration
import com.meistercharts.canvas.LayerPaintDurations
import com.meistercharts.canvas.PaintingStats
import com.meistercharts.canvas.saved
import com.meistercharts.charts.ChartId
import it.neckar.open.annotations.HotPath
import it.neckar.open.annotations.HotPathAllocation
import it.neckar.open.annotations.HotPathBoundary
import it.neckar.open.collections.fastForEach
import it.neckar.open.collections.fastForEachIndexed
import kotlin.time.DurationUnit
import kotlin.time.measureTime

/**
 * A collection of [Layer]s that paints its elements in a certain order.
 */
class Layers(val chartId: ChartId) {

  /**
   * Annotated values are relevant for painting.
   * Which might be different to the [LayoutOrder]
   */
  @Retention(AnnotationRetention.SOURCE)
  @Target(AnnotationTarget.PROPERTY, AnnotationTarget.TYPE, AnnotationTarget.LOCAL_VARIABLE)
  annotation class PaintingOrder

  /**
   * Annotated values are relevant for layout.
   * Which might be different to the [PaintingOrder]
   */
  @Retention(AnnotationRetention.SOURCE)
  @Target(AnnotationTarget.PROPERTY, AnnotationTarget.TYPE, AnnotationTarget.LOCAL_VARIABLE)
  annotation class LayoutOrder

  /**
   * The last element of this collection will be drawn last.
   *
   * First element in this list is painted first, last element is painted last.
   */
  @PaintingOrder
  private val layersListPainting = mutableListOf<Layer>()

  /**
   * Contains the *same* layers as [layersListPainting].
   * But the order might be different (if necessary).
   *
   * This list exists because sometimes the layout order is different from the painting oder.
   *
   * First element in this list is layouted first, last element is layouted last.
   */
  @LayoutOrder
  private val layersListLayout = mutableListOf<Layer>()

  /**
   * The number of [Layer]s found in this [Layers]
   */
  val size: Int
    get() = layersListPainting.size

  /**
   * @return whether this [Layers] is empty or not
   */
  @HotPath
  fun isEmpty(): Boolean = layersListPainting.isEmpty()

  /**
   * @return the [Layer]s in painting order
   */
  val layers: @PaintingOrder List<Layer>
    get() = layersListPainting

  /**
   * Cached interaction order (reversed [layers]). Invalidated on every mutation of
   * [layersListPainting]; rebuilt lazily on the next [layersOrderedForInteraction] read.
   * Deliberately a snapshot copy (not a live reversed view): event handlers may remove their own
   * layer while the dispatch iterates this list.
   */
  private var layersOrderedForInteractionCache: List<Layer>? = null

  /**
   * Returns the layers in the order they process mouse/keyboard events
   */
  val layersOrderedForInteraction: List<Layer>
    get() = layersOrderedForInteractionCache ?: layers.reversed().also { layersOrderedForInteractionCache = it }

  /**
   * Returns the first layer of the given type or null
   * Takes delegating layers into consideration
   */
  inline fun <reified T : Layer> byType(): T? {
    layers.fastForEach {
      if (it is T) {
        return it
      }

      if (it is DelegatingLayer<*> && it.delegate is T) {
        return it.delegate
      }
    }

    return null
  }

  /**
   * Adds the given [Layer] to this collection.
   *
   * The layer is placed above the top most layer with the same [LayerType].
   *
   * Returns the painting index for callers that need it. The mutation effect (layer added to the
   * collection) is the primary goal, so the return value may be ignored.
   */
  @IgnorableReturnValue
  fun addLayer(layer: Layer): @PaintingOrder Int {
    @PaintingOrder val insertionIndex = layersListPainting.indexOfLast {
      it.type.sameOrBelow(layer.type)
    } + 1

    this.layersListPainting.add(insertionIndex, layer)
    this.layersListLayout.add(insertionIndex, layer)
    layersOrderedForInteractionCache = null
    return insertionIndex
  }

  /**
   * Inserts [layer] at the specified [paintingIndex] and [layoutIndex] (if provided).
   */
  fun addLayerAt(layer: Layer, paintingIndex: @PaintingOrder Int, layoutIndex: @LayoutOrder Int = paintingIndex) {
    layersListPainting.add(paintingIndex, layer)
    layersListLayout.add(layoutIndex, layer)
    layersOrderedForInteractionCache = null
  }

  /**
   * Adds the layer below the given anchor layer
   */
  fun addLayerBelow(layer: Layer, anchor: Layer) {
    val index = findLayerIndex(anchor)
    require(index >= 0) { "Anchor layer not found" }
    layersListPainting.add(index, layer)
    layersListLayout.add(index, layer)
    layersOrderedForInteractionCache = null
  }

  fun addLayerAbove(layer: Layer, anchor: Layer) {
    val index = findLayerIndex(anchor)
    require(index >= 0) { "Anchor layer not found" }
    layersListPainting.add(index + 1, layer)
    layersListLayout.add(index + 1, layer)
    layersOrderedForInteractionCache = null
  }

  /**
   * Returns the index for the given layer
   */
  fun findLayerIndex(anchor: Layer): @PaintingOrder Int {
    return layersListPainting.indexOfFirst {
      it == anchor || it.isDelegatingTo(anchor)
    }
  }

  /**
   * Removes the first occurrence of the given [Layer] from this collection.
   * @return the true if the layer has been removed, false otherwise
   */
  @IgnorableReturnValue
  fun removeLayer(layer: Layer): Boolean {
    return takeOut(layer).also {
      if (it) {
        layer.removed()
      }
    }
  }

  /**
   * Takes the first occurrence of [layer] out of the lists without calling [Layer.removed], which disposes the layer
   * @return true if the layer has been found
   */
  private fun takeOut(layer: Layer): Boolean {
    layersListLayout.remove(layer)
    layersOrderedForInteractionCache = null
    return layersListPainting.remove(layer)
  }

  /**
   * Removes all layers that match the given predicate
   */
  @IgnorableReturnValue
  fun removeAll(predicate: (Layer) -> Boolean): @PaintingOrder List<Layer> {
    val layersToRemove = this.layersListPainting.filter(predicate)
    this.layersListPainting.removeAll(layersToRemove)
    this.layersListLayout.removeAll(layersToRemove)
    layersOrderedForInteractionCache = null

    layersToRemove.fastForEach {
      it.removed()
    }

    return layersToRemove
  }

  /**
   * Moves the given [Layer] to the top of this collection
   * @return the new index of the layer
   */
  fun toTop(layer: Layer): @PaintingOrder Int {
    require(takeOut(layer)) { "Layer <$layer> not found" }

    return addLayer(layer)
  }

  /**
   * Moves the given [Layer] to the bottom of this collection
   * (that [Layer] will be drawn first)
   */
  fun toBottom(layer: Layer): @PaintingOrder Int {
    require(takeOut(layer)) { "Layer <$layer> not found" }

    this.layersListPainting.add(0, layer)
    this.layersListLayout.add(0, layer)
    layersOrderedForInteractionCache = null
    return 0
  }

  /**
   * Adds [newLayer] to this [Layers] before the first layers that is not of type [LayerType.Background].
   */
  @IgnorableReturnValue
  fun addAboveBackground(newLayer: Layer): @PaintingOrder Int {
    val insertionIndex = layers.indexOfLast { it.type == LayerType.Background } + 1
    addLayerAt(newLayer, insertionIndex)
    return insertionIndex
  }

  /**
   * Adds the new layer before the first layer that is not of type [LayerType.Background] and [LayerType.Content]
   */
  fun addAboveContent(newLayer: Layer): @PaintingOrder Int {
    val insertionIndex = layers.indexOfLast { it.type == LayerType.Background || it.type == LayerType.Content } + 1
    addLayerAt(newLayer, insertionIndex)
    return insertionIndex
  }

  /**
   * Paints all layers - records Repaint stats.
   */
  @HotPath
  fun paintLayersWithStats(paintingContext: LayerPaintingContext): PaintingStats {
    //Layout first - in layout order and with the layout index, same as paintLayers
    layersListLayout.fastForEachIndexed { layerIndexForLayout, layerToLayout ->
      paintingContext.gc.saved {
        @HotPathBoundary("polymorphic layer dispatch - each layer's layout is colored where it is implemented")
        layerToLayout.layout(paintingContext.withLayoutIndex(LayerIndex(layerIndexForLayout)))
      }
    }

    @HotPathAllocation("statistics path (opt-in via recordPaintStatistics): one duration list plus one LayerPaintDuration per layer per frame")
    val layerRepaintDurations = layersListPainting.map { layer ->
      val measureTime = measureTime {
        paintingContext.gc.saved {
          @HotPathBoundary("polymorphic layer dispatch - each layer's paint is colored where it is implemented")
          layer.paint(paintingContext)
        }
      }

      LayerPaintDuration(layer, layer.description, measureTime.toDouble(DurationUnit.MILLISECONDS))
    }

    return PaintingStats(paintingContext.frameTimestamp, paintingContext.frameMonotonicMillis, paintingContext.frameDelta, LayerPaintDurations(layerRepaintDurations))
  }

  /**
   * Paints all layers - does not record the paint stats
   */
  @HotPath
  fun paintLayers(paintingContext: LayerPaintingContext) {
    //Layout first
    layersListLayout.fastForEachIndexed { layerIndexForLayout, layerToLayout ->
      paintingContext.gc.saved {
        @HotPathBoundary("polymorphic layer dispatch - each layer's layout is colored where it is implemented")
        layerToLayout.layout(paintingContext.withLayoutIndex(LayerIndex(layerIndexForLayout)))

        /**
         * Test if super.layout() is called from all layers
         */
        if (layerToLayout is AbstractLayer) {
          require(layerToLayout.initialized) {
            "Layer has not been initialized. add super.layout(gc) to the layout method for ${layerToLayout::class}"
          }
        }
      }
    }

    //Now paint all layers
    layersListPainting.fastForEachIndexed { layerIndexForPaint, layerToPaint ->
      paintingContext.gc.saved {
        @HotPathBoundary("polymorphic layer dispatch - each layer's paint is colored where it is implemented")
        layerToPaint.paint(paintingContext.withPaintIndex(LayerIndex(layerIndexForPaint)))
      }
    }
  }
}
