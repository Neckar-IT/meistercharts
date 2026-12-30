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
package com.meistercharts.font

import assertk.*
import assertk.assertions.*
import org.junit.jupiter.api.Test

/**
 */
class FontDescriptorTest {
  @Test
  fun testGenericFamily() {
    assertThat(FontDescriptor.Default.genericFamily).isEqualTo(GenericFontFamily.SansSerif)
    assertThat(FontDescriptor.Default.combineWith(FontDescriptorFragment(genericFamily = GenericFontFamily.Math)).genericFamily).isEqualTo(GenericFontFamily.Math)
  }

  @Test
  internal fun testEquals() {
    assertThat(FontDescriptor.Default).isEqualTo(FontDescriptor.Default)
    assertThat(FontDescriptor.L).isEqualTo(FontDescriptor.L)
    assertThat(FontDescriptor.L).isNotEqualTo(FontDescriptor.Default)
    assertThat(FontDescriptor.Default).isNotEqualTo(FontDescriptor.L)
  }

  @Test
  fun testCombine() {
    assertThat(FontDescriptor.Default.combineWith(FontDescriptor.L)).isEqualTo(FontDescriptor.L)
    assertThat(FontDescriptor.L.combineWith(FontDescriptor.L)).isEqualTo(FontDescriptor.L)
    assertThat(FontDescriptor.L.combineWith(FontDescriptor.Default)).isEqualTo(FontDescriptor.Default)
  }


  @Test
  fun testFontDescriptorFamilyHtmlString() {
    assertThat(
      FontDescriptor(
        families = listOf(FontFamily.Oswald),
      ).toHtmlFontString()
    ).isEqualTo(""""Oswald",sans-serif""")

    assertThat(
      FontDescriptor(
        families = listOf(),
      ).toHtmlFontString()
    ).isEqualTo("""sans-serif""")

    assertThat(
      FontDescriptor(
        families = null,
      ).toHtmlFontString()
    ).isEqualTo("""sans-serif""")

    assertThat(
      FontDescriptor(
        families = listOf(FontFamily.Oswald, FontFamily.Arial, FontFamily.TimesNewRoman),
      ).toHtmlFontString()
    ).isEqualTo(""""Oswald","Arial","Times New Roman",sans-serif""")
  }

  @Test
  fun testMultipleFontDescriptorFamiliesHtmlString() {
    val descriptor = FontDescriptor(
      families = listOf(FontFamily.Oswald, FontFamily.TimesNewRoman, FontFamily.OpenSans),
      genericFamily = GenericFontFamily.SystemUi
    )
    assertThat(descriptor.toHtmlFontString()).isEqualTo(""""Oswald","Times New Roman","Open Sans",system-ui""")
  }

  @Test
  fun testFontDescriptorEmptyFamiliesHtmlString() {
    val descriptor = FontDescriptor(
      families = listOf(),
      genericFamily = GenericFontFamily.SystemUi
    )
    assertThat(descriptor.toHtmlFontString()).isEqualTo("""system-ui""")
  }

  @Test
  fun testFontDescriptorNullFamiliesHtmlString() {
    val descriptor = FontDescriptor(
      families = null,
      genericFamily = GenericFontFamily.SystemUi
    )
    assertThat(descriptor.toHtmlFontString()).isEqualTo("""system-ui""")
  }

  @Test
  fun testFontDescriptorEraseSoleSerif() {
    val descriptorFragment = FontDescriptor(
      families = listOf(FontFamily.TimesNewRoman),
      genericFamily = GenericFontFamily.SystemUi
    ).eraseSoleSerifFamily()

    val descriptorFragmentDiffSerif = FontDescriptor(
      families = listOf(FontFamily("serif")),
      genericFamily = GenericFontFamily.SystemUi
    ).eraseSoleSerifFamily()

    assertThat(descriptorFragment.families).isNull()
    assertThat(descriptorFragmentDiffSerif.families).isNull()
  }


