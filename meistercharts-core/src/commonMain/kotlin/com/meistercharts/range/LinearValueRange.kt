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
package com.meistercharts.range

import com.meistercharts.annotations.Domain
import com.meistercharts.annotations.DomainRelative
import it.neckar.open.annotations.Allocates
import it.neckar.open.annotations.AllocationCost
import it.neckar.open.annotations.AllocationFree
import it.neckar.open.unit.number.MayBeNaN
import it.neckar.open.unit.other.pct

/**
 * Represents a linear value range that has a start and end.
 * All values are calculated by interpolating
 */
open class LinearValueRange(
  start: @Domain Double,
  end: @Domain Double
) : ValueRange(start, end) {

  /**
   * Converts a domain value to domain relative.
   *
   * ATTENTION: Only works for *absolute* domain values.
   * For deltas between two domain values use [deltaToDomainRelative] instead.
   *
   * ATTENTION: Will return Nan/Infinity/-Infinity if [delta] of this value range is 0.0
   */
  @AllocationFree
  override fun toDomainRelative(@Domain domainValue: Double): @DomainRelative @MayBeNaN Double {
    return (domainValue - start) / delta
  }

  /**
   * Converts a delta to a domain relative delta
   * ATTENTION: Will return Nan/Infinity/-Infinity if [delta] of this value range is 0.0
   */
  @AllocationFree
  fun deltaToDomainRelative(@Domain domainDelta: Double): @DomainRelative @MayBeNaN Double {
    return domainDelta / delta
  }

  @AllocationFree
  override fun toDomain(@DomainRelative domainRelative: Double): @Domain Double {
    return domainRelative * delta + start
  }

  /**
   * Converts a delta from domain relative to domain
   */
  @AllocationFree
  fun deltaToDomain(@DomainRelative domainRelative: Double): @Domain Double {
    return domainRelative * delta
  }

  @Allocates(AllocationCost.Constant)
  fun withStart(newStart: @Domain Double): LinearValueRange {
    return LinearValueRange(newStart, end)
  }

  @Allocates(AllocationCost.Constant)
  fun withEnd(newEnd: @Domain Double): LinearValueRange {
    return LinearValueRange(start, newEnd)
  }

  /**
   * Returns a new [LinearValueRange] that represents a range that is reduced by the specified [percentage].
   * The range is reduced by subtracting a fixed percentage of the range from both the start and end values,
   * so that the center of the range is maintained.
   */
  @Allocates(AllocationCost.Constant)
  fun reduced(percentage: @pct Double): LinearValueRange {
    val diff = (delta * percentage) / 2.0
    val newStart = start + diff
    val newEnd = end - diff
    return linear(newStart, newEnd)
  }
}
