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
package com.meistercharts.history.storage

import assertk.*
import assertk.assertions.*
import com.meistercharts.history.HistoryBucketDescriptor
import com.meistercharts.history.HistoryBucketRange
import com.meistercharts.history.impl.MockSinusHistoryStorage
import org.junit.jupiter.api.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.FilterInputStream
import java.io.FilterOutputStream

class GZippedHistoryStorageSerializerTest {
  private val plain = JsonHistoryStorageSerializer()
  private val zipped = GZippedHistoryStorageSerializer(plain)
  private val bucket = MockSinusHistoryStorage().get(HistoryBucketDescriptor.forTimestamp(1_592_750_795_300.0, HistoryBucketRange.HundredMillis))

  @Test
  fun `a zipped bucket is smaller and reads back with the same content`() {
    val plainOut = ByteArrayOutputStream().also { plain.serialize(bucket, it) }
    val zippedOut = ByteArrayOutputStream().also { zipped.serialize(bucket, it) }

    val read = zipped.deserialize(ByteArrayInputStream(zippedOut.toByteArray()))

    assertThat(zippedOut.size()).isLessThan(plainOut.size())
    assertThat(read).isEqualTo(bucket)
  }

  @Test
  fun `the streams stay open for their owner`() {
    var closed = 0
    val zippedOut = ByteArrayOutputStream()
    val out = object : FilterOutputStream(zippedOut) {
      override fun close() {
        closed++
      }
    }

    zipped.serialize(bucket, out)
    val read = zipped.deserialize(object : FilterInputStream(ByteArrayInputStream(zippedOut.toByteArray())) {
      override fun close() {
        closed++
      }
    })

    assertThat(read).isEqualTo(bucket)
    assertThat(closed).isEqualTo(0)
  }
}
