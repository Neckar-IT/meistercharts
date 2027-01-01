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
package com.meistercharts.color

import it.neckar.open.annotations.HotPath
import it.neckar.open.collections.cache
import it.neckar.open.unit.other.pct
import kotlin.math.roundToInt

/**
 * A flat color with RGB and alpha values.
 *
 * Represents a color in the RGBA color space.
 */
data class RgbaColor(
  /**
   * Red (0..225)
   */
  val red: Int,
  /**
   * Green (0..225)
   */
  val green: Int,
  /**
   * Blue (0..225)
   */
  val blue: Int,
  /**
   * The alpha (from 0 which is completely transparent to 1 which is completely opaque)
   */
  val alpha: @pct Double = 1.0,
) : Color {
  init {
    require((0..255).contains(red)) { "Red out of range: <${red}>. Allowed values between 0 and 255" }
    require((0..255).contains(green)) { "Green out of range: <${green}>. Allowed values between 0 and 255" }
    require((0..255).contains(blue)) { "Blue out of range: <${blue}>. Allowed values between 0 and 255" }

    require((0.0..1.0).contains(alpha)) { "Alpha out of range: <$alpha>. Allowed values between 0.0 and 1.0" }
  }

  override val web: String = Colors.toWebString(red, green, blue, alpha)

  /**
   * Returns a rgba string
   */
  fun formatRgba(): String {
    return Colors.toRgbaString(red, green, blue, alpha)
  }

  @HotPath
  override fun toCanvasPaint(x0: Double, y0: Double, x1: Double, y1: Double): CanvasPaint {
    return this
  }

  override fun toRgba(): RgbaColor {
    return this
  }

  /**
   * Converts the color to a float value that can be used to sort colors
   */
  fun sortableValue(): Double {
    return (red * 0.299 + green * 0.587 + blue * 0.114) / 256
  }

  /**
   * Returns a tint of this color (adds white)
   */
  fun lighter(tintFactor: @pct Double): RgbaColor {
    return RgbaColor(lighter(red, tintFactor), lighter(green, tintFactor), lighter(blue, tintFactor), alpha)
  }

  /**
   * Returns a shade of this color (adds black)
   */
  fun darker(shadeFactor: @pct Double): RgbaColor {
    return RgbaColor(darker(red, shadeFactor), darker(green, shadeFactor), darker(blue, shadeFactor), alpha)
  }

  /**
   * With alpha
   */
  fun withAlpha(newAlpha: @pct Double): RgbaColor {
    val key = 31 * newAlpha.hashCode() + 17 * this.hashCode()

    //Do *NOT* use #getOrStore: its capturing lambda would allocate on every call - even on cache hits.
    val found = alphaColorsCache[key]
    // Two colors can have the same hash.
    if (found != null && found.red == red && found.green == green && found.blue == blue && found.alpha == newAlpha) {
      return found
    }

    val created = RgbaColor(red, green, blue, newAlpha)
    alphaColorsCache.store(key, created)
    return created
  }

  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (other !is Color) return false

    return web == other.web
  }

  override fun hashCode(): Int {
    return web.hashCode()
  }

  override fun toString(): String {
    return web
  }

  companion object {
    /**
     * The colors created by [withAlpha], by the hash of color and alpha
     */
    private val alphaColorsCache = cache<Int, RgbaColor>(description = "alphaColorsCache", maxSize = 100)

    /**
     * Creates a new rgb color using double values (0.0..1.0)
     */
    operator fun invoke(
      /**
       * Red (0..1)
       */
      red: @pct Double,
      /**
       * Green (0..1)
       */
      green: @pct Double,
      /**
       * Blue (0..1)
       */
      blue: @pct Double,
      /**
       * Alpha (0..1)
       */
      alpha: @pct Double = 1.0,
    ): RgbaColor {
      require((0.0..1.0).contains(red)) { "Red out of range: <$red>. Allowed values between 0 and 1.0" }
      require((0.0..1.0).contains(green)) { "Green out of range: <$green>. Allowed values between 0 and 1.0" }
      require((0.0..1.0).contains(blue)) { "Blue out of range: <$blue>. Allowed values between 0 and 1.0" }

      return RgbaColor(
        (red * 255.0).roundToInt(),
        (green * 255.0).roundToInt(),
        (blue * 255.0).roundToInt(),
        alpha
      )
    }

    private fun lighter(colorValue: Int, tintFactor: @pct Double): Int {
      return (colorValue + (255 - colorValue) * tintFactor).coerceAtMost(255.0).roundToInt()
    }

    private fun darker(colorValue: Int, shadeFactor: @pct Double): Int {
      return (colorValue * (1.0 - shadeFactor)).coerceAtLeast(0.0).roundToInt()
    }
  }
}

/**
 * With alpha
 */
inline fun RgbaColorProvider.withAlpha(newAlpha: @pct Double): RgbaColorProvider {
  return {
    this().withAlpha(newAlpha)
  }
}

/**
 * Creates a lighter color by adding white.
 * The tintFactor is a percentage value (0.0..1.0) that indicates how much white should be added.
 */
inline fun RgbaColorProvider.lighter(tintFactor: @pct Double): RgbaColorProvider {
  return {
    this().lighter(tintFactor)
  }
}

inline fun RgbaColorProvider.darker(shadeFactor: @pct Double): RgbaColorProvider {
  return {
    this().darker(shadeFactor)
  }
}
