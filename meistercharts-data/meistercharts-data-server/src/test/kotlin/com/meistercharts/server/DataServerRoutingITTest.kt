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
package com.meistercharts.server

import assertk.*
import assertk.assertions.*
import com.meistercharts.data.rest.MeisterchartsDataEndpoints
import com.meistercharts.history.HistoryBucket
import com.meistercharts.history.HistoryBucketDescriptor
import com.meistercharts.history.HistoryBucketRange
import com.meistercharts.history.HistoryUpdateInfo
import com.meistercharts.history.impl.MockSinusHistoryStorage
import com.meistercharts.history.rest.HistoryBucketList
import com.meistercharts.history.storage.FileHistoryStorage
import com.meistercharts.time.TimeRange
import io.ktor.server.testing.*
import it.neckar.open.kotlin.serializers.JsonFormat
import it.neckar.rest.test.*
import it.neckar.ktor.client.getJson
import it.neckar.ktor.client.putJson
import it.neckar.open.http.Url
import it.neckar.open.test.utils.DisableLogging
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

@DisableLogging
class DataServerRoutingITTest {
  val serverUrl = Url.localhostHttp(80)
  val range: HistoryBucketRange = HistoryBucketRange.HundredMillis

  lateinit var historyStorage: FileHistoryStorage

  @BeforeEach
  fun setup(@TempDir baseDir: File) {
    historyStorage = FileHistoryStorage(baseDir, JsonFormat.Wire)

    listOf(1.5927516E12, 1.5927516001E12, 1.5927516002E12, 1.5927516003E12).forEach { timestamp ->
      val bucket = MockSinusHistoryStorage().get(HistoryBucketDescriptor.forTimestamp(timestamp, range))
      historyStorage.storeWithoutCache(bucket, HistoryUpdateInfo(range.samplingPeriod, TimeRange(bucket.start, bucket.end)))
    }
  }

  @Test
  fun testGet(): Unit = testApplication {
    application {
      historyRouting(historyStorage, ClientUpdatesSupport.create())
      installJsonSupportForTests()
    }
    val client = createClient {
      setupTestClient(jwtConfiguration = null)
    }
    val descriptor = HistoryBucketDescriptor.forTimestamp(1.5927516E12, range)

    val receivedBucket: HistoryBucket = client.getJson(serverUrl, MeisterchartsDataEndpoints.History.bucketUrl(descriptor.bucketRange, descriptor.start))

    assertThat(receivedBucket.start).isEqualTo(descriptor.start)
  }

  @Test
  fun testPost(): Unit = testApplication {
    application {
      historyRouting(historyStorage, ClientUpdatesSupport.create())
      installJsonSupportForTests()
    }
    val client = createClient {
      setupTestClient(jwtConfiguration = null)
    }
    val bucket = MockSinusHistoryStorage().get(HistoryBucketDescriptor.forTimestamp(1.5927516E12, HistoryBucketRange.FiveYears))

    val receivedHttpResponse = client.putJson(serverUrl, MeisterchartsDataEndpoints.History.bucketsStoreUrl(), bucket)

    assertThat(receivedHttpResponse).isCreated()
  }

  @Test
  fun testQuery(): Unit = testApplication {
    application {
      historyRouting(historyStorage, ClientUpdatesSupport.create())
      installJsonSupportForTests()
    }
    val client = createClient {
      setupTestClient(jwtConfiguration = null)
    }

    val receivedBucketList: HistoryBucketList = client.getJson(serverUrl, MeisterchartsDataEndpoints.History.queryUrl(range, 1.5927516E12, 1.5927516003E12))

    assertThat(receivedBucketList.buckets).hasSize(4)
  }
}