  @Test
  internal fun testFragmentCombine() {
    FontDescriptor.Default.combineWith(FontDescriptorFragment(size = FontSize(17.0))).also {
      assertThat(it.size.size).isEqualTo(17.0)
      assertThat(it.families).isEqualTo(FontDescriptor.Default.families)
    }
  }

  @Test
  fun `a fragment replaces only the values it states`() {
    val base = FontDescriptorFragment(FontFamily.Arial, FontSize.L, FontWeight.Bold, FontStyle.Italic, FontVariant.SmallCaps, GenericFontFamily.Serif)

    assertThat(base.combineWith(FontDescriptorFragment.empty)).isEqualTo(base)
    assertThat(base.combineWith(null)).isEqualTo(base)
    assertThat(FontDescriptorFragment.empty.combineWith(base)).isEqualTo(base)
    assertThat(base.combineWith(FontDescriptorFragment(size = FontSize.XL))).isEqualTo(base.withSize(FontSize.XL))
    assertThat(base.combineWith(FontDescriptorFragment(weight = FontWeight.Normal))).isEqualTo(base.withWeight(FontWeight.Normal))
  }

  @Test
  fun `a descriptor keeps every value a fragment leaves open`() {
    val base = FontDescriptor(listOf(FontFamily.Arial), FontSize.L, FontWeight.Bold, FontStyle.Italic, FontVariant.SmallCaps, GenericFontFamily.Serif)

    assertThat(base.combineWith(null)).isEqualTo(base)
    assertThat(base.combineWith(FontDescriptorFragment.empty)).isEqualTo(base)
    assertThat(base.combineWith(FontDescriptorFragment(FontFamily.Oswald))).isEqualTo(base.withFamily(FontFamily.Oswald))
    assertThat(base.combineWith(FontDescriptorFragment(style = FontStyle.Normal))).isEqualTo(base.withStyle(FontStyle.Normal))
    assertThat(base.combineWith(FontDescriptorFragment(variant = FontVariant.Normal))).isEqualTo(base.withVariant(FontVariant.Normal))
  }

  @Test
  fun `fragments that differ in one value are not equal`() {
    val base = FontDescriptorFragment(FontFamily.Arial, FontSize.L, FontWeight.Bold, FontStyle.Italic, FontVariant.SmallCaps, GenericFontFamily.Serif)

    assertThat(base).isNotEqualTo(base.withFamily(FontFamily.Oswald))
    assertThat(base).isNotEqualTo(base.withSize(FontSize.XL))
    assertThat(base).isNotEqualTo(base.withWeight(FontWeight.Normal))
    assertThat(base).isNotEqualTo(base.withStyle(FontStyle.Normal))
    assertThat(base).isNotEqualTo(base.withVariant(FontVariant.Normal))
    assertThat(base).isNotEqualTo(base.withGenericFamily(GenericFontFamily.Math))
  }

  @Test
  fun `a fragment is empty only without any value`() {
    assertThat(FontDescriptorFragment.empty.isEmpty()).isTrue()

    assertThat(FontDescriptorFragment(family = FontFamily.Arial).isEmpty()).isFalse()
    assertThat(FontDescriptorFragment(size = FontSize.L).isEmpty()).isFalse()
    assertThat(FontDescriptorFragment(weight = FontWeight.Bold).isEmpty()).isFalse()
    assertThat(FontDescriptorFragment(style = FontStyle.Italic).isEmpty()).isFalse()
    assertThat(FontDescriptorFragment(variant = FontVariant.SmallCaps).isEmpty()).isFalse()
    assertThat(FontDescriptorFragment(genericFamily = GenericFontFamily.Math).isEmpty()).isFalse()
  }

  @Test
  fun `only a single serif family is erased`() {
    val twoFamilies = FontDescriptorFragment.empty.withFamilies(listOf(FontFamily.TimesNewRoman, FontFamily.Arial))
    val sansSerif = FontDescriptorFragment.empty.withFamily(FontFamily.Arial)

    assertThat(twoFamilies.eraseSoleSerifFamily()).isEqualTo(twoFamilies)
    assertThat(sansSerif.eraseSoleSerifFamily()).isEqualTo(sansSerif)
  }
}
