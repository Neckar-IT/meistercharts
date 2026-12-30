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
package com.meistercharts.canvas.paintable

import com.meistercharts.algorithms.layers.LayerPaintingContext
import it.neckar.geometry.Rectangle

/**
 * A paintable without content that records where it is painted and whether it is flipped.
 */
internal class RecordingPaintable(private val boundingBox: Rectangle) : Paintable {
  /**
   * The area on the canvas that [boundingBox] covered in the last call of [paint]. Null if it has not been painted.
   */
  var paintedArea: Rectangle? = null
    private set

  var flippedX: Boolean = false
    private set

  var flippedY: Boolean = false
    private set

  override fun boundingBox(paintingContext: LayerPaintingContext): Rectangle = boundingBox

  override fun paint(paintingContext: LayerPaintingContext, x: Double, y: Double) {
    val gc = paintingContext.gc

    val left = gc.translationPhysicalX + (x + boundingBox.getX()) * gc.scaleX
    val top = gc.translationPhysicalY + (y + boundingBox.getY()) * gc.scaleY
    val right = left + boundingBox.getWidth() * gc.scaleX
    val bottom = top + boundingBox.getHeight() * gc.scaleY

    paintedArea = Rectangle(minOf(left, right), minOf(top, bottom), maxOf(left, right) - minOf(left, right), maxOf(top, bottom) - minOf(top, bottom))
    flippedX = gc.scaleX < 0.0
    flippedY = gc.scaleY < 0.0
  }
}
