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
package com.meistercharts.fx.debug

import assertk.*
import assertk.assertions.*
import it.neckar.open.javafx.test.JavaFxTest
import org.junit.jupiter.api.Test
import java.lang.ref.Reference
import java.lang.ref.WeakReference
import kotlin.time.Duration.Companion.milliseconds

@JavaFxTest
class MemoryLeakVerifierTest {
  @Test
  fun `an unreachable object is collected`() {
    val verifier = MemoryLeakVerifier(unreachableObject())

    verifier.assertGarbageCollected()

    assertThat(verifier.reference.get()).isNull()
  }

  @Test
  fun `a reachable object fails after the last collection`() {
    val reachable = MyDataClass("asdf")

    assertFailure {
      MemoryLeakVerifier(WeakReference(reachable), maxGcIterations = 2, gcSleepTime = 1.milliseconds).assertGarbageCollected()
    }.hasMessage("object <MyDataClass(name=asdf)> should not exist after 2 collections")

    Reference.reachabilityFence(reachable)
  }

  /**
   * A method of its own, so that no local variable of the test keeps the object reachable
   */
  private fun unreachableObject() = WeakReference(MyDataClass("asdf"))

  data class MyDataClass(val name: String)
}
