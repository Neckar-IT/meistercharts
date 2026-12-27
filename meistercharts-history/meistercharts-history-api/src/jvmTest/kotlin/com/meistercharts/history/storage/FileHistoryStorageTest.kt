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
@file:Suppress("RETURN_VALUE_NOT_USED") // Test scope: return values intentionally discarded

package com.meistercharts.history.storage

import assertk.*
import assertk.assertions.*
import com.meistercharts.time.TimeRange
import com.meistercharts.history.HistoryBucketDescriptor
import com.meistercharts.history.HistoryBucketRange
import com.meistercharts.history.HistoryUpdateInfo
import com.meistercharts.history.SamplingPeriod
import com.meistercharts.history.impl.MockSinusHistoryStorage
import it.neckar.open.kotlin.serializers.JsonFormat
import it.neckar.open.test.utils.doesNotExist
import it.neckar.open.test.utils.getAllChildrenNames
import kotlinx.serialization.json.Json


import org.junit.jupiter.api.*
import org.junit.jupiter.api.io.TempDir
import java.io.File
import com.meistercharts.history.DecimalDataSeriesCount
import com.meistercharts.history.EnumDataSeriesCount

class FileHistoryStorageTest {

  @Test
  fun testGetFile(@TempDir baseDirTemp: File) {
    val json: Json = JsonFormat.Wire
    val storage = FileHistoryStorage(baseDirTemp,json)
    val range = HistoryBucketRange.HundredMillis
    val descriptor: HistoryBucketDescriptor = HistoryBucketDescriptor.forTimestamp(1.5927516E12, range)
    val file = storage.getFile(descriptor)
    assertThat(file.name).contains(".json")
    assertThat(file).doesNotExist()
  }

  @Test
  fun testHistoryStorageLoad(@TempDir newTempDirectory: File){
    val json: Json = JsonFormat.Wire
    val historyStorage = FileHistoryStorage(newTempDirectory,json)
    val range = HistoryBucketRange.HundredMillis
    val descriptor: HistoryBucketDescriptor = HistoryBucketDescriptor.forTimestamp(1.5927516E12, range)
    val mockBucket = MockSinusHistoryStorage().get(descriptor)
    val updateInfo = HistoryUpdateInfo(SamplingPeriod.EveryHundredMillis, TimeRange(1.5927516E12, 1.5927517E12))
    historyStorage.storeWithoutCache(mockBucket, updateInfo)
    assertThat(newTempDirectory.getAllChildrenNames()).contains("0.json")
    val bucket = historyStorage.get(descriptor)

    assertThat(bucket).isNotNull()
    assertThat(bucket?.start).isEqualTo(descriptor.start)
    assertThat(bucket?.chunk?.values?.decimalHistoryValues?.values).isEqualTo(mockBucket.chunk.values.decimalHistoryValues.values)
    assertThat(bucket?.chunk?.values?.enumHistoryValues?.values).isEqualTo(mockBucket.chunk.values.enumHistoryValues.values)
  }

  @Test
  fun testHistoryStorageStoreAndLoad(@TempDir newTempDirectory: File) {
    val json: Json = JsonFormat.Wire
    val historyStorage = FileHistoryStorage(newTempDirectory,json)
    val descriptor: HistoryBucketDescriptor = HistoryBucketDescriptor.forTimestamp(100000.0, SamplingPeriod.EveryTenMillis)
    val mockBucket = MockSinusHistoryStorage().get(descriptor)
    val mockChunk = mockBucket.chunk
    historyStorage.storeWithoutCache(mockChunk, mockBucket.samplingPeriod)
    val incomingChunk = historyStorage.get(descriptor)?.chunk

    assertThat(incomingChunk).isNotNull()
    assertThat(incomingChunk?.decimalDataSeriesCount).isEqualTo(DecimalDataSeriesCount(3))
    assertThat(incomingChunk?.enumDataSeriesCount).isEqualTo(EnumDataSeriesCount(0))
    assertThat(incomingChunk?.timeStampsCount).isEqualTo(500)
    assertThat(incomingChunk?.values?.decimalHistoryValues?.values).isEqualTo(mockChunk.values.decimalHistoryValues.values)
  }

  @Test
  fun `consecutive 30-day buckets map to distinct files`(@TempDir baseDirTemp: File) {
    val storage = FileHistoryStorage(baseDirTemp, JsonFormat.Wire)
    val range = HistoryBucketRange.ThirtyDays

    //30-day buckets are epoch-aligned, not calendar-aligned. The previous scheme named the file
    //after the calendar month within a year-directory, so within a year (~12.17 bucket starts) two
    //buckets collided and overwrote each other. Every distinct bucket must map to a distinct file.
    val start = 1.5927516E12
    val paths = (0 until 40).map { i ->
      storage.getFile(HistoryBucketDescriptor.forTimestamp(start + i * range.duration, range)).absolutePath
    }
    assertThat(paths.toSet().size).isEqualTo(paths.size)
  }

