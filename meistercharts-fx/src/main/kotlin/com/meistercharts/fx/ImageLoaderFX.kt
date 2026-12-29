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

import com.meistercharts.canvas.Image
import com.meistercharts.canvas.JvmImageLoader
import com.meistercharts.events.ImageLoadedEventBroker
import com.meistercharts.fx.canvas.create
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsBytes
import io.ktor.http.HttpHeaders
import it.neckar.open.http.Url
import javafx.application.Platform
import kotlinx.coroutines.runBlocking
import java.io.ByteArrayInputStream
import kotlin.concurrent.thread
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Loader for JVM images using JavaFX
 */
class ImageLoaderFX(
  /**
   * Bounds one download from the connect to the last byte
   */
  requestTimeout: Duration = 2.minutes,
) : JvmImageLoader {
  private val httpClient: HttpClient = HttpClient(CIO) {
    expectSuccess = true
    install(HttpTimeout) {
      connectTimeoutMillis = StallTimeout.inWholeMilliseconds
      socketTimeoutMillis = StallTimeout.inWholeMilliseconds
      requestTimeoutMillis = requestTimeout.inWholeMilliseconds
    }
  }

  override fun loadImage(url: Url, callback: (Image) -> Unit) {
    //The thread handle is intentionally discarded - the thread terminates on its own after
    //calling the callback. Captured in a named val to satisfy the return-value checker.
    @Suppress("UNUSED_VARIABLE")
    val loaderThread = thread {
      when (url) {
        is Url.DataScheme -> {
          val fxImage: javafx.scene.image.Image = javafx.scene.image.Image(url.value)
          callback(Image.create(fxImage, fxImage.size))
          return@thread
        }

        else -> {
          val javaFxImage = javafx.scene.image.Image(ByteArrayInputStream(runBlocking { download(url) }))
          val image = Image.create(javaFxImage, javaFxImage.size)

          Platform.runLater {
            callback(image)
            ImageLoadedEventBroker.notifyLoaded()
          }
        }
      }
    }
  }

  internal suspend fun download(url: Url): ByteArray {
    return httpClient.get(url.value) {
      header(HttpHeaders.UserAgent, "Neckar IT GmbH, MeisterCharts, info@neckar.it, +49 (0)7473 - 959 49 60")
    }.bodyAsBytes()
  }

  private companion object {
    /** Bounds the connect and each pause between two packets */
    val StallTimeout: Duration = 30.seconds
  }
}
