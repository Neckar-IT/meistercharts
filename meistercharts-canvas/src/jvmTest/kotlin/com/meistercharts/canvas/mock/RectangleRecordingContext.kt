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

import com.meistercharts.canvas.CanvasRenderingContext
import com.meistercharts.canvas.LocationType
import com.meistercharts.canvas.StrokeLocation
import com.meistercharts.canvas.text.CanvasStringShortener
import it.neckar.geometry.Direction
import it.neckar.geometry.Rectangle
import kotlin.math.round

/**
 * Records every filled and stroked rectangle by the area it covers on the canvas, and every painted text as
 * [TextRecordingContext] does. A rectangle with rounded corners is a path and is not recorded.
 */
internal class RectangleRecordingContext(
  private val texts: TextRecordingContext = TextRecordingContext(),
) : CanvasRenderingContext by texts {

  val filledRectangles: MutableList<Rectangle> = mutableListOf()
  val strokedRectangles: MutableList<Rectangle> = mutableListOf()

  val paintedTexts: MutableList<PaintedText> by texts::paintedTexts

  private val delayedActions: MutableList<(gc: CanvasRenderingContext) -> Unit> = mutableListOf()

  override fun fillRect(x: Double, y: Double, width: Double, height: Double, xType: LocationType, yType: LocationType) {
    require(xType == LocationType.Origin && yType == LocationType.Origin) { "Only the origin is supported" }
    filledRectangles.add(onCanvas(x, y, width, height))
  }

  override fun fillRect(bounds: Rectangle) {
    fillRect(bounds.getX(), bounds.getY(), bounds.getWidth(), bounds.getHeight(), LocationType.Origin, LocationType.Origin)
  }

  override fun strokeRect(x: Double, y: Double, width: Double, height: Double, strokeLocation: StrokeLocation) {
    strokedRectangles.add(onCanvas(x, y, width, height))
  }

  override fun strokeRect(bounds: Rectangle, strokeLocation: StrokeLocation) {
    strokeRect(bounds.getX(), bounds.getY(), bounds.getWidth(), bounds.getHeight(), strokeLocation)
  }

  override fun fillTextWithin(
    text: String,
    x: Double,
    y: Double,
    anchorDirection: Direction,
    gapHorizontal: Double,
    gapVertical: Double,
    boxX: Double,
    boxY: Double,
    boxWidth: Double,
    boxHeight: Double,
    stringShortener: CanvasStringShortener,
  ) {
    texts.fillText(text, x, y, anchorDirection, gapHorizontal, gapVertical, null, null, stringShortener)
  }

  override fun delayed(delayedAction: (gc: CanvasRenderingContext) -> Unit) {
    delayedActions.add(delayedAction)
  }

  override fun paintDelayed() {
    delayedActions.forEach { it(this) }
    delayedActions.clear()
  }

  /**
   * The covered area with a positive size, rounded to a millionth of a pixel
   */
  private fun onCanvas(x: Double, y: Double, width: Double, height: Double): Rectangle {
    return Rectangle(
      (translationX + minOf(x, x + width)).rounded(),
      (translationY + minOf(y, y + height)).rounded(),
      maxOf(width, -width).rounded(),
      maxOf(height, -height).rounded(),
    )
  }

  /**
   * Adding 0.0 turns -0.0 into 0.0
   */
  private fun Double.rounded(): Double = round(this * 1_000_000.0) / 1_000_000.0 + 0.0
}
