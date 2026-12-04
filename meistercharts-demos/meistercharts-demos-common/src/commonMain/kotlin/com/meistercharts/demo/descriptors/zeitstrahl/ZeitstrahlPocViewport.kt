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
package com.meistercharts.demo.descriptors.zeitstrahl

import com.meistercharts.axis.time.YearNumbering
import com.meistercharts.time.TimeViewport
import it.neckar.datetime.minimal.DayOfMonth
import it.neckar.datetime.minimal.LocalDate
import it.neckar.datetime.minimal.Month
import it.neckar.datetime.minimal.TimeConstants
import it.neckar.datetime.minimal.Year
import it.neckar.open.unit.si.ms
import kotlin.math.floor
import kotlin.math.log2

/**
 * The lanes region right of [ZeitstrahlPocLayout.TreeWidth] of [timeViewport], in milliseconds like `TimeViewport` and `zeitstrahl-poc-server`.
 *
 * [timeViewport] covers the whole canvas, so `TimeAxisLayer` paints canvas x; every x here counts from the left of the lanes region.
 */
class ZeitstrahlPocViewport(
  /** Milliseconds since 1970-01-01T00:00:00Z of the present. */
  val presentMillis: @ms Double,
) {
  val timeViewport: TimeViewport = TimeViewport()

  /** The window [showWindow] got before the first width, applied by [applyPendingWindow]. */
  private var pendingWindow: Pair<Double, Double>? = TimeViewport.BigBangMillis to presentMillis

  val windowWidth: Double
    get() = timeViewport.visibleWidth

  val millisPerPixel: @ms Double
    get() = timeViewport.millisPerPixel

  /** The time at the center of the lanes region. */
  val centerMillis: @ms Double
    get() = millisAt(windowWidth / 2)

  /** The zoom level of the detail levels and of the lane query; the widest span of `TimeViewport` lies beyond 58 and stays at the coarsest level. */
  val zoomLevel: ZoomLevel
    get() = ZoomLevel(floor(log2(millisPerPixel)).toInt().coerceIn(ZoomLevel.MinValue, ZoomLevel.MaxValue))

  val visibleFrom: @ms Double
    get() = timeViewport.visibleFrom

  val visibleTo: @ms Double
    get() = timeViewport.visibleTo

  val visibleMillis: @ms Double
    get() = millisPerPixel * windowWidth

  fun xOf(millis: @ms Double): Double = timeViewport.time2windowX(millis) - timeViewport.visibleStartX

  fun millisAt(x: Double): @ms Double = timeViewport.window2timeX(x + timeViewport.visibleStartX)

  /** Half-open: a span that ends where the window starts lies outside, like the neighbour section of a periodization. */
  fun overlaps(start: @ms Double, end: @ms Double): Boolean = end > visibleFrom && start < visibleTo

  /** The pixels of [start] to [end] inside the window. */
  fun visibleXRange(start: @ms Double, end: @ms Double): ClosedFloatingPointRange<Double> = maxOf(xOf(start), 0.0)..minOf(xOf(end), windowWidth)

  /** Shows [fromMillis] to [toMillis] across the lanes region, once the width is known. */
  fun showWindow(fromMillis: @ms Double, toMillis: @ms Double) {
    pendingWindow = fromMillis to toMillis
    applyPendingWindow()
  }

  /** Applies the window of [showWindow] as soon as the lanes region has a width. */
  fun applyPendingWindow() {
    val (fromMillis, toMillis) = pendingWindow ?: return
    if (windowWidth <= 0.0) {
      return
    }
    timeViewport.showWindow(fromMillis, toMillis)
    pendingWindow = null
  }

  companion object {
    private val beforePresentReferenceMillis: @ms Double = millisOf(YearNumbering.Calendar.BeforePresentReferenceYear, 1, 1)

    /** The mean year of the gregorian calendar. */
    const val MillisPerMeanYear: @ms Double = 365.2425 * TimeConstants.MillisPerDay

    /** The start of a day of the proleptic gregorian calendar in astronomical year counting. */
    fun millisOf(year: Long, month: Int, day: Int): @ms Double = LocalDate(Year(year), Month(month), DayOfMonth(day)).toEpochDay() * TimeConstants.MillisPerDay

    fun millisOfYearsBeforePresent(years: Double): @ms Double = beforePresentReferenceMillis - years * MillisPerMeanYear

    /** The astronomical year at [millis]. */
    fun yearAt(millis: @ms Double): Year = LocalDate.fromMillis(millis, offset = 0.0).year
  }
}
