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
package com.meistercharts.algorithms.layers.debug

import com.meistercharts.algorithms.layers.LayerType
import com.meistercharts.algorithms.layers.Layers
import com.meistercharts.algorithms.layers.text.TextLayer
import com.meistercharts.algorithms.layers.toggleShortcut
import com.meistercharts.algorithms.layers.visibleWithState
import com.meistercharts.color.Color
import com.meistercharts.font.FontDescriptorFragment
import com.meistercharts.geometry.DirectionBasedBasePointProvider
import com.meistercharts.model.Insets
import com.meistercharts.version.MeisterChartsVersion
import it.neckar.events.KeyCode
import it.neckar.events.KeyStroke
import it.neckar.events.ModifierCombination
import it.neckar.geometry.Direction
import it.neckar.open.kotlin.lang.asProvider

/**
 * Adds the version number layer - permanently visible
 */
@IgnorableReturnValue
fun Layers.addVersionNumber(anchorDirection: Direction = Direction.TopRight): TextLayer {
  return versionNumberLayer(anchorDirection).also {
    addLayer(it)
  }
}

/**
 * Creates a version number layer
 */
private fun versionNumberLayer(anchorDirection: Direction = Direction.TopRight): TextLayer {
  return TextLayer({ _, _ -> listOf(MeisterChartsVersion.versionAsStringVerbose) }) {
    textColor = Color.gray
    font = FontDescriptorFragment(12.0).asProvider()
    this.anchorDirection = anchorDirection
    anchorPointProvider = DirectionBasedBasePointProvider(anchorDirection)
    margin = Insets.of(4.0)
  }.apply {
    type = LayerType.Notification
  }
}

/**
 * Adds a version number layer that is hidden by default.
 * The Shortcut Ctrl-Alt-V toggles the visibility
 */
fun Layers.addVersionNumberHidden(anchorDirection: Direction = Direction.TopRight) {
  val layer = versionNumberLayer(anchorDirection)
    .visibleWithState(false)
    .toggleShortcut(KeyStroke(KeyCode('V'), ModifierCombination.CtrlAlt))

  this.addLayer(layer)
}
