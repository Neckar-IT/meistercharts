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
package com.meistercharts.geometry

import assertk.*
import assertk.assertions.*
import it.neckar.geometry.Coordinates
import org.junit.jupiter.api.Test

class BezierCalculationsTest {
  private val points = listOf(Coordinates(0.0, 0.0), Coordinates(60.0, 60.0), Coordinates(120.0, 0.0))
  private val controlPoints = BezierCalculations.generateControlCoordinates(points, tightness = 1.0)

  @Test
  fun `the control points of a node lie on the line through its neighbours`() {
    assertThat(controlPoints).containsExactly(
      Coordinates(10.0, 10.0), Coordinates(40.0, 60.0),
      Coordinates(80.0, 60.0), Coordinates(110.0, 10.0),
    )
  }

  @Test
  fun `a tightness of 0 leaves the control points on the nodes`() {
    assertThat(BezierCalculations.generateControlCoordinates(points, tightness = 0.0)).containsExactly(points[0], points[1], points[1], points[2])
  }

  @Test
  fun `the path runs through its nodes from the first to the last one`() {
    assertThat(BezierCalculations.calculateCoordinatesOnPath(0.0, points, controlPoints)).isEqualTo(points[0])
    assertThat(BezierCalculations.calculateCoordinatesOnPath(0.5, points, controlPoints)).isEqualTo(points[1])
    assertThat(BezierCalculations.calculateCoordinatesOnPath(1.0, points, controlPoints)).isEqualTo(points[2])
  }

  @Test
  fun `the middle of a segment is weighted by its control points`() {
    // x = (0 + 3 * 10 + 3 * 40 + 60) / 8, y = (0 + 3 * 10 + 3 * 60 + 60) / 8
    assertThat(BezierCalculations.calculateCoordinatesOnPath(0.25, points, controlPoints)).isEqualTo(Coordinates(26.25, 33.75))
  }

  @Test
  fun `the tangent leaves the first node and enters the last one along the control points`() {
    assertThat(BezierCalculations.calculateTangentOnPath(0.0, points, controlPoints)).isEqualTo(Coordinates(30.0, 30.0))
    assertThat(BezierCalculations.calculateTangentOnPath(0.5, points, controlPoints)).isEqualTo(Coordinates(60.0, 0.0))
    assertThat(BezierCalculations.calculateTangentOnPath(1.0, points, controlPoints)).isEqualTo(Coordinates(30.0, -30.0))
  }

  @Test
  fun `refuses a position outside the path`() {
    assertFailure { BezierCalculations.calculateTangentOnPath(-0.1, points, controlPoints) }.hasMessage("percent must be between 0 and 1 but was <-0.1>")
    assertFailure { BezierCalculations.calculateTangentOnPath(1.1, points, controlPoints) }.hasMessage("percent must be between 0 and 1 but was <1.1>")
    assertFailure { BezierCalculations.calculateCoordinatesOnPath(-0.1, points, controlPoints) }.hasMessage("percent must be between 0 and 1 but was <-0.1>")
    assertFailure { BezierCalculations.calculateCoordinatesOnPath(1.1, points, controlPoints) }.hasMessage("percent must be between 0 and 1 but was <1.1>")
  }

  @Test
  fun `the estimated length of a straight segment is its length`() {
    val length = BezierCalculations.estimateBezierLength(Coordinates(0.0, 0.0), Coordinates(10.0, 0.0), Coordinates(20.0, 0.0), Coordinates(30.0, 0.0))

    assertThat(length).isCloseTo(30.0, 1e-9)
  }

  @Test
  fun `the estimated length of a bent segment grows with the precision`() {
    val start = Coordinates(0.0, 0.0)
    val control1 = Coordinates(0.0, 100.0)
    val control2 = Coordinates(100.0, 100.0)
    val end = Coordinates(100.0, 0.0)

    // One segment is the direct line, the curve itself is exactly 200 long.
    assertThat(BezierCalculations.estimateBezierLength(start, control1, control2, end, precision = 1)).isEqualTo(100.0)
    assertThat(BezierCalculations.estimateBezierLength(start, control1, control2, end)).isCloseTo(200.0, 0.1)
  }
}
