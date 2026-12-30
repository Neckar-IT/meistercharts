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
package com.meistercharts.algorithms.axis.time

import assertk.*
import assertk.assertions.*
import com.meistercharts.axis.time.DistanceDays
import com.meistercharts.axis.time.DistanceDays.TicksPerMonth
import com.meistercharts.axis.time.DistanceHours
import com.meistercharts.axis.time.DistanceMillis
import com.meistercharts.axis.time.DistanceMinutes
import com.meistercharts.axis.time.DistanceMonths
import com.meistercharts.axis.time.DistanceSeconds
import com.meistercharts.axis.time.DistanceYears
import com.meistercharts.axis.time.TimeTickDistance
import it.neckar.datetime.minimal.LocalDateTime
import it.neckar.datetime.minimal.TimeConstants
import it.neckar.datetime.minimal.TimeZone
import it.neckar.open.unit.si.ms
import org.junit.jupiter.api.Test

/**
 * Which distance a minimum distance leads to, and how the distances relate to each other.
 */
class TimeTickDistanceSelectionTest {
  private val second: @ms Double = TimeConstants.MillisPerSecond
  private val minute: @ms Double = TimeConstants.MillisPerMinute
  private val hour: @ms Double = TimeConstants.MillisPerHour
  private val day: @ms Double = TimeConstants.MillisPerDay

  @Test
  fun `ticks have the smallest round distance that is not below the minimum`() {
    val expected = mapOf(
      0.0 to "DistanceMillis(1.0)",
      0.3 to "DistanceMillis(1.0)",
      1.0 to "DistanceMillis(1.0)",
      1.5 to "DistanceMillis(2.0)",
      2.0 to "DistanceMillis(2.0)",
      2.2 to "DistanceMillis(2.5)",
      25.0 to "DistanceMillis(25.0)",
      26.0 to "DistanceMillis(50.0)",
      70.0 to "DistanceMillis(100.0)",
      500.0 to "DistanceMillis(500.0)",
      501.0 to "DistanceSeconds(1)",
      second to "DistanceSeconds(1)",
      second + 1.0 to "DistanceSeconds(2)",
      minute to "DistanceSeconds(60)",
      minute + 1.0 to "DistanceMinutes(2)",
      11.0 * minute to "DistanceMinutes(15)",
      30.0 * minute to "DistanceMinutes(30)",
      30.0 * minute + 1.0 to "DistanceHours(hours=1)",
      5.0 * hour to "DistanceHours(hours=6)",
      12.0 * hour to "DistanceHours(hours=12)",
      12.0 * hour + 1.0 to "DistanceDays(EveryDay)",
      day to "DistanceDays(EveryDay)",
      day + 1.0 to "DistanceDays(Every5Days)",
      6.0 * day to "DistanceDays(Every10Days)",
      15.0 * day to "DistanceDays(Every15Days)",
      15.0 * day + 1.0 to "DistanceMonths(1)",
      28.0 * day to "DistanceMonths(1)",
      29.0 * day to "DistanceMonths(2)",
      60.0 * day to "DistanceMonths(3)",
      168.0 * day to "DistanceMonths(6)",
      168.0 * day + 1.0 to "DistanceYears(1, Astronomical)",
      365.0 * day to "DistanceYears(1, Astronomical)",
      365.0 * day + 1.0 to "DistanceYears(2, Astronomical)",
      2.0 * 365.0 * day to "DistanceYears(2, Astronomical)",
      20.0 * 365.0 * day to "DistanceYears(20, Astronomical)",
      30.0 * 365.0 * day to "DistanceYears(50, Astronomical)",
    )

    assertThat(expected.mapValues { (minimum, _) -> TimeTickDistance.forTicks(minimum).toString() }).isEqualTo(expected)
  }

