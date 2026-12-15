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

package com.meistercharts.time

import assertk.*
import assertk.assertions.*
import com.meistercharts.fx.TimerImplementationFX
import it.neckar.open.javafx.FxUtils
import it.neckar.open.javafx.JavaFxTimer
import it.neckar.open.javafx.test.JavaFxTest
import it.neckar.open.time.delay
import it.neckar.open.time.timerImplementation
import javafx.application.Platform
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.milliseconds

/**
 * The callbacks only record into atomics; every assertion runs on the test thread,
 * because a failing assertion on the FX thread cannot fail the test.
 */
@JavaFxTest
class TimerFXTest {
  @BeforeEach
  fun setUp() {
    timerImplementation = TimerImplementationFX()
  }

  @Test
  fun `delay runs the callback once on the FX thread`() {
    val calls = AtomicInteger()
    val ranOnFxThread = AtomicBoolean()

    delay(10.milliseconds) {
      ranOnFxThread.set(Platform.isFxApplicationThread())
      calls.incrementAndGet()
    }

    FxUtils.waitFor { calls.get() > 0 }
    Thread.sleep(100)
    JavaFxTimer.waitForPaintPulse()

    assertThat(calls.get()).isEqualTo(1)
    assertThat(ranOnFxThread.get()).isTrue()
  }

  @Test
  fun `a disposed delay never runs`() {
    val called = AtomicBoolean()

    delay(500.milliseconds) { called.set(true) }.dispose()

    Thread.sleep(700)
    JavaFxTimer.waitForPaintPulse()
    assertThat(called.get()).isFalse()
  }

  @Test
  fun `repeat runs on the FX thread until disposed`() {
    val calls = AtomicInteger()
    val ranOffFxThread = AtomicBoolean()

    val disposable = it.neckar.open.time.repeat(16.milliseconds) {
      if (!Platform.isFxApplicationThread()) {
        ranOffFxThread.set(true)
      }
      calls.incrementAndGet()
    }
    try {
      FxUtils.waitFor { calls.get() > 4 }
    } finally {
      disposable.dispose()
    }
    JavaFxTimer.waitForPaintPulse()
    JavaFxTimer.waitForPaintPulse()
    val callsAfterDispose = calls.get()

    Thread.sleep(100)
    JavaFxTimer.waitForPaintPulse()
    JavaFxTimer.waitForPaintPulse()

    assertThat(calls.get()).isEqualTo(callsAfterDispose)
    assertThat(ranOffFxThread.get()).isFalse()
  }
}
