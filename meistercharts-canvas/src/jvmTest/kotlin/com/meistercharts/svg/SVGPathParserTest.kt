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
package com.meistercharts.svg

import assertk.*
import assertk.assertions.*
import org.junit.jupiter.api.Test

class SVGPathParserTest {
  @Test
  fun testArrowBug() {
    val pathAsString = "m320-410 79-110h170L320-716v306ZM551-80 406-392 240-160v-720l560 440H516l144 309-109 51ZM399-520Z"
    val parsed = SVGPathParser(pathAsString).parse()
    assertThat(parsed.actions).hasSize(17)
  }

  @Test
  fun testArrowBugWithSpaces2() {
    val pathAsString = "m320 -410 79 -110 h170 L320-716 v306ZM551-80 406-392 240-160v-720l560 440H516l144 309-109 51ZM399-520Z"
    val parsed = SVGPathParser(pathAsString).parse()
    assertThat(parsed.actions).hasSize(17)
  }

  @Test
  fun testParsePathWithLineBreaks() {
    val path = SVGPathParser(
      """
          M 1 21 h22 L 12 2 1 21 z
          m 12 -3 h -2 v -2 h 2 v 2 z
          m 0 -4 h -2 v -4 h 2 v 4 z
          """.trimIndent()
    ).parse()

    assertThat(path.actions).hasSize(17)
  }

  @Test
  fun `absolute and relative commands give the same path`() {
    val expected = listOf("MoveTo 1.0/2.0", "LineTo 4.0/6.0", "LineTo 9.0/6.0", "LineTo 9.0/8.0", "QuadraticCurveTo 12.0/8.0 - Control: 10.0/7.0")

    assertThat(actions("M1 2 L4 6 H9 V8 Q10 7 12 8")).isEqualTo(expected)
    assertThat(actions("m1 2 l3 4 h5 v2 q1 -1 3 0")).isEqualTo(expected)
  }

  @Test
  fun `further coordinates behind a move are lines`() {
    val expected = listOf("MoveTo 1.0/1.0", "LineTo 3.0/3.0", "LineTo 4.0/5.0")

    assertThat(actions("M1 1 3 3 4 5")).isEqualTo(expected)
    assertThat(actions("m1 1 2 2 1 2")).isEqualTo(expected)
  }

  @Test
  fun `numbers need no separator before a sign or a second point`() {
    assertThat(actions("M1.5.5L-1-2l+3,1e1")).isEqualTo(listOf("MoveTo 1.5/0.5", "LineTo -1.0/-2.0", "LineTo 2.0/8.0"))
    assertThat(actions("M25e-1 5E-1")).isEqualTo(listOf("MoveTo 2.5/0.5"))
  }

  @Test
  fun `a relative command behind a closed part starts at the first point of that part`() {
    assertThat(actions("M1 1 H5 V5 z m1 1 h1")).isEqualTo(
      listOf("MoveTo 1.0/1.0", "LineTo 5.0/1.0", "LineTo 5.0/5.0", "LineTo 1.0/1.0", "MoveTo 2.0/2.0", "LineTo 3.0/2.0")
    )
  }

  @Test
  fun `a smooth curve behind a curve mirrors its second control point`() {
    val expected = listOf(
      "MoveTo 0.0/0.0",
      "BezierCurveTo 10.0/0.0 - Control 1: 1.0/2.0, Control 2: 8.0/3.0",
      "BezierCurveTo 20.0/0.0 - Control 1: 12.0/-3.0, Control 2: 18.0/4.0",
      "BezierCurveTo 30.0/0.0 - Control 1: 22.0/-4.0, Control 2: 28.0/5.0",
    )

    assertThat(actions("M0 0 C1 2 8 3 10 0 S18 4 20 0 28 5 30 0")).isEqualTo(expected)
    assertThat(actions("M0 0 c1 2 8 3 10 0 s8 4 10 0 8 5 10 0")).isEqualTo(expected)
  }

  @Test
  fun `a smooth curve behind any other command starts with the current point as control point`() {
    val curve = "BezierCurveTo 20.0/5.0 - Control 1: 10.0/5.0, Control 2: 18.0/9.0"
    val smoothCurves = listOf(
      "M10 5 S18 9 20 5",
      "M10 5 s8 4 10 0",
      "M0 0 C1 2 8 3 9 0 L10 5 S18 9 20 5",
      "M0 0 C1 2 8 3 9 0 L10 5 s8 4 10 0",
      "M0 0 Q3 3 10 5 S18 9 20 5",
      "M10 5 C1 2 8 3 9 0 Z s8 4 10 0",
    )

    assertThat(smoothCurves.associateWith { actions(it).last() }).isEqualTo(smoothCurves.associateWith { curve })
  }

  @Test
  fun `an unknown command and missing coordinates are refused`() {
    assertFailure { SVGPathParser("M1 1 X2 2").parse() }.isInstanceOf<IllegalArgumentException>().messageContains("invalid command (X)")
    assertFailure { SVGPathParser("M1 1 L2").parse() }.isInstanceOf<IllegalArgumentException>().hasMessage("end of polygon looking for double")
    assertFailure { SVGPathParser("M1 1 L2 -").parse() }.isInstanceOf<IllegalArgumentException>().messageContains("invalid double (-)")
  }

  private fun actions(path: String): List<String> = SVGPathParser(path).parse().actions.map { it.toString() }
}
