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

import com.meistercharts.canvas.CanvasRenderingContext
import com.meistercharts.canvas.ChartSupport
import com.meistercharts.canvas.mock.MockCanvasRenderingContext
import com.meistercharts.canvas.mock.MockLayerPaintingContext
import com.meistercharts.model.Zoom
import it.neckar.geometry.AxisOrientationX
import it.neckar.geometry.AxisOrientationY
import it.neckar.geometry.Distance
import it.neckar.geometry.Size

/**
 * A window of 300 x 300 px that shows a content area of 200 x 200 px zoomed by 2 and moved by 100 px to the left and to the top.
 *
 * Four categories without a gap are 100 px (zoomed) wide each. Their centers lie at -50, 50, 150 and 250 in the window.
 */
internal fun zoomedPaintingContext(gc: CanvasRenderingContext = MockCanvasRenderingContext().also { it.canvasSize = Size(300.0, 300.0) }): LayerPaintingContext {
  return MockLayerPaintingContext().copy(gc = gc).also {
    it.chartSupport.zoomTwice()
  }
}

private fun ChartSupport.zoomTwice() {
  rootChartState.also {
    it.windowSize = Size(300.0, 300.0)
    it.contentAreaSize = Size(200.0, 200.0)
    it.axisOrientationX = AxisOrientationX.OriginAtLeft
    it.axisOrientationY = AxisOrientationY.OriginAtTop
    it.zoom = Zoom(2.0, 2.0)
    it.windowTranslation = Distance(-100.0, -100.0)
  }
}