  @Test
  fun `offsets have one unit of the calendar or a power of ten`() {
    val expected = mapOf(
      100.0 to "DistanceMillis(100.0)",
      101.0 to "DistanceMillis(1000.0)",
      501.0 to "DistanceSeconds(1)",
      2.0 * second to "DistanceSeconds(1)",
      2.0 * second + 1.0 to "DistanceMinutes(1)",
      2.0 * minute to "DistanceMinutes(1)",
      2.0 * minute + 1.0 to "DistanceHours(hours=1)",
      2.0 * hour to "DistanceHours(hours=1)",
      2.0 * hour + 1.0 to "DistanceDays(EveryDay)",
      2.0 * day to "DistanceDays(EveryDay)",
      2.0 * day + 1.0 to "DistanceMonths(1)",
      60.0 * day to "DistanceMonths(1)",
      60.0 * day + 1.0 to "DistanceYears(1, Astronomical)",
      366.0 * day to "DistanceYears(10, Astronomical)",
    )

    assertThat(expected.mapValues { (minimum, _) -> TimeTickDistance.forOffsets(minimum).toString() }).isEqualTo(expected)
  }

  @Test
  fun `a negative minimum distance is refused`() {
    assertFailure { TimeTickDistance.forTicks(-1.0) }.hasMessage("min tick distance must be greater than or equal to 0 but was <-1.0>")
    assertFailure { TimeTickDistance.forOffsets(-1.0) }.hasMessage("min tick distance must be greater than or equal to 0 but was <-1.0>")
  }

  @Test
  fun `the indices of neighbouring ticks differ by one across month ends and a leap day`() {
    // 2023-12-15 to 2024-12-15: every length of a month but 28 days, and the switches of the summer time
    @ms val start = LocalDateTime.of(2023, 12, 15, 0, 0, 0).toMillis(offset = 0.0)
    @ms val end = LocalDateTime.of(2024, 12, 15, 0, 0, 0).toMillis(offset = 0.0)
    val distances = listOf(
      DistanceMonths(1),
      DistanceMonths(3),
      DistanceDays(TicksPerMonth.EveryDay),
      DistanceDays(TicksPerMonth.Every5Days),
      DistanceDays(TicksPerMonth.Every10Days),
      DistanceDays(TicksPerMonth.Every15Days),
      DistanceHours(1),
      DistanceHours(6),
    )

    val stepsByDistance = distances.associate { distance ->
      val indices = distance.calculateTicks(start, end, TimeZone.Berlin).toDoubleArray().map { distance.calculateEstimatedIndex(it, TimeZone.Berlin).value }
      distance.toString() to indices.zipWithNext { index, next -> next - index }.toSet()
    }

    assertThat(stepsByDistance).isEqualTo(distances.associate { it.toString() to setOf(1) })
  }

  @Test
  fun `a distance of a smaller unit is smaller and within one unit the length decides`() {
    val ascending = listOf(
      DistanceMillis(5_000.0),
      DistanceSeconds(1),
      DistanceSeconds(60),
      DistanceMinutes(1),
      DistanceMinutes(30),
      DistanceHours(1),
      DistanceHours(12),
      DistanceDays(TicksPerMonth.EveryDay),
      DistanceDays(TicksPerMonth.Every5Days),
      DistanceDays(TicksPerMonth.Every10Days),
      DistanceDays(TicksPerMonth.Every15Days),
      DistanceMonths(1),
      DistanceMonths(6),
      DistanceYears(1),
      DistanceYears(10),
    )

    assertThat(ascending.reversed().sorted().map { it.toString() }).isEqualTo(ascending.map { it.toString() })
  }

  @Test
  fun `the smallest tick distance follows the unit of the offset`() {
    val expected = mapOf(
      DistanceYears(1) to "DistanceDays(EveryDay)",
      DistanceMonths(1) to "DistanceDays(EveryDay)",
      DistanceDays(TicksPerMonth.EveryDay) to "DistanceMinutes(1)",
      DistanceHours(1) to "DistanceMillis(1.0)",
      DistanceMinutes(1) to "DistanceMillis(1.0)",
      DistanceSeconds(1) to "DistanceMillis(1.0)",
      DistanceMillis(100.0) to "DistanceMillis(1.0)",
    )

    assertThat(expected.mapValues { (offset, _) -> offset.smallestPossibleTickDistance().toString() }).isEqualTo(expected)
  }
}
