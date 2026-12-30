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
package com.meistercharts.state

import com.meistercharts.annotations.Window
import it.neckar.geometry.Axis
import it.neckar.geometry.AxisInversionInformation
import it.neckar.geometry.Coordinates
import it.neckar.open.annotations.Allocates
import it.neckar.open.annotations.AllocationCost
import it.neckar.open.annotations.AllocationFree
import it.neckar.open.unit.number.MayBeZero

/**
 * Base class for delegating chart states.
 *
 * Every value [ChartState] derives from other values is derived here again: the delegate would derive it from its own
 * values and ignore the overridden ones.
 */
abstract class DelegatingChartState(val delegate: ChartState) : ChartState by delegate {
  @AllocationFree
  override val hasAnyZeroSize: Boolean
    get() = super.hasAnyZeroSize

  @Allocates(AllocationCost.Constant)
  override val windowCenter: @Window @MayBeZero Coordinates
    get() = super.windowCenter

  @AllocationFree
  override fun axisOrientation(axis: Axis): AxisInversionInformation {
    return super.axisOrientation(axis)
  }

  @AllocationFree
  override fun isInWindowX(x: @Window Double): Boolean {
    return super.isInWindowX(x)
  }

  @AllocationFree
  override fun isInWindowY(y: @Window Double): Boolean {
    return super.isInWindowY(y)
  }
}
