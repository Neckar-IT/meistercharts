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

import it.neckar.open.unit.si.ms
import kotlinx.serialization.Serializable

/**
 * One entry of a lane or one part of an entry as `zeitstrahl-poc-server` answers it; `start` and `end` in milliseconds since 1970-01-01T00:00:00Z.
 */
@Serializable
data class ZeitstrahlPocEntry(
  val id: EntryId,
  val kind: ZeitstrahlPocEntryKind,
  val title: String,
  val start: @ms Double,
  val end: @ms Double,
  val importance: Importance,
  /** Every entry this entry is a part of, transitively. */
  val partOf: List<EntryId>,
  /** The number of entries below this entry. */
  val childCount: Int,
) {
  /** A period with parts is a node of the tree: it opens into a frame with its parts. */
  val isNode: Boolean
    get() = kind == ZeitstrahlPocEntryKind.Period && childCount > 0
}
