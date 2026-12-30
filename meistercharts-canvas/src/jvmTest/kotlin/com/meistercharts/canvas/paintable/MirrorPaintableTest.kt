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

import assertk.*
import assertk.assertions.*
import com.meistercharts.algorithms.layers.LayerPaintingContext
import com.meistercharts.canvas.mock.MockLayerPaintingContext
import it.neckar.geometry.AxisSelection
import it.neckar.geometry.Direction
import it.neckar.geometry.Rectangle
import org.junit.jupiter.api.Test

class MirrorPaintableTest {
  private val original = RecordingPaintable(Rectangle(-10.0, -20.0, 100.0, 50.0))
  private val paintingContext = MockLayerPaintingContext()

  @Test
  fun `the bounding box is mirrored at the alignment point`() {
    assertThat(original.mirror(AxisSelection.X).boundingBox(paintingContext)).isEqualTo(Rectangle(-90.0, -20.0, 100.0, 50.0))
    assertThat(original.mirror(AxisSelection.Y).boundingBox(paintingContext)).isEqualTo(Rectangle(-10.0, -30.0, 100.0, 50.0))
    assertThat(original.mirror(AxisSelection.Both).boundingBox(paintingContext)).isEqualTo(Rectangle(-90.0, -30.0, 100.0, 50.0))
  }

  @Test
  fun `paint fills the mirrored bounding box at the location`() {
    original.mirror(AxisSelection.Both).paint(paintingContext, 200.0, 300.0)

    assertThat(original.paintedArea).isEqualTo(Rectangle(110.0, 270.0, 100.0, 50.0))
    assertThat(original.flippedX).isTrue()
    assertThat(original.flippedY).isTrue()
  }

  @Test
  fun `paintInBoundingBox paints the mirrored content into the box`() {
    original.mirror(AxisSelection.X).paintInBoundingBox(paintingContext, 200.0, 300.0, Direction.TopLeft)

    assertThat(original.paintedArea).isEqualTo(Rectangle(200.0, 300.0, 100.0, 50.0))
    assertThat(original.flippedX).isTrue()
    assertThat(original.flippedY).isFalse()
  }

  @Test
  fun `paintInBoundingBox scales the mirrored content down to a smaller box`() {
    original.mirror(AxisSelection.Y).paintInBoundingBox(paintingContext, 200.0, 300.0, Direction.TopLeft, width = 50.0, height = 25.0)

    assertThat(original.paintedArea).isEqualTo(Rectangle(200.0, 300.0, 50.0, 25.0))
    assertThat(original.flippedX).isFalse()
    assertThat(original.flippedY).isTrue()
  }

  @Test
  fun `an image in its natural size is flipped and fits into the box`() {
    val mirrored = NaturalSizeImage(original).mirror(AxisSelection.X)

    mirrored.paint(paintingContext, 200.0, 300.0)
    assertThat(original.paintedArea).isEqualTo(Rectangle(110.0, 280.0, 100.0, 50.0))
    assertThat(original.flippedX).isTrue()

    mirrored.paintInBoundingBox(MockLayerPaintingContext(), 200.0, 300.0, Direction.TopLeft, width = 50.0, height = 25.0)
    assertThat(original.paintedArea).isEqualTo(Rectangle(200.0, 300.0, 50.0, 25.0))
    assertThat(original.flippedX).isTrue()
  }

  @Test
  fun `a paintable without an extent is painted at the location`() {
    val point = RecordingPaintable(Rectangle(-10.0, -20.0, 0.0, 0.0))

    point.mirror(AxisSelection.X).paint(paintingContext, 200.0, 300.0)

    assertThat(point.paintedArea).isEqualTo(Rectangle(210.0, 280.0, 0.0, 0.0))
  }

  @Test
  fun `the selected axes are read again for every call`() {
    var flippedAxis = AxisSelection.None
    val mirrored = original.mirror { flippedAxis }

    assertThat(mirrored.boundingBox(paintingContext)).isEqualTo(Rectangle(-10.0, -20.0, 100.0, 50.0))
    mirrored.paint(paintingContext, 200.0, 300.0)
    assertThat(original.paintedArea).isEqualTo(Rectangle(190.0, 280.0, 100.0, 50.0))
    assertThat(original.flippedX).isFalse()

    flippedAxis = AxisSelection.X
    assertThat(mirrored.boundingBox(paintingContext)).isEqualTo(Rectangle(-90.0, -20.0, 100.0, 50.0))
    mirrored.paint(paintingContext, 200.0, 300.0)
    assertThat(original.paintedArea).isEqualTo(Rectangle(110.0, 280.0, 100.0, 50.0))
    assertThat(original.flippedX).isTrue()
  }

  @Test
  fun `mirroring on the x axis turns the content upside down and mirroring on the y axis swaps left and right`() {
    original.mirrorOnX().paint(MockLayerPaintingContext(), 0.0, 0.0)
    assertThat(original.flippedX).isFalse()
    assertThat(original.flippedY).isTrue()

    original.mirrorOnY().paint(MockLayerPaintingContext(), 0.0, 0.0)
    assertThat(original.flippedX).isTrue()
    assertThat(original.flippedY).isFalse()
  }

  @Test
  fun `a paintable that is not mirrored is returned itself`() {
    assertThat(original.mirror(flipX = false, flipY = false)).isSameInstanceAs(original)
  }

  /**
   * Like `UrlPaintable.naturalSize`: only paintSizeForced respects the scale of the canvas.
   */
  private class NaturalSizeImage(delegate: Paintable) : Paintable by delegate {
    override fun paint(paintingContext: LayerPaintingContext, x: Double, y: Double) {
      error("An image in its natural size resets the scale of the canvas")
    }
  }
}
