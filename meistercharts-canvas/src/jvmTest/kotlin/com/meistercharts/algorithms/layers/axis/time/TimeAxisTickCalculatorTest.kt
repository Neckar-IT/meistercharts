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
package com.meistercharts.algorithms.layers.axis.time

import assertk.*
import assertk.assertions.*
import com.meistercharts.axis.time.TimeAxisTickCalculator
import it.neckar.datetime.minimal.TimeConstants
import it.neckar.datetime.minimal.TimeZone
import it.neckar.open.collections.last
import it.neckar.open.formatting.formatUtc
import it.neckar.open.unit.si.ms
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.util.DefaultTimeZone
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.DurationUnit

@DefaultTimeZone("UTC")
class TimeAxisTickCalculatorTest {
  @Test
  fun testCalculateTickValuesGreaterThan84DaysMinDistance() {
    //https://www.epochconverter.com/
    //> 84 days (3 * 28) -> we expect a tick every half year
    @ms val tickDistanceGreaterThan84Days = 84.days.toDouble(DurationUnit.MILLISECONDS) + 1.0
    val start = 1023107291000.0
    assertThat(start.formatUtc()).isEqualTo("2002-06-03T12:28:11.000Z")
    val end = 1652829239000.0
    assertThat(end.formatUtc()).isEqualTo("2022-05-17T23:13:59.000Z")

    TimeAxisTickCalculator.calculateTickValues(
      start, //Monday, 3. June 2002 12:28:11
      end, //Tuesday, 17. May 2022 23:13:59
      tickDistanceGreaterThan84Days, TimeZone.UTC
    ).let {
      assertThat(it.size).isEqualTo(41)

      assertThat(it[0].formatUtc()).isEqualTo("2002-01-01T00:00:00.000Z")
      assertThat(it[1].formatUtc()).isEqualTo("2002-07-01T00:00:00.000Z")
      assertThat(it[2].formatUtc()).isEqualTo("2003-01-01T00:00:00.000Z")
      assertThat(it[3].formatUtc()).isEqualTo("2003-07-01T00:00:00.000Z")
      assertThat(it[4].formatUtc()).isEqualTo("2004-01-01T00:00:00.000Z")
      assertThat(it[5].formatUtc()).isEqualTo("2004-07-01T00:00:00.000Z")

      assertThat(it.last().formatUtc()).isEqualTo("2022-01-01T00:00:00.000Z")
    }
  }

  @Test
  fun testCalculateTickValuesGreaterThan10MinutesMinDistance() {
    //https://www.epochconverter.com/
    //> 10 minutes -> we expect a tick every 15 minutes
    @ms val tickDistanceGreaterThan10Minutes = 10.minutes.toDouble(DurationUnit.MILLISECONDS) + 1.0
    val startTimestamp = 1038935515000.0
    assertThat(startTimestamp.formatUtc()).isEqualTo("2002-12-03T17:11:55.000Z")

    TimeAxisTickCalculator.calculateTickValues(
      startTimestamp, //Tuesday, 3. December 2002 17:11:55
      1039334699000.0, //Sunday, 8. December 2002 08:04:59
      tickDistanceGreaterThan10Minutes, TimeZone.UTC
    ).let {
      assertThat(it[0].formatUtc()).isEqualTo("2002-12-03T17:00:00.000Z")
      assertThat(it[1].formatUtc()).isEqualTo("2002-12-03T17:15:00.000Z")
      assertThat(it[2].formatUtc()).isEqualTo("2002-12-03T17:30:00.000Z")
      assertThat(it[3].formatUtc()).isEqualTo("2002-12-03T17:45:00.000Z")
      assertThat(it[4].formatUtc()).isEqualTo("2002-12-03T18:00:00.000Z")
      assertThat(it[5].formatUtc()).isEqualTo("2002-12-03T18:15:00.000Z")
      assertThat(it[6].formatUtc()).isEqualTo("2002-12-03T18:30:00.000Z")
    }
  }

  @Test
  fun testCalculateTickValuesGreaterThan5SecondsMinDistance() {
    //https://www.epochconverter.com/
    //> 5 seconds -> we expect a tick every 10 seconds
    @ms val tickDistanceGreaterThan5Seconds = 5.seconds.toDouble(DurationUnit.MILLISECONDS) + 1.0
    val startTimestamp = 1038935515000.0
    assertThat(startTimestamp.formatUtc()).isEqualTo("2002-12-03T17:11:55.000Z")

    val endTimestamp = startTimestamp + TimeConstants.MillisPerSecond * 10 * 15
    assertThat(endTimestamp.formatUtc()).isEqualTo("2002-12-03T17:14:25.000Z")

    TimeAxisTickCalculator.calculateTickValues(
      startTimestamp, //Tuesday, 3. December 2002 17:11:55
      endTimestamp, //Wednesday, 4. December 2002 08:04:59
      tickDistanceGreaterThan5Seconds, TimeZone.UTC
    ).let {
      assertThat(it[0].formatUtc()).isEqualTo("2002-12-03T17:11:50.000Z")
      assertThat(it[1].formatUtc()).isEqualTo("2002-12-03T17:12:00.000Z")
      assertThat(it[2].formatUtc()).isEqualTo("2002-12-03T17:12:10.000Z")
      assertThat(it[3].formatUtc()).isEqualTo("2002-12-03T17:12:20.000Z")
      assertThat(it[4].formatUtc()).isEqualTo("2002-12-03T17:12:30.000Z")
    }
  }

