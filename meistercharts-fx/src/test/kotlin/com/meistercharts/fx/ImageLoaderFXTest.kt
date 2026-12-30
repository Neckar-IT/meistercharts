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
package com.meistercharts.fx

import assertk.assertFailure
import assertk.assertions.isInstanceOf
import io.ktor.client.plugins.HttpRequestTimeoutException
import it.neckar.open.http.Url
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.time.Duration.Companion.milliseconds

class ImageLoaderFXTest {
  @Test
  @Timeout(10)
  suspend fun `a server that never answers fails the download within the timeout`() {
    // The kernel accepts the connection into the backlog; nobody reads the request.
    ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { silent ->
      assertFailure { ImageLoaderFX(requestTimeout = 200.milliseconds).download(Url.absolute("http://127.0.0.1:${silent.localPort}/logo.png")) }
        .isInstanceOf<HttpRequestTimeoutException>()
    }
  }
}
