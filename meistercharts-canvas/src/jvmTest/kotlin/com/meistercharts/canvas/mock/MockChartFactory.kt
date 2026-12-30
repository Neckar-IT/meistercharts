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
package com.meistercharts.canvas.mock

import com.meistercharts.canvas.Canvas
import com.meistercharts.canvas.CanvasFactory
import com.meistercharts.canvas.CanvasType
import com.meistercharts.canvas.ChartSupport
import com.meistercharts.canvas.Meisterchart
import com.meistercharts.canvas.MeisterchartFactory
import com.meistercharts.canvas.MockCanvas
import it.neckar.geometry.Size

/**
 * Creates mock canvases for a gestalt, which asks for the canvas factory when it is created. Creates no chart.
 */
internal object MockChartFactory : MeisterchartFactory {
  override fun createChart(chartSupport: ChartSupport, description: String): Meisterchart = error("no chart expected")

  override val canvasFactory: CanvasFactory = object : CanvasFactory {
    override fun createCanvas(type: CanvasType, size: Size): Canvas = MockCanvas(type = type)
    override fun createCanvasWithPhysicalSize(physicalSize: Size, type: CanvasType): Canvas = MockCanvas(type = type)
  }
}
