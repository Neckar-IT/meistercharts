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
import it.neckar.open.javafx.test.JavaFxTest
import it.neckar.open.javafx.test.awaitAnimationPulse
import it.neckar.open.test.utils.WithVirtualTime
import it.neckar.open.time.VirtualNowProvider
import it.neckar.open.time.delay
import it.neckar.open.time.repeat
import it.neckar.open.time.timerImplementation
import javafx.application.Platform
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Duration.Companion.milliseconds

/**
 * The callbacks only record whether they run on the FX thread; every assertion runs on the test thread,
 * because a failing assertion on the FX thread cannot fail the test.
 */
@JavaFxTest
class TimerFXTest {
  private val callsOnFxThread = CopyOnWriteArrayList<Boolean>()

  @BeforeEach
  fun setUp() {
    timerImplementation = TimerImplementationFX()
  }

  @WithVirtualTime
  @Test
  fun `delay runs the callback once on the FX thread`(nowProvider: VirtualNowProvider) {
    delay(10.milliseconds) { callsOnFxThread.add(Platform.isFxApplicationThread()) }

    advanceTwice(nowProvider)

    assertThat(callsOnFxThread).containsExactly(true)
  }

  @WithVirtualTime
  @Test
  fun `a disposed delay never runs`(nowProvider: VirtualNowProvider) {
    delay(10.milliseconds) { callsOnFxThread.add(Platform.isFxApplicationThread()) }.dispose()

    advanceTwice(nowProvider)

    assertThat(callsOnFxThread).isEmpty()
  }

  @WithVirtualTime
  @Test
  fun `repeat runs on the FX thread until disposed`(nowProvider: VirtualNowProvider) {
    val disposable = repeat(10.milliseconds) { callsOnFxThread.add(Platform.isFxApplicationThread()) }

    advanceTwice(nowProvider)
    assertThat(callsOnFxThread).containsExactly(true, true)

    disposable.dispose()
    advanceTwice(nowProvider)
    assertThat(callsOnFxThread).containsExactly(true, true)
  }

  private fun advanceTwice(nowProvider: VirtualNowProvider) {
    kotlin.repeat(2) {
      nowProvider.advanceBy(10.0)
      awaitAnimationPulse()
    }
  }
}
