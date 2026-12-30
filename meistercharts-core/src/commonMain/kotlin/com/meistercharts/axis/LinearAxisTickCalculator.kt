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
package com.meistercharts.axis

import com.meistercharts.annotations.Domain
import it.neckar.open.annotations.HotPath
import it.neckar.open.collections.DoubleArrayList
import it.neckar.open.collections.emptyDoubleArray
import it.neckar.open.kotlin.lang.isCloseToOrMoreThan
import it.neckar.open.kotlin.lang.roundDecimalPlaces
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/**
 * Calculates the ticks for an axis. Tries to find "round" values (multiples of 10, 2 or 5)
 *
 */
object LinearAxisTickCalculator {
  /**
   * Calculates the tick values for a linear axis.
   *
   * @param lower The lower bound of the axis.
   * @param upper The upper bound of the axis.
   * @param axisEndConfiguration Determines whether the returned tick values must include the lower and upper bounds of the axis.
   * @param maxTickCount The maximum number of tick values to return.
   * @param minTickDistance The minimum distance between tick values. If the calculated distance is less than this value, the distance will be increased to this value.
   * @param intermediateValuesMode Determines whether intermediate values between ticks are allowed, and if so, how to calculate them.
   * @return An array of tick values.
   * @throws IllegalArgumentException if maxTickCount is less than zero, minTickDistance is less than zero, or if lower or upper are not finite, or if lower is greater than upper.
   */
  fun calculateTickValues(
    lower: @Domain Double,
    upper: @Domain Double,
    axisEndConfiguration: AxisEndConfiguration = AxisEndConfiguration.Exact,
    maxTickCount: Int,
    minTickDistance: @Domain Double = 0.0,
    intermediateValuesMode: IntermediateValuesMode,
  ): @Domain DoubleArray {
    val ticks = DoubleArrayList()
    calculateTickValuesInto(ticks, lower, upper, axisEndConfiguration, maxTickCount, minTickDistance, intermediateValuesMode)

    if (ticks.isEmpty()) {
      return emptyDoubleArray()
    }
    return ticks.toDoubleArray()
  }

  /**
   * Same as [calculateTickValues] - but fills the provided [target] (cleared first).
   *
   * Use this variant on the hot path: it avoids allocating a fresh array on every layout pass.
   */
  @HotPath
  fun calculateTickValuesInto(
    target: @Domain DoubleArrayList,
    lower: @Domain Double,
    upper: @Domain Double,
    axisEndConfiguration: AxisEndConfiguration = AxisEndConfiguration.Exact,
    maxTickCount: Int,
    minTickDistance: @Domain Double = 0.0,
    intermediateValuesMode: IntermediateValuesMode,
  ) {
    target.clear()

    require(maxTickCount >= 0) {
      "Max tick count must be greater than 0 but was <$maxTickCount>"
    }
    if (maxTickCount == 0) {
      return
    }
    require(minTickDistance >= 0) {
      "Min tick distance must be greater than or equal to 0 but was <$minTickDistance>"
    }

    require(lower.isFinite()) { "Lower must be finite but was <$lower>" }
    require(upper.isFinite()) { "Upper must be finite but was <$upper>" }

    require(lower <= upper) { "Lower $lower must be smaller than upper: $upper" }

    // Sometimes there are rounding errors that result in lower/upper values like 99.99999999999999
    // We try to work around this issues by rounding them. Add 0.0 at the end to avoid "-0.0"
    val maxDecimalPlaces = 10
    val lowerRounded = lower.roundDecimalPlaces(maxDecimalPlaces) + 0.0
    val upperRounded = upper.roundDecimalPlaces(maxDecimalPlaces) + 0.0

    val delta: @Domain Double = upper - lower
    val deltaRounded: @Domain Double = upperRounded - lowerRounded

    val tickDistance = if (deltaRounded == 0.0) {
      10.0.pow(-maxDecimalPlaces)
    } else {
      @Suppress("DEPRECATION")
      calculateTickDistance(delta, deltaRounded, maxTickCount, intermediateValuesMode)
    }.coerceAtLeast(minTickDistance)
    val tickBase = calculateTickBase(lowerRounded, tickDistance)

    var current = tickBase
    var index = 0
    // `index * tickDistance` can lie above a round upper bound: 3 * 0.1 is 0.30000000000000004
    @Domain val upperWithTolerance = upperRounded + tickDistance * RoundingTolerance
    while (current <= upperWithTolerance && target.size < maxTickCount) {
      target.add(current.coerceAtMost(upperRounded))

      index++
      current = tickBase + index * tickDistance
    }

    //Handle special case where no ticks have been found - but there are possible ticks
    //we could have at least two ticks, but don't, add additional ticks as fallback
    if (maxTickCount == 1 && target.isEmpty()) {
      //No ticks, only one possible, add both
      target.add(lower)
      return
    }

    if (maxTickCount > 1 && target.isEmpty()) {
      //No ticks, but two are possible, add both
      target.add(lower)
      target.add(upper)
      return
    }

    if (maxTickCount > 1 && target.size == 1) {
      //Only one tick, but two are possible, add the other one, if possible

      when (target[0]) {
        lower -> {
          target.add(upper) //add upper, since lower already in list
        }

        upper -> {
          target.insertAt(0, lower) //add lower, since upper already in list
        }

        else -> {
          //A tick in the "middle" has been added - do not add another tick
        }
      }
    }

    if (axisEndConfiguration == AxisEndConfiguration.Exact) {
      ensureContainsLowerUpper(target, lower, upper)
    }
  }