  @Test
  fun `consecutive year-range buckets map to distinct files`(@TempDir baseDirTemp: File) {
    val storage = FileHistoryStorage(baseDirTemp, JsonFormat.Wire)

    //OneYear buckets are 360-day, epoch-aligned, NOT calendar-aligned. Naming the file after the
    //calendar year makes two consecutive buckets that start in the same calendar year collide.
    //Starting at epoch 0: bucket 0 starts 1970-01-01, bucket 1 starts 1970-12-27 - both calendar year 1970.
    //Every distinct bucket must map to a distinct file.
    val range = HistoryBucketRange.OneYear
    val paths = (0 until 5).map { i ->
      storage.getFile(HistoryBucketDescriptor.forTimestamp(i.toDouble() * range.duration, range)).absolutePath
    }
    assertThat(paths.toSet().size).isEqualTo(paths.size)
  }

  @Test
  fun testGetUpdates(@TempDir newTempDirectory: File){
    val json: Json = JsonFormat.Wire
    val historyStorage = FileHistoryStorage(newTempDirectory,json)
    val range = HistoryBucketRange.HundredMillis
    val descriptor: HistoryBucketDescriptor = HistoryBucketDescriptor.forTimestamp(1.5927516E12, range)
    val mockBucket = MockSinusHistoryStorage().get(descriptor)
    val updateInfo = HistoryUpdateInfo(SamplingPeriod.EveryHundredMillis, TimeRange(1.5927516E12, 1.5927517E12))
    historyStorage.storeWithoutCache(mockBucket, updateInfo)

    val updates = historyStorage.getUpdates()

    assertThat(updates).isNotEmpty()
    assertThat(updates.size).isEqualTo(1)
    assertThat(updates[0].start).isEqualTo(mockBucket.start)
  }

  @Test
  fun `each bucket range has its own directory layout`(@TempDir baseDir: File) {
    val storage = FileHistoryStorage(baseDir, JsonFormat.Wire)

    //Stored histories are found again only as long as these paths stay
    val paths = HistoryBucketRange.entries.map { range ->
      storage.getFile(HistoryBucketDescriptor.forTimestamp(timestamp, range)).relativeTo(baseDir).invariantSeparatorsPath
    }

    assertThat(paths).containsExactly(
      "HundredMillis/2020/6/21/14/46/35/300.json",
      "FiveSeconds/2020/6/21/14/46/35.json",
      "OneMinute/2020/6/21/14/46.json",
      "TenMinutes/2020/6/21/14/40.json",
      "OneHour/2020/6/21/14.json",
      "SixHours/2020/6/21/12.json",
      "OneDay/2020/6/21.json",
      "ThirtyDays/2020/614.json",
      "OneQuarter/2020/204.json",
      "OneYear/51.json",
      "FiveYears/10.json",
      "ThirtyYears/1.json",
      "NinetyYears/0.json",
      "SevenHundredTwentyYears/0.json",
    )
  }

  @Test
  fun `a bucket that was never stored is absent`(@TempDir baseDir: File) {
    val storage = FileHistoryStorage(baseDir, JsonFormat.Wire)
    val stored = MockSinusHistoryStorage().get(descriptor)
    val neverStored = descriptor.next()
    storage.storeWithoutCache(stored, HistoryUpdateInfo.from(descriptor))

    assertThat(storage.get(neverStored)).isNull()
    assertThat(storage.get(listOf(neverStored, descriptor)).map { it.descriptor }).containsExactly(descriptor)
  }

  @Test
  fun `storing and deleting a bucket notifies the observers`(@TempDir baseDir: File) {
    val storage = FileHistoryStorage(baseDir, JsonFormat.Wire)
    val updateInfo = HistoryUpdateInfo.from(descriptor)
    val filePresentAtUpdate = mutableListOf<Pair<HistoryUpdateInfo, Boolean>>()
    storage.observe { filePresentAtUpdate.add(it to storage.getFile(descriptor).exists()) }

    storage.storeWithoutCache(MockSinusHistoryStorage().get(descriptor), updateInfo)
    storage.delete(descriptor)

    assertThat(filePresentAtUpdate).containsExactly(updateInfo to true, updateInfo to false)
    assertThat(storage.get(descriptor)).isNull()
  }

  @Test
  fun `a delete that leaves the data on disk fails and notifies nobody`(@TempDir baseDir: File) {
    val storage = FileHistoryStorage(baseDir, JsonFormat.Wire)
    val updates = mutableListOf<HistoryUpdateInfo>()
    storage.observe { updates.add(it) }
    //A directory with content is the one path File.delete refuses for every user, root included
    storage.getFile(descriptor).resolve("content").mkdirs()

    assertFailure { storage.delete(descriptor) }
      .isInstanceOf<IllegalStateException>()
      .messageContains("Failed to delete history bucket file <${storage.getFile(descriptor).absolutePath}>")

    assertThat(updates).isEmpty()
  }

  @Test
  fun `a base directory that does not exist is refused`(@TempDir baseDir: File) {
    val missing = baseDir.resolve("missing")

    assertFailure { FileHistoryStorage(missing, JsonFormat.Wire) }
      .isInstanceOf<IllegalArgumentException>()
      .hasMessage("Invalid base dir: <${missing.absolutePath}>")
  }

  //2020-06-21T14:46:35.300Z
  private val timestamp: Double = 1_592_750_795_300.0
  private val descriptor: HistoryBucketDescriptor = HistoryBucketDescriptor.forTimestamp(timestamp, HistoryBucketRange.HundredMillis)
}
