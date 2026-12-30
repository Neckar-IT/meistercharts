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
package com.meistercharts.canvas.layout.buffer

import it.neckar.open.annotations.Allocates
import it.neckar.open.annotations.AllocationCost
import it.neckar.open.annotations.HotPath
import it.neckar.open.collections.fastForEach
import it.neckar.open.collections.fastForEachFiltered
import it.neckar.open.collections.fastForEachReversed
import it.neckar.open.collections.fastForEachWithIndex

/**
 * Abstract base class for a buffer for "normal" objects.
 * This class accepts all kinds of objects (e.g., Strings).
 *
 * Use [LayoutVariablesObjectBuffer] if the object extend [LayoutVariable]
 */
abstract class AbstractObjectMultiBuffer<T>(
  /**
   * The factory that is used to create new elements.
   *
   * ATTENTION: The factory is only called once for each index.
   * The created objects are reused for each layout pass afterward.
   */
  val factory: () -> T,
) : LayoutVariablesBuffer, LayoutVariableWithSize {

  /**
   * Contains the layout objects, that can be used for layout.
   * This list must never be used directly. Instead use [values]
   */
  internal val objectPool: MutableList<T> = mutableListOf()

  /**
   * Holds the active/used layout variables.
   * This list is always resized / refilled on size changes (from the [objectPool]).
   *
   * This list has the correct size.
   */
  @PublishedApi
  internal val values: MutableList<T> = mutableListOf()

  override val size: Int
    get() {
      return values.size
    }

  /**
   * Returns true if the buffer has no elements
   */
  override fun isEmpty(): Boolean {
    return values.isEmpty()
  }

  /**
   * Resets the size to 0.
   * Should only be used if the size is not known initially.
   * Use [prepare] if the size is already known
   */
  fun clear() {
    prepare(0)
  }

  /**
   * Increases the size by 1, adds a new element.
   *
   * Allocates only when the pool grows beyond its high-water mark ([factory] call + list growth);
   * steady-state frames reuse the pooled objects.
   */
  @Allocates(AllocationCost.Constant)
  open fun addNewElement(): T {
    val newSize = size + 1
    resize(newSize)
    return objectPool[newSize - 1]
  }

  /**
   * Grows the array to the given size, leaving the values undefined.
   *
   * Does *NOT* reset the values
   */
  @HotPath
  override fun resize(size: Int) {
    //Increase the size of the object pool if necessary
    while (objectPool.size < size) {
      objectPool.add(factory())
    }

    //If the size is correct, return immediately
    if (values.size == size) {
      return
    }

    //Shrink if necessary
    if (values.size > size) {
      while (values.size > size) {
        values.removeLast()
      }
      return
    }

    //We must increase the size

    //To avoid problems with sorting, recreate the list
    values.clear()

    //Increase if necessary
    while (values.size < size) {
      values.add(objectPool[values.size])
    }
  }

  /**
   * Returns the element at the given index.
   */
  @HotPath
  operator fun get(index: Int): T {
    return values[index]
  }

  inline fun fastForEach(callback: (value: T) -> Unit) {
    values.fastForEach(callback)
  }

  inline fun fastForEachFiltered(predicate: (T) -> Boolean, callback: (value: T) -> Unit) {
    values.fastForEachFiltered(predicate, callback)
  }

  inline fun fastForEachReversed(callback: (value: T) -> Unit) {
    values.fastForEachReversed(callback)
  }

  inline fun fastForEachWithIndex(callback: (index: Int, value: T) -> Unit) {
    values.fastForEachWithIndex(callback)
  }

  /**
   * Removes all elements the given predicate returns true for.
   *
   * Iterates backwards with index-based removal instead of delegating to the non-inline stdlib
   * `MutableIterable.removeAll` - keeps the predicate inlined (no lambda instance in hot paths).
   */
  inline fun removeAll(predicate: (T) -> Boolean) {
    for (index in values.size - 1 downTo 0) {
      if (predicate(values[index])) {
        values.removeAt(index)
      }
    }
  }

  /**
   * Sorts the list using the given comparator
   */
  @HotPath
  fun sortWith(comparator: Comparator<T>) {
    values.sortWith(comparator)
  }

  override fun toString(): String {
    return values.toString()
  }
}