  /**
   * This method ensures the lower and upper value are within the list.
   * Overwrites the first and last value if necessary
   */
  @HotPath
  private fun ensureContainsLowerUpper(ticks: @Domain DoubleArrayList, lower: @Domain Double, upper: @Domain Double) {
    if (ticks.isEmpty()) {
      return
    }

    ticks[0] = lower

    if (ticks.size == 1) {
      return
    }

    ticks[ticks.size - 1] = upper
  }

  /**
   * Calculates the distance between ticks with the given max ticks.
   *
   * This method tries to find "nice" values between from/to, so that the amount of ticks
   * is same or lower than [maxTickCount].
   *
   *
   * ## How this algorithm works
   *
   * ### Step 1: Calculate the minimum distance between two ticks
   * Depending on the delta of the value range and the max ticks, we calculate the minimum distance
   * between ticks.
   * The returned distance between ticks may be larger than this value (then there will be fewer ticks
   * than [maxTickCount]. But never smaller (then there would be *more* ticks than [maxTickCount]).
   *
   * ### Step 2: Find a value larger (or same) as minTickDistance that is a power of 10
   * We want the ticks to be on nice/round values. Therefore we use log10 and power to get a value that is a power of 10.
   *
   * #### Larger/smaller
   * In most cases we look for a value that is larger than minTickDistance because minTickDistance is not a power of 10. --> greater is used
   * If minTickDistance is a power of 10, smaller is used
   *
   * ### Step 3: Optimize ticks
   * To improve the ticks, we check if we can apply some factors to get additional ticks.
   *
   *
   * @param delta The range of values to be ticked.
   * @param deltaRounded The rounded range of values to be ticked.
   * @param maxTickCount The maximum number of tick values to return.
   * @param intermediateValuesMode Determines whether intermediate values between ticks are allowed, and if so, how to calculate them.
   *
   * @return The optimal tick distance.
   */
  @HotPath
  @Deprecated("Do not call this method from outside!")
  fun calculateTickDistance(
    delta: @Domain Double,
    deltaRounded: @Domain Double,
    maxTickCount: Int,
    intermediateValuesMode: IntermediateValuesMode = IntermediateValuesMode.Also5and2,
  ): @Domain Double {
    require(maxTickCount > 0) {
      "Max tick count must be greater than 0 but was <$maxTickCount>"
    }
    require(deltaRounded > 0) {
      "The rounded delta must be greater than 0 but was <$deltaRounded>"
    }

    //How many segments are there
    val maxSegmentsCount = maxTickCount - 1

    //Step 1:
    //The minimal distance between ticks. This value ensures the max ticks count is not exceeded
    @Domain val minTickDistance: Double = if (maxTickCount == 1) {
      deltaRounded //special case: only one tick
    } else {
      deltaRounded / maxSegmentsCount
    }

    //Step 2
    //Guess the optimal tick distance that is just above or same as the min tick distance
    val floorLog10 = floor(log10(minTickDistance))

    //The tick distance that is the same or one magnitude greater than the min tick distance
    @Domain val smaller = 10.0.pow(floorLog10) //if we hit the min tick distance exactly
    @Domain val larger = 10.0.pow(floorLog10 + 1) //if min tick distance is too large

    @Domain val greaterTickDistance = if (smaller.isCloseToOrMoreThan(minTickDistance)) smaller else larger

    val tickCount = (delta / greaterTickDistance).toInt()

    require(tickCount <= maxTickCount) { "Invalid tick count: $tickCount" }

    //Step 3: Make some corrections to get the optimal result
    val greaterToMin = greaterTickDistance / minTickDistance
    if (greaterToMin > 10) {
      return greaterTickDistance / 10.0
    }

    if (intermediateValuesMode.also2s) {
      if (greaterToMin.isCloseToOrMoreThan(5.0, RoundingTolerance)) {
        return greaterTickDistance / 5.0
      }
    }

    if (intermediateValuesMode.also5s) {
      if (greaterToMin.isCloseToOrMoreThan(2.0, RoundingTolerance)) {
        return greaterTickDistance / 2.0
      }
    }

    return greaterTickDistance
  }

  /**
   * Calculates the first tick for the given tick distance.
   *
   * The first tick is always >= [lowerRounded]. A [lowerRounded] that is a multiple of [tickDistance] is the first tick,
   * although the division can miss the whole number: 0.07 / 0.01 is 7.000000000000001.
   */
  @HotPath
  @Domain
  fun calculateTickBase(@Domain lowerRounded: Double, @Domain tickDistance: Double): Double {
    @Domain val firstTick = ceil(lowerRounded / tickDistance - RoundingTolerance) * tickDistance
    // Adding 0.0 turns -0.0 into 0.0
    return (firstTick + 0.0).coerceAtLeast(lowerRounded)
  }

  /**
   * The share of a tick distance that counts as a rounding error of `Double`
   */
  private const val RoundingTolerance: Double = 1e-9
}
