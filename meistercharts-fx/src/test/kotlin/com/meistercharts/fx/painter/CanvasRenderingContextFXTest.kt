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
package com.meistercharts.fx.painter

import assertk.*
import assertk.assertions.*
import com.meistercharts.canvas.CanvasType
import com.meistercharts.canvas.fill
import com.meistercharts.canvas.saved
import com.meistercharts.color.Color
import com.meistercharts.design.CurrentTheme
import com.meistercharts.font.FontDescriptor
import com.meistercharts.font.FontFamily
import com.meistercharts.font.FontSize
import com.meistercharts.fx.CanvasFX
import com.meistercharts.fx.CanvasRenderingContextFX
import com.meistercharts.fx.ShadowFxCache
import it.neckar.open.javafx.JavaFxTimer
import it.neckar.open.javafx.test.JavaFxTest
import javafx.scene.canvas.Canvas
import javafx.scene.effect.DropShadow
import javafx.scene.paint.ImagePattern
import org.junit.jupiter.api.Test

@JavaFxTest
internal class CanvasRenderingContextFXTest {
  @Test
  internal fun testColorInstantiations() {
    val canvas = CanvasFX(type = CanvasType.OffScreen)
    val gc = canvas.canvas.graphicsContext2D
    val graphicsContext = canvas.gc

    graphicsContext.fill(Color.brown)
    val fill0 = gc.fill
    assertThat(fill0).isInstanceOf(javafx.scene.paint.Color::class.java)
    graphicsContext.fill(Color.brown)

    //Should be the same! No new Color should be instantiated
    assertThat(gc.fill).isSameAs(fill0)
  }

  @Test
  /**
   * If this test fails on linux, most likely the font Arial is not installed.
   * On Ubuntu this can be accomplished via
   * sudo apt-get install ttf-mscorefonts-installer
   */
  internal fun testFontWidth() {
    val canvas = CanvasFX(type = CanvasType.OffScreen)
    val gc = canvas.canvas.graphicsContext2D
    val graphicsContext = canvas.gc

    val text = "Asdf"

    FontDescriptor(FontFamily("Arial"), FontSize(16.0)).also {
      graphicsContext.font = it
      assertThat(graphicsContext.calculateTextWidth(text)).isCloseTo(32.0, 0.1)
    }

    FontDescriptor(FontFamily("Arial"), size = FontSize(20.0)).also {
      graphicsContext.font = it
      assertThat(graphicsContext.calculateTextWidth(text)).isCloseTo(40.0, 0.1)
    }
  }

  @Test
  internal fun testFontReverse() {
    val context = CanvasRenderingContextFX(CanvasFX(type = CanvasType.OffScreen))
    assertThat(context.font).isEqualTo(CurrentTheme.textFont)

    FontDescriptor(FontFamily("Arial"), size = FontSize(99.0)).also {
      context.font = it
      assertThat(context.font).isSameAs(it)
    }
  }

  @Test
  internal fun testSaveRestore() {
    val context = CanvasRenderingContextFX(CanvasFX(type = CanvasType.OffScreen))
    assertThat(context.font).isEqualTo(CurrentTheme.textFont)

    val font1 = FontDescriptor(FontFamily("BlaFasel"), size = FontSize(109.0))


    assertThat(context.font).isEqualTo(CurrentTheme.textFont)
    context.font = font1
    assertThat(context.font).isEqualTo(font1)


    //No save the context and change the font
    context.saved { savedContext ->
      FontDescriptor(FontFamily("Arial my test"), size = FontSize(24.0)).also {
        assertThat(context.font).isEqualTo(font1)
        savedContext.font = it
        assertThat(savedContext.font).isEqualTo(it)
        assertThat(savedContext.font).isSameAs(it)
      }
    }

    //Restore --> Font is restored
    assertThat(context.font).isEqualTo(font1)
  }

  @Test
  fun `shadows that differ in one value stay apart`() {
    val context = CanvasFX(type = CanvasType.OffScreen).gc

    fun paintedShadow(color: Color, blurRadius: Double, offsetX: Double, offsetY: Double): DropShadow {
      context.shadow(color, blurRadius, offsetX, offsetY)
      return context.context.getEffect(null) as DropShadow
    }

    val black = paintedShadow(Color.black(), 10.0, 100.0, 0.0)
    val moved = paintedShadow(Color.black(), 10.0, 0.0, 1.0)
    val red = paintedShadow(Color.red(), 10.0, 0.0, 1.0)
    val blurred = paintedShadow(Color.red(), 20.0, 0.0, 1.0)

    assertThat(listOf(black, moved, red, blurred).map { listOf(it.color, it.radius, it.offsetX, it.offsetY) }).containsExactly(
      listOf(javafx.scene.paint.Color.BLACK, 10.0, 100.0, 0.0),
      listOf(javafx.scene.paint.Color.BLACK, 10.0, 0.0, 1.0),
      listOf(javafx.scene.paint.Color.RED, 10.0, 0.0, 1.0),
      listOf(javafx.scene.paint.Color.RED, 20.0, 0.0, 1.0),
    )
  }

  @Test
  fun `the same shadow is created once`() {
    val shadow = ShadowFxCache.shadow(7.0, 2.0, 3.0, Color.blue())

    assertThat(ShadowFxCache.shadow(7.0, 2.0, 3.0, Color.blue())).isSameAs(shadow)
  }

  @Test
  fun `two texts with one hash code have their own widths`() {
    val context = CanvasFX(type = CanvasType.OffScreen).gc
    val wide = "Aa".repeat(4)
    val narrow = "BB".repeat(4)
    assertThat(wide.hashCode()).isEqualTo(narrow.hashCode())

    assertThat(context.calculateTextWidth(wide)).isEqualTo(context.calculateTextSize(wide).width)
    assertThat(context.calculateTextWidth(narrow)).isEqualTo(context.calculateTextSize(narrow).width)
    assertThat(context.calculateTextWidth(wide)).isNotEqualTo(context.calculateTextWidth(narrow))
  }

  @Test
  fun `the unpainted part of a pattern stays transparent`() {
    val patternCanvas = CanvasFX(Canvas(4.0, 2.0), CanvasType.OffScreen)
    patternCanvas.gc.fill(Color.red)
    patternCanvas.gc.fillRect(0.0, 0.0, 2.0, 2.0)

    val context = CanvasFX(type = CanvasType.OffScreen).gc
    JavaFxTimer.runAndWait { context.pattern(patternCanvas) }

    val pixels = (context.fill as ImagePattern).image.pixelReader
    assertThat(pixels.getColor(0, 0)).isEqualTo(javafx.scene.paint.Color.RED)
    assertThat(pixels.getColor(3, 0)).isEqualTo(javafx.scene.paint.Color.TRANSPARENT)
  }
}
