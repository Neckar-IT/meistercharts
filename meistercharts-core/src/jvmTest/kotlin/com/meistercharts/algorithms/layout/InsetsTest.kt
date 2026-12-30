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
import com.meistercharts.model.Insets
import com.meistercharts.model.SidesSelection
import it.neckar.geometry.Direction
import it.neckar.geometry.Side
import it.neckar.open.kotlin.serializers.JsonFormat
import it.neckar.open.serialization.roundTrip
import org.junit.jupiter.api.Test


class InsetsTest {
  @Test
  fun testSerializer() {
    roundTrip(Insets(1.0, 2.0, 3.0, 4.0), Insets.serializer(), encoder = JsonFormat.WithDefaultsPretty) {
      //language=JSON
      """
        {
          "top" : 1.0,
          "right" : 2.0,
          "bottom" : 3.0,
          "left" : 4.0
        }
      """.trimIndent()
    }
  }

  @Test
  fun testBasics() {
    val insets = Insets(1.0, 2.0, 3.0, 4.0)
    assertThat(insets.top).isEqualTo(1.0)
    assertThat(insets.right).isEqualTo(2.0)
    assertThat(insets.bottom).isEqualTo(3.0)
    assertThat(insets.left).isEqualTo(4.0)

    assertThat(insets.offsetWidth).isEqualTo(insets.left + insets.right)
    assertThat(insets.offsetHeight).isEqualTo(insets.top + insets.bottom)
  }

  @Test
  fun testCopyFunctions() {
    val insets = Insets(1.0, 2.0, 3.0, 4.0)

    assertThat(insets.withTop(5.0)).isEqualTo(Insets(5.0, 2.0, 3.0, 4.0))
    assertThat(insets.withRight(5.0)).isEqualTo(Insets(1.0, 5.0, 3.0, 4.0))
    assertThat(insets.withBottom(5.0)).isEqualTo(Insets(1.0, 2.0, 5.0, 4.0))
    assertThat(insets.withLeft(5.0)).isEqualTo(Insets(1.0, 2.0, 3.0, 5.0))
  }

  @Test
  fun `adds and subtracts side by side`() {
    val insets = Insets(1.0, 2.0, 3.0, 4.0)
    val other = Insets(10.0, 20.0, 30.0, 40.0)

    assertThat(insets + other).isEqualTo(Insets(11.0, 22.0, 33.0, 44.0))
    assertThat(other - insets).isEqualTo(Insets(9.0, 18.0, 27.0, 36.0))
  }

  @Test
  fun `reads and replaces the named side`() {
    val insets = Insets(1.0, 2.0, 3.0, 4.0)

    assertThat(Side.entries.associateWith { insets[it] }).isEqualTo(mapOf(Side.Top to 1.0, Side.Right to 2.0, Side.Bottom to 3.0, Side.Left to 4.0))
    assertThat(Side.entries.associateWith { insets.withSide(it, 9.0) }).isEqualTo(
      mapOf(
        Side.Top to Insets(9.0, 2.0, 3.0, 4.0),
        Side.Right to Insets(1.0, 9.0, 3.0, 4.0),
        Side.Bottom to Insets(1.0, 2.0, 9.0, 4.0),
        Side.Left to Insets(1.0, 2.0, 3.0, 9.0),
      )
    )
  }

  @Test
  fun `only keeps the named sides`() {
    val insets = Insets(1.0, 2.0, 3.0, 4.0)

    assertThat(insets.only()).isEqualTo(Insets.empty)
    assertThat(insets.only(Side.Top, Side.Left)).isEqualTo(Insets(1.0, 0.0, 0.0, 4.0))
    assertThat(insets.only(Side.Bottom, Side.Right)).isEqualTo(Insets(0.0, 2.0, 3.0, 0.0))

    assertThat(insets.onlyLeft(Side.Top, Side.Left)).isEqualTo(4.0)
    assertThat(insets.onlyLeft(Side.Top)).isEqualTo(0.0)
    assertThat(insets.onlyTop(Side.Left, Side.Top)).isEqualTo(1.0)
    assertThat(insets.onlyTop(Side.Left)).isEqualTo(0.0)
  }

  @Test
  fun `only keeps the selected sides`() {
    val insets = Insets(1.0, 2.0, 3.0, 4.0)

    assertThat(insets.only(SidesSelection.all)).isEqualTo(insets)
    assertThat(insets.only(SidesSelection.none)).isEqualTo(Insets.empty)
    assertThat(insets.only(SidesSelection.topAndBottom)).isEqualTo(Insets(1.0, 0.0, 3.0, 0.0))
    assertThat(insets.only(SidesSelection.leftAndRight)).isEqualTo(Insets(0.0, 2.0, 0.0, 4.0))
  }

  @Test
  fun `creates the insets of one side`() {
    assertThat(Side.entries.associateWith { Insets.only(it, 5.0, otherSidesValue = 1.0) }).isEqualTo(
      mapOf(
        Side.Top to Insets(5.0, 1.0, 1.0, 1.0),
        Side.Right to Insets(1.0, 5.0, 1.0, 1.0),
        Side.Bottom to Insets(1.0, 1.0, 5.0, 1.0),
        Side.Left to Insets(1.0, 1.0, 1.0, 5.0),
      )
    )
  }

  @Test
  fun `creates insets on the sides a direction points to`() {
    val top = Insets(5.0, 0.0, 0.0, 0.0)
    val right = Insets(0.0, 5.0, 0.0, 0.0)
    val bottom = Insets(0.0, 0.0, 5.0, 0.0)
    val left = Insets(0.0, 0.0, 0.0, 5.0)

    assertThat(Direction.entries.associateWith { Insets.create(it, 5.0) }).isEqualTo(
      mapOf(
        Direction.Center to Insets.empty,
        Direction.CenterLeft to left,
        Direction.CenterRight to right,
        Direction.BaseLineCenter to Insets.empty,
        Direction.BaseLineLeft to left,
        Direction.BaseLineRight to right,
        Direction.TopLeft to top + left,
        Direction.TopCenter to top,
        Direction.TopRight to top + right,
        Direction.BottomLeft to bottom + left,
        Direction.BottomCenter to bottom,
        Direction.BottomRight to bottom + right,
      )
    )
  }
}
