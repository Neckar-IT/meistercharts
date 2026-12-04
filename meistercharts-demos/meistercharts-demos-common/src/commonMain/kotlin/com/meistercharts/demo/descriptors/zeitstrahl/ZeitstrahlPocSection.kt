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
 * One section of a periodization; `level` 0 is the coarsest; `start` and `end` in milliseconds since 1970-01-01T00:00:00Z.
 */
@Serializable
data class ZeitstrahlPocSection(
  val id: EntryId,
  val title: String,
  val level: Int,
  val start: @ms Double,
  val end: @ms Double,
)
