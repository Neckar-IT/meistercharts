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
package com.meistercharts.history

import assertk.*
import assertk.assertions.*
import com.meistercharts.history.impl.EmptyHistoryStorage
import it.neckar.open.test.utils.DisableLogging
import org.junit.jupiter.api.Test

@DisableLogging
class QueryInfoHistoryStorageTest {
  @Test
  fun testCallbacks() {
    val historyStorage = EmptyHistoryStorage().withQueryMonitor()

    val distinctQueries = mutableListOf<HistoryBucketDescriptor>()
    val newDescriptorQueries = mutableListOf<HistoryBucketDescriptor>()

    historyStorage.onQuery { distinctQueries.add(it) }
    historyStorage.onQueryForNewDescriptor { newDescriptorQueries.add(it) }

    assertThat(historyStorage.query(10.0, 30.0, SamplingPeriod.Every30Days)).isEmpty()
    assertThat(historyStorage.query(10.0, 30.0, SamplingPeriod.Every30Days)).isEmpty()
    assertThat(historyStorage.query(10.0, 30.0, SamplingPeriod.Every30Days)).isEmpty()

    assertThat(historyStorage.query(10.0, 30.0, SamplingPeriod.Every24Hours)).isEmpty()
    assertThat(historyStorage.query(10.0, 30.0, SamplingPeriod.Every30Days)).isEmpty()

    val every30Days = HistoryBucketDescriptor.forStart(0.0, SamplingPeriod.Every30Days.toHistoryBucketRange())
    val every24Hours = HistoryBucketDescriptor.forStart(0.0, SamplingPeriod.Every24Hours.toHistoryBucketRange())

    assertThat(distinctQueries).containsExactly(every30Days, every24Hours, every30Days)
    assertThat(newDescriptorQueries).containsExactly(every30Days, every24Hours)
  }
}