  @Test
  fun testCalculateTickValuesGreaterThan3SecondsMinDistance() {
    //https://www.epochconverter.com/
    //> 3 seconds -> we expect a tick every 5 seconds
    @ms val tickDistanceGreaterThan3Seconds = 3.seconds.toDouble(DurationUnit.MILLISECONDS) + 1.0
    TimeAxisTickCalculator.calculateTickValues(
      1038935515000.0, //Tuesday, 3. December 2002 17:11:55
      1038953849000.0, //Tuesday, 3. December 2002 22:17:29
      tickDistanceGreaterThan3Seconds, TimeZone.UTC
    ).let {
      assertThat(it[0].formatUtc()).isEqualTo("2002-12-03T17:11:55.000Z")
      assertThat(it[1].formatUtc()).isEqualTo("2002-12-03T17:12:00.000Z")
      assertThat(it[2].formatUtc()).isEqualTo("2002-12-03T17:12:05.000Z")
      assertThat(it[3].formatUtc()).isEqualTo("2002-12-03T17:12:10.000Z")

      assertThat(it.last().formatUtc()).isEqualTo("2002-12-03T22:17:25.000Z")
    }
  }

  @Test
  fun testCalculateTickValuesGreaterThan2SecondsMinDistance() {
    //https://www.epochconverter.com/
    //> 2 seconds -> we expect a tick every 5 seconds
    @ms val tickDistanceGreaterThan2Seconds = 2.seconds.toDouble(DurationUnit.MILLISECONDS) + 1.0
    TimeAxisTickCalculator.calculateTickValues(
      1038935515000.0, //Tuesday, 3. December 2002 17:11:55
      1038953849000.0, //Tuesday, 3. December 2002 22:17:29
      tickDistanceGreaterThan2Seconds, TimeZone.UTC
    ).let {
      assertThat(it[0].formatUtc()).isEqualTo("2002-12-03T17:11:55.000Z")
      assertThat(it[1].formatUtc()).isEqualTo("2002-12-03T17:12:00.000Z")
      assertThat(it[2].formatUtc()).isEqualTo("2002-12-03T17:12:05.000Z")
      assertThat(it[3].formatUtc()).isEqualTo("2002-12-03T17:12:10.000Z")
      assertThat(it[4].formatUtc()).isEqualTo("2002-12-03T17:12:15.000Z")

      assertThat(it.last().formatUtc()).isEqualTo("2002-12-03T22:17:25.000Z")
    }
  }

  @Test
  fun testCalculateTickValuesGreaterThan250MillisMinDistance() {
    //https://www.epochconverter.com/
    //> 250 milliseconds -> we expect a tick every 500 ms
    @ms val tickDistanceGreaterThan250Milliseconds = 251.0
    val start = 1038935515000.0
    assertThat(start.formatUtc()).isEqualTo("2002-12-03T17:11:55.000Z")
    val end = start + 500.0 * 20
    assertThat(end.formatUtc()).isEqualTo("2002-12-03T17:12:05.000Z")

    val delta = end - start
    assertThat(delta / 500.0).isEqualTo(20.0)

    TimeAxisTickCalculator.calculateTickValues(
      start, //Tuesday, 3. December 2002 17:11:55
      end, //Tuesday, 3. December 2002 22:17:29
      tickDistanceGreaterThan250Milliseconds, TimeZone.UTC
    ).let {
      assertThat(it[0].formatUtc()).isEqualTo("2002-12-03T17:11:55.000Z")
      assertThat(it[1].formatUtc()).isEqualTo("2002-12-03T17:11:55.500Z")
      assertThat(it[2].formatUtc()).isEqualTo("2002-12-03T17:11:56.000Z")
      assertThat(it[3].formatUtc()).isEqualTo("2002-12-03T17:11:56.500Z")

      assertThat(it.last().formatUtc()).isEqualTo("2002-12-03T17:12:05.000Z")
    }
  }

  @Test
  fun testCalculateTickValuesGreaterThan5MillisMinDistance() {
    //https://www.epochconverter.com/
    //> 5 milliseconds -> we expect a tick every 10 ms
    @ms val tickDistanceGreaterThan5Milliseconds = 6.0
    TimeAxisTickCalculator.calculateTickValues(
      1038935515000.0, //Tuesday, 3. December 2002 17:11:55
      1038935606333.0, //Tuesday, 3. December 2002 17:13:26
      tickDistanceGreaterThan5Milliseconds, TimeZone.UTC
    ).let {
      assertThat(it[0].formatUtc()).isEqualTo("2002-12-03T17:11:55.000Z")
      assertThat(it[1].formatUtc()).isEqualTo("2002-12-03T17:11:55.010Z")
      assertThat(it[2].formatUtc()).isEqualTo("2002-12-03T17:11:55.020Z")
      assertThat(it[3].formatUtc()).isEqualTo("2002-12-03T17:11:55.030Z")

      assertThat(it.last().formatUtc()).isEqualTo("2002-12-03T17:13:26.330Z")
    }
  }

  @Test
  fun testCalculateTickValuesVerySmallMinDistance() {
    //https://www.epochconverter.com/
    //we expect a tick every 1 ms (minimum value)
    @ms val minTickDistance = 0.3
    TimeAxisTickCalculator.calculateTickValues(
      1038935515000.0, //Tuesday, 3. December 2002 17:11:55.000
      1038935515333.117, //Tuesday, 3. December 2002 17:11:55.333
      minTickDistance, TimeZone.UTC
    ).let {
      assertThat(it[0]).isEqualTo(1038935515000.0)
      assertThat(it[1]).isEqualTo(1038935515001.0)
      assertThat(it[2]).isEqualTo(1038935515002.0)
      assertThat(it[3]).isEqualTo(1038935515003.0)

      assertThat(it.last()).isEqualTo(1038935515333.0)
    }
  }
}
