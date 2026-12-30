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

import com.meistercharts.annotations.ContentArea
import com.meistercharts.annotations.Zoomed
import com.meistercharts.model.Insets
import com.meistercharts.model.Zoom
import it.neckar.geometry.AxisOrientationX
import it.neckar.geometry.AxisOrientationY
import it.neckar.geometry.AxisSelection
import it.neckar.geometry.Distance
import it.neckar.geometry.Size
import it.neckar.open.annotations.Allocates
import it.neckar.open.annotations.AllocationCost
import it.neckar.open.annotations.AllocationFree
import it.neckar.open.observable.ObservableObject
import it.neckar.open.unit.number.MayBeZero
import it.neckar.open.unit.number.Positive

/**
 * Contains the setter for the chart state
 *
 */
interface MutableChartState : ObservableChartState {
  @AllocationFree
  override var axisOrientationX: AxisOrientationX

  @AllocationFree
  override var axisOrientationY: AxisOrientationY


  @AllocationFree
  override var windowTranslation: @Zoomed @MayBeZero Distance

  @AllocationFree
  override var windowTranslationX: @Zoomed @MayBeZero Double

  @AllocationFree
  override var windowTranslationY: @Zoomed @MayBeZero Double

  override val windowTranslationProperty: ObservableObject<@Zoomed @MayBeZero Distance>


  @AllocationFree
  override var contentViewportMarginTop: @Zoomed @MayBeZero Double

  @AllocationFree
  override var contentViewportMarginRight: @Zoomed @MayBeZero Double

  @AllocationFree
  override var contentViewportMarginBottom: @Zoomed @MayBeZero Double

  @AllocationFree
  override var contentViewportMarginLeft: @Zoomed @MayBeZero Double

  @AllocationFree
  override var contentViewportMargin: @Zoomed Insets

  override val contentViewportMarginProperty: ObservableObject<@Zoomed Insets>


  @AllocationFree
  override var zoomX: Double

  @AllocationFree
  override var zoomY: Double

  @AllocationFree
  override var zoom: Zoom

  override val zoomProperty: ObservableObject<Zoom>


  @AllocationFree
  override var contentAreaWidth: @ContentArea @MayBeZero Double

  @AllocationFree
  override var contentAreaHeight: @ContentArea @MayBeZero Double

  @AllocationFree
  override var contentAreaSize: @ContentArea @MayBeZero Size

  override val contentAreaSizeProperty: ObservableObject<@ContentArea @MayBeZero Size>


  @AllocationFree
  override var windowWidth: @Zoomed @MayBeZero Double

  @AllocationFree
  override var windowHeight: @Zoomed @MayBeZero Double

  @AllocationFree
  override var windowSize: @Zoomed @MayBeZero Size

  override val windowSizeProperty: ObservableObject<@Zoomed @MayBeZero Size>


  override val axisOrientationXProperty: ObservableObject<AxisOrientationX>

  override val axisOrientationYProperty: ObservableObject<AxisOrientationY>


  /**
   * Binds the properties bidirectional to the other state.
   *
   * This method may be used to synchronize two chart states of two different chart canvas objects.
   * Therefore, they zoom and pan synchronized.
   */
  @Allocates(AllocationCost.Constant)
  fun bindBidirectional(otherState: MutableChartState, axisSelection: AxisSelection)

  /**
   * Sets the zoom for the given axis selection.
   */
  @Allocates(AllocationCost.Constant)
  fun setZoom(newZoom: @Positive Zoom, axisSelection: AxisSelection) {
    setZoom(newZoom.scaleX, newZoom.scaleY, axisSelection)
  }

  /**
   * Sets the zoom for the given axis selection.
   */
  @Allocates(AllocationCost.Constant)
  fun setZoom(newZoomFactorX: @Positive Double, newZoomFactorY: @Positive Double, axisSelection: AxisSelection) {
    when (axisSelection) {
      AxisSelection.Both -> zoom = Zoom.of(newZoomFactorX, newZoomFactorY)
      AxisSelection.X -> zoom = zoom.withX(newZoomFactorX)
      AxisSelection.Y -> zoom = zoom.withY(newZoomFactorY)
      AxisSelection.None -> {
        //do nothing
      }
    }
  }

  /**
   * Sets the window translation for the given axis selection.
   */
  @Allocates(AllocationCost.Constant)
  fun setWindowTranslation(newTranslation: Distance, axisSelection: AxisSelection) {
    when (axisSelection) {
      AxisSelection.Both -> windowTranslation = newTranslation
      AxisSelection.X -> windowTranslationX = newTranslation.x
      AxisSelection.Y -> windowTranslationY = newTranslation.y
      AxisSelection.None -> {
        //do nothing
      }
    }
  }
}
