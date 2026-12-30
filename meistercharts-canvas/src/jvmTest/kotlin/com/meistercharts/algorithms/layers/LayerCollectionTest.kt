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
@file:Suppress("RETURN_VALUE_NOT_USED") // Test/demo-scope discards: builder-style mutator returns, event-notifier returns, subscription discards

package com.meistercharts.algorithms.layers

import assertk.*
import assertk.assertions.*
import com.meistercharts.algorithms.layers.text.addTextUnresolved
import com.meistercharts.charts.ChartId
import org.junit.jupiter.api.Test


internal class LayerCollectionTest {

  private fun createLayer(): Layer {
    return object : AbstractLayer() {
      override val type: LayerType
        get() = LayerType.Content

      override fun paint(paintingContext: LayerPaintingContext) {
        // do nothing
      }
    }
  }

  @Test
  internal fun testAddLayerWithType() {
    val layerCollection = Layers(ChartId(17))
    assertThat(layerCollection.layers.isEmpty()).isTrue()

    assertThat(layerCollection.addLayer(MyLayer(LayerType.Background))).isEqualTo(0)
    assertThat(layerCollection.addLayer(MyLayer(LayerType.Content))).isEqualTo(1)
    assertThat(layerCollection.addLayer(MyLayer(LayerType.Notification))).isEqualTo(2)

    assertThat(layerCollection.layers).hasSize(3)
    assertThat(layerCollection.addLayer(MyLayer(LayerType.Notification))).isEqualTo(3)
    assertThat(layerCollection.addLayer(MyLayer(LayerType.Background))).isEqualTo(1)
    assertThat(layerCollection.layers).hasSize(5)
    assertThat(layerCollection.addLayer(MyLayer(LayerType.Content))).isEqualTo(3)
  }

  private class MyLayer(
    override val type: LayerType
  ) : AbstractLayer() {
    override fun paint(paintingContext: LayerPaintingContext) {
    }
  }

  @Test
  internal fun testAddAboveBg() {
    assertThat(ClearBackgroundLayer().type).isEqualTo(LayerType.Background)

    val layerCollection = Layers(ChartId(17))
    assertThat(layerCollection.layers.isEmpty()).isTrue()
    assertThat(layerCollection.addAboveBackground(ClearBackgroundLayer())).isEqualTo(0)
    assertThat(layerCollection.addAboveBackground(ClearBackgroundLayer())).isEqualTo(1)
    assertThat(layerCollection.addAboveBackground(ClearBackgroundLayer())).isEqualTo(2)

    layerCollection.addTextUnresolved("asdf").also {
      assertThat(layerCollection.layers).hasSize(4)
      assertThat(layerCollection.layers.indexOf(it)).isEqualTo(3)
    }
  }

  @Test
  fun testAddSameLayerTwice() {
    val layerCollection = Layers(ChartId(17))
    assertThat(layerCollection.isEmpty()).isTrue()
    assertThat(layerCollection.size).isEqualTo(0)

    val layer1 = createLayer()
    layerCollection.addLayer(layer1)
    assertThat(layerCollection.isEmpty()).isFalse()
    assertThat(layerCollection.size).isEqualTo(1)

    val layer2 = createLayer()
    layerCollection.addLayer(layer2)
    assertThat(layerCollection.size).isEqualTo(2)

    layerCollection.addLayer(layer2)
    assertThat(layerCollection.size).isEqualTo(3)
  }

  @Test
  fun testRemove() {
    val layerCollection = Layers(ChartId(17))
    assertThat(layerCollection.isEmpty()).isTrue()
    assertThat(layerCollection.size).isEqualTo(0)

    val layer1 = createLayer()
    val layer2 = createLayer()
    layerCollection.addLayer(layer1)
    assertThat(layerCollection.removeLayer(layer1)).isTrue()
    assertThat(layerCollection.removeLayer(layer2)).isFalse()
  }

  @Test
  fun testGetLayers() {
    val layerCollection = Layers(ChartId(17))
    val layer1 = createLayer()
    val layer2 = createLayer()
    val layer3 = createLayer()
    layerCollection.addLayer(layer1)
    layerCollection.addLayer(layer2)
    layerCollection.addLayer(layer3)
    assertThat(layerCollection.size).isEqualTo(3)

    val layers = layerCollection.layers
    assertThat(layers).hasSize(3)
    assertThat(layers).containsExactly(layer1, layer2, layer3)
  }

  @Test
  fun testToTop() {
    val layerCollection = Layers(ChartId(17))
    val layer1 = createLayer()
    val layer2 = createLayer()
    val layer3 = createLayer()
    layerCollection.addLayer(layer1)
    layerCollection.addLayer(layer2)
    layerCollection.addLayer(layer3)
    layerCollection.toTop(layer2)
    assertThat(layerCollection.layers).containsExactly(layer1, layer3, layer2)
  }

  @Test
  fun testToBottom() {
    val layerCollection = Layers(ChartId(17))
    val layer1 = createLayer()
    val layer2 = createLayer()
    val layer3 = createLayer()
    layerCollection.addLayer(layer1)
    layerCollection.addLayer(layer2)
    layerCollection.addLayer(layer3)
    layerCollection.toBottom(layer2)
    assertThat(layerCollection.layers).containsExactly(layer2, layer1, layer3)
  }

  @Test
  fun `a layer moved to the top or bottom is not removed`() {
    val log = mutableListOf<String>()
    val layer = RecordingLayer("moved", log)
    val layerCollection = Layers(ChartId(17))
    layerCollection.addLayer(layer)
    layerCollection.addLayer(createLayer())

    assertThat(layerCollection.toTop(layer)).isEqualTo(1)
    assertThat(layerCollection.toBottom(layer)).isEqualTo(0)

    assertThat(log).isEmpty()
  }

  @Test
  fun `the order for interaction follows a moved and a removed layer`() {
    val lower = createLayer()
    val upper = createLayer()
    val layerCollection = Layers(ChartId(17))
    layerCollection.addLayer(lower)
    layerCollection.addLayer(upper)
    assertThat(layerCollection.layersOrderedForInteraction).containsExactly(upper, lower)

    layerCollection.toBottom(upper)
    assertThat(layerCollection.layersOrderedForInteraction).containsExactly(lower, upper)

    layerCollection.removeLayer(lower)
    assertThat(layerCollection.layersOrderedForInteraction).containsExactly(upper)
  }

  @Test
  fun `a layer that is not part of the collection cannot be moved`() {
    val layerCollection = Layers(ChartId(17))

    assertFailure { layerCollection.toTop(createLayer()) }.isInstanceOf(IllegalArgumentException::class)
    assertFailure { layerCollection.toBottom(createLayer()) }.isInstanceOf(IllegalArgumentException::class)
  }
}
