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
package com.meistercharts.algorithms.layout

import assertk.*
import assertk.assertions.*
import com.meistercharts.canvas.mock.MockLayerPaintingContext
import com.meistercharts.canvas.paintable.Paintable
import com.meistercharts.canvas.paintable.RecordingPaintable
import it.neckar.geometry.Direction
import it.neckar.geometry.HorizontalAlignment
import it.neckar.geometry.Orientation
import it.neckar.geometry.Rectangle
import it.neckar.geometry.Size
import it.neckar.geometry.VerticalAlignment
import it.neckar.open.provider.MultiProvider
import it.neckar.open.provider.SizedProvider
import org.junit.jupiter.api.Test

class PaintablesLayouterTest {
  private val paintingContext = MockLayerPaintingContext()

  private val wide = RecordingPaintable(Rectangle(0.0, 0.0, 40.0, 10.0))
  private val high = RecordingPaintable(Rectangle(-10.0, -15.0, 20.0, 30.0))
  private val paintables = listOf(wide, high)

  @Test
  fun `a row places its paintables side by side`() {
    val layouter = PaintablesLayouter { gap = 5.0 }

    layouter.calculateAndPaint()

    assertThat(layouter.totalSize()).isEqualTo(Size.of(65.0, 30.0))
    assertThat(wide.paintedArea).isEqualTo(Rectangle(0.0, 10.0, 40.0, 10.0))
    assertThat(high.paintedArea).isEqualTo(Rectangle(45.0, 0.0, 20.0, 30.0))
  }

  @Test
  fun `a row aligns its paintables vertically`() {
    PaintablesLayouter { verticalAlignment = VerticalAlignment.Top }.calculateAndPaint()
    assertThat(wide.paintedArea).isEqualTo(Rectangle(0.0, 0.0, 40.0, 10.0))

    PaintablesLayouter { verticalAlignment = VerticalAlignment.Bottom }.calculateAndPaint()
    assertThat(wide.paintedArea).isEqualTo(Rectangle(0.0, 20.0, 40.0, 10.0))
  }

  @Test
  fun `a column places its paintables below each other`() {
    val layouter = PaintablesLayouter {
      layoutOrientation = Orientation.Vertical
      gap = 5.0
    }

    layouter.calculateAndPaint()

    assertThat(layouter.totalSize()).isEqualTo(Size.of(40.0, 45.0))
    assertThat(wide.paintedArea).isEqualTo(Rectangle(0.0, 0.0, 40.0, 10.0))
    assertThat(high.paintedArea).isEqualTo(Rectangle(10.0, 15.0, 20.0, 30.0))
  }

  @Test
  fun `a column aligns its paintables horizontally`() {
    PaintablesLayouter {
      layoutOrientation = Orientation.Vertical
      horizontalAlignment = HorizontalAlignment.Left
    }.calculateAndPaint()
    assertThat(high.paintedArea).isEqualTo(Rectangle(0.0, 15.0, 20.0, 30.0))

    PaintablesLayouter {
      layoutOrientation = Orientation.Vertical
      horizontalAlignment = HorizontalAlignment.Right
    }.calculateAndPaint()
    assertThat(high.paintedArea).isEqualTo(Rectangle(20.0, 15.0, 20.0, 30.0))
  }

  @Test
  fun `the anchor direction moves the whole row`() {
    val layouter = PaintablesLayouter { gap = 5.0 }

    layouter.calculateAndPaint(anchorDirection = Direction.BottomRight, horizontalGap = 3.0, verticalGap = 7.0)

    assertThat(layouter.x()).isEqualTo(-68.0)
    assertThat(layouter.y()).isEqualTo(-37.0)
    assertThat(high.paintedArea).isEqualTo(Rectangle(-23.0, -37.0, 20.0, 30.0))
  }

  @Test
  fun `no paintable has no size`() {
    val layouter = PaintablesLayouter { gap = 5.0 }

    layouter.calculate(paintingContext, SizedProvider.empty())

    assertThat(layouter.totalSize()).isEqualTo(Size.zero)
    assertThat(layouter.findIndex(0.0, 0.0)).isNull()
  }

  @Test
  fun `a location names the paintable that covers it`() {
    val layouter = PaintablesLayouter { gap = 5.0 }
    layouter.calculate(paintingContext, SizedProvider.forList(paintables), Direction.TopLeft, 100.0, 200.0)

    //the first paintable covers x 100 to 140, y 210 to 220
    assertThat(layouter.findIndex(100.0, 210.0)).isEqualTo(PaintableIndex(0))
    assertThat(layouter.findIndex(140.0, 220.0)).isEqualTo(PaintableIndex(0))
    assertThat(layouter.findIndex(99.9, 215.0)).isNull()
    assertThat(layouter.findIndex(120.0, 209.9)).isNull()
    assertThat(layouter.findIndex(120.0, 220.1)).isNull()

    //the gap
    assertThat(layouter.findIndex(142.5, 215.0)).isNull()

    //the second paintable covers x 145 to 165, y 200 to 230
    assertThat(layouter.findIndex(145.0, 200.0)).isEqualTo(PaintableIndex(1))
    assertThat(layouter.findIndex(165.0, 230.0)).isEqualTo(PaintableIndex(1))
    assertThat(layouter.findIndex(165.1, 215.0)).isNull()
  }

  private fun PaintablesLayouter.calculateAndPaint(anchorDirection: Direction = Direction.TopLeft, horizontalGap: Double = 0.0, verticalGap: Double = 0.0) {
    val context = MockLayerPaintingContext()
    calculate(context, SizedProvider.forList(paintables), anchorDirection, horizontalGap, verticalGap)
    paintAllPaintables(context, MultiProvider.forListOrException<PaintableIndex, Paintable>(paintables))
  }
}
