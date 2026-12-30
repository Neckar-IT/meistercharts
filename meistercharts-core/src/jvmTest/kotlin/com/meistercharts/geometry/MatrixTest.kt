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
import org.junit.jupiter.api.Test
import kotlin.math.PI

class MatrixTest {
  @Test
  fun testMatrixBasics() {
    val matrix = Matrix()

    assertThat(matrix.toString()).isEqualTo("Matrix(a=1.0, b=0.0, c=0.0, d=1.0, tx=0.0, ty=0.0)")

    assertThat(matrix.a).isEqualTo(1.0)
    assertThat(matrix.b).isEqualTo(0.0)
    assertThat(matrix.c).isEqualTo(0.0)
    assertThat(matrix.d).isEqualTo(1.0)

    assertThat(matrix.tx).isEqualTo(0.0)
    assertThat(matrix.ty).isEqualTo(0.0)

    matrix.translate(7.0, 8.0)

    assertThat(matrix.tx).isEqualTo(7.0)
    assertThat(matrix.ty).isEqualTo(8.0)
  }

  @Test
  fun `setTransform scales along the axes of the shape before it rotates`() {
    // (1, 1) is scaled to (2, 3), turned by 90 degrees to (-3, 2) and moved by (10, 20)
    val matrix = Matrix().setTransform(x = 10.0, y = 20.0, scaleX = 2.0, scaleY = 3.0, rotation = PI / 2.0, skewX = 0.0, skewY = 0.0)

    assertCloseTo(matrix.transform(1.0, 1.0), 7.0, 22.0)
  }

  @Test
  fun `setTransform without a rotation only scales and translates`() {
    val matrix = Matrix().setTransform(x = 10.0, y = 20.0, scaleX = 2.0, scaleY = 3.0, rotation = 0.0, skewX = 0.0, skewY = 0.0)

    assertThat(matrix).isEqualTo(Matrix(2.0, 0.0, 0.0, 3.0, 10.0, 20.0))
  }

  @Test
  fun `a rotation with two scales survives the way through a matrix`() {
    val transform = Matrix.Transform(x = 10.0, y = 20.0, scaleX = 2.0, scaleY = 3.0, rotation = 0.5)

    assertCloseTo(Matrix.Transform().setMatrix(transform.toMatrix()), transform)
  }

  @Test
  fun `a steep rotation survives the way through a matrix`() {
    val transform = Matrix.Transform(x = 10.0, y = 20.0, scaleX = 2.0, scaleY = 3.0, rotation = 1.2)

    assertCloseTo(Matrix.Transform().setMatrix(transform.toMatrix()), transform)
  }

  @Test
  fun `a skew survives the way through a matrix`() {
    val transform = Matrix.Transform(x = 10.0, y = 20.0, scaleX = 2.0, scaleY = 3.0, skewX = 0.3)

    assertCloseTo(Matrix.Transform().setMatrix(transform.toMatrix()), transform)
  }

  @Test
  fun `a product applies the left matrix first`() {
    val scale = Matrix().scale(2.0, 3.0)
    val translate = Matrix().translate(10.0, 20.0)

    assertCloseTo((scale * translate).transform(1.0, 1.0), 12.0, 23.0)
    assertCloseTo((translate * scale).transform(1.0, 1.0), 22.0, 63.0)
    assertThat(Matrix(translate).premultiply(scale)).isEqualTo(scale * translate)
  }

  @Test
  fun `the pre variants apply their step before the matrix`() {
    val matrix = Matrix(2.0, 0.0, 0.0, 3.0, 10.0, 20.0)

    assertCloseTo(matrix.clone().prescale(4.0, 5.0).transform(1.0, 1.0), 18.0, 35.0)
    assertCloseTo(matrix.clone().pretranslate(1.0, 1.0).transform(1.0, 1.0), 14.0, 26.0)
    assertCloseTo(matrix.clone().prerotate(PI / 2.0).transform(1.0, 0.0), 10.0, 23.0)
    assertThat(matrix.clone().preskew(0.3, 0.2)).isEqualTo(Matrix().skew(0.3, 0.2) * matrix)
  }

  @Test
  fun `an inverted matrix leads back to the point`() {
    val matrix = Matrix().scale(2.0, 3.0).rotate(0.5).translate(10.0, 20.0)
    val transformed = matrix.transform(4.0, 5.0)

    assertCloseTo(matrix.inverted().transform(transformed.x, transformed.y), 4.0, 5.0)
  }

  @Test
  fun `a matrix that flattens the plane inverts to scale 0`() {
    assertThat(Matrix(2.0, 0.0, 0.0, 0.0, 10.0, 20.0).inverted()).isEqualTo(Matrix(0.0, 0.0, 0.0, 0.0, -10.0, -20.0))
  }

  @Test
  fun `getType names the parts a matrix has`() {
    assertThat(Matrix().getType()).isEqualTo(Matrix.Type.IDENTITY)
    assertThat(Matrix().translate(0.0, 1.0).getType()).isEqualTo(Matrix.Type.TRANSLATE)
    assertThat(Matrix().scale(1.0, 2.0).getType()).isEqualTo(Matrix.Type.SCALE)
    assertThat(Matrix().scale(2.0, 1.0).translate(1.0, 0.0).getType()).isEqualTo(Matrix.Type.SCALE_TRANSLATE)
    assertThat(Matrix().rotate(0.5).getType()).isEqualTo(Matrix.Type.COMPLEX)
  }

  @Test
  fun `interpolates between two matrices`() {
    val interpolated = Matrix(1.0, 2.0, 3.0, 4.0, 5.0, 6.0).interpolateWith(0.25, Matrix(5.0, 6.0, 7.0, 8.0, 9.0, 10.0))

    assertThat(interpolated).isEqualTo(Matrix(2.0, 3.0, 4.0, 5.0, 6.0, 7.0))
  }

  @Test
  fun `saved restores the matrix after a failure`() {
    val matrix = Matrix(1.0, 2.0, 3.0, 4.0, 5.0, 6.0)

    assertFailure {
      matrix.saved<Unit> {
        reset()
        throw IllegalStateException("painting failed")
      }
    }.hasMessage("painting failed")

    assertThat(matrix).isEqualTo(Matrix(1.0, 2.0, 3.0, 4.0, 5.0, 6.0))
  }

  private fun assertCloseTo(actual: Point, x: Double, y: Double) {
    assertThat(actual.x).isCloseTo(x, 1e-9)
    assertThat(actual.y).isCloseTo(y, 1e-9)
  }

  private fun assertCloseTo(actual: Matrix.Transform, expected: Matrix.Transform) {
    assertThat(actual.x).isCloseTo(expected.x, 1e-9)
    assertThat(actual.y).isCloseTo(expected.y, 1e-9)
    assertThat(actual.scaleX).isCloseTo(expected.scaleX, 1e-9)
    assertThat(actual.scaleY).isCloseTo(expected.scaleY, 1e-9)
    assertThat(actual.rotation).isCloseTo(expected.rotation, 1e-9)
    assertThat(actual.skewX).isCloseTo(expected.skewX, 1e-9)
    assertThat(actual.skewY).isCloseTo(expected.skewY, 1e-9)
  }
}
