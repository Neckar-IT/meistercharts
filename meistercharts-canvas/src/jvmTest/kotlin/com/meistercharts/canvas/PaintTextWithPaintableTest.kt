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
import com.meistercharts.canvas.mock.MockLayerPaintingContext
import com.meistercharts.canvas.mock.TextRecordingContext
import com.meistercharts.canvas.paintable.RecordingPaintable
import it.neckar.geometry.Direction
import it.neckar.geometry.HorizontalAlignment
import it.neckar.geometry.Rectangle
import org.junit.jupiter.api.Test

/**
 * The text is 60 px wide and 19 px high, its baseline lies 15 px below its top. The paintable is 30 px wide and 40 px
 * high, the gap between both 5 px.
 */
class PaintTextWithPaintableTest {
  private class Painted(val textArea: Rectangle, val paintableArea: Rectangle?)

  private fun paint(anchorDirection: Direction, paintableLocation: PaintableLocation, maxTextWidth: Double? = null): Painted {
    val gc = TextRecordingContext()
    val paintable = RecordingPaintable(Rectangle(-10.0, -10.0, 30.0, 40.0))

    MockLayerPaintingContext().copy(gc = gc).paintTextWithPaintable("abcdef", paintable, paintableLocation, anchorDirection, 5.0, maxTextWidth)

    return Painted(gc.paintedTexts.single().area, paintable.paintedArea)
  }

  private fun assertPainted(anchorDirection: Direction, paintableLocation: PaintableLocation, maxTextWidth: Double?, textLeft: Double, textWidth: Double, paintableLeft: Double) {
    val painted = paint(anchorDirection, paintableLocation, maxTextWidth)

    assertThat(painted.textArea, "text $anchorDirection $paintableLocation").isEqualTo(Rectangle(textLeft, -9.5, textWidth, 19.0))
    assertThat(painted.paintableArea, "paintable $anchorDirection $paintableLocation").isEqualTo(Rectangle(paintableLeft, -20.0, 30.0, 40.0))
  }

  @Test
  fun `text and paintable lie beside each other at the anchor`() {
    assertPainted(Direction.CenterLeft, PaintableLocation.PaintableLeft, null, textLeft = 35.0, textWidth = 60.0, paintableLeft = 0.0)
    assertPainted(Direction.CenterLeft, PaintableLocation.PaintableRight, null, textLeft = 0.0, textWidth = 60.0, paintableLeft = 65.0)
    assertPainted(Direction.Center, PaintableLocation.PaintableLeft, null, textLeft = 2.5, textWidth = 60.0, paintableLeft = -32.5)
    assertPainted(Direction.Center, PaintableLocation.PaintableRight, null, textLeft = -62.5, textWidth = 60.0, paintableLeft = 2.5)
    assertPainted(Direction.CenterRight, PaintableLocation.PaintableLeft, null, textLeft = -60.0, textWidth = 60.0, paintableLeft = -95.0)
    assertPainted(Direction.CenterRight, PaintableLocation.PaintableRight, null, textLeft = -95.0, textWidth = 60.0, paintableLeft = -30.0)
  }

  @Test
  fun `the maximum text width limits the text on both sides of the paintable and keeps the gap`() {
    assertPainted(Direction.CenterLeft, PaintableLocation.PaintableLeft, 40.0, textLeft = 35.0, textWidth = 40.0, paintableLeft = 0.0)
    assertPainted(Direction.CenterLeft, PaintableLocation.PaintableRight, 40.0, textLeft = 0.0, textWidth = 40.0, paintableLeft = 45.0)
    assertPainted(Direction.Center, PaintableLocation.PaintableLeft, 40.0, textLeft = 2.5, textWidth = 40.0, paintableLeft = -32.5)
    assertPainted(Direction.Center, PaintableLocation.PaintableRight, 40.0, textLeft = -42.5, textWidth = 40.0, paintableLeft = 2.5)
    assertPainted(Direction.CenterRight, PaintableLocation.PaintableLeft, 40.0, textLeft = -40.0, textWidth = 40.0, paintableLeft = -75.0)
    assertPainted(Direction.CenterRight, PaintableLocation.PaintableRight, 40.0, textLeft = -75.0, textWidth = 40.0, paintableLeft = -30.0)
  }

  @Test
  fun `a maximum text width above the width of the text moves nothing`() {
    assertPainted(Direction.CenterLeft, PaintableLocation.PaintableRight, 200.0, textLeft = 0.0, textWidth = 60.0, paintableLeft = 65.0)
    assertPainted(Direction.CenterRight, PaintableLocation.PaintableLeft, 200.0, textLeft = -60.0, textWidth = 60.0, paintableLeft = -95.0)
  }

  @Test
  fun `outside is the side of the anchor, inside the other one`() {
    val paintableIsLeft = listOf(PaintableLocation.PaintableOutside, PaintableLocation.PaintableInside).associateWith { location ->
      listOf(Direction.CenterLeft, Direction.Center, Direction.CenterRight).associate { direction ->
        val painted = paint(direction, location)
        direction.horizontalAlignment to (checkNotNull(painted.paintableArea).getX() < painted.textArea.getX())
      }
    }

    assertThat(paintableIsLeft).isEqualTo(
      mapOf(
        PaintableLocation.PaintableOutside to mapOf(HorizontalAlignment.Left to true, HorizontalAlignment.Center to true, HorizontalAlignment.Right to false),
        PaintableLocation.PaintableInside to mapOf(HorizontalAlignment.Left to false, HorizontalAlignment.Center to false, HorizontalAlignment.Right to true),
      )
    )
  }

  @Test
  fun `text and paintable share their vertical center, the higher one touches the anchor`() {
    val tops = listOf(Direction.TopLeft, Direction.CenterLeft, Direction.BaseLineLeft, Direction.BottomLeft).associateWith { direction ->
      val painted = paint(direction, PaintableLocation.PaintableLeft)
      painted.textArea.getY() to painted.paintableArea?.getY()
    }

    assertThat(tops).isEqualTo(
      mapOf(
        Direction.TopLeft to (10.5 to 0.0),
        Direction.CenterLeft to (-9.5 to -20.0),
        Direction.BaseLineLeft to (-15.0 to -25.5),
        Direction.BottomLeft to (-29.5 to -40.0),
      )
    )
  }
}
