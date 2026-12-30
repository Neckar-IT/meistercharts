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
package com.meistercharts.algorithms.layers.text

import com.meistercharts.algorithms.layers.AbstractLayer
import com.meistercharts.algorithms.layers.LayerPaintingContext
import com.meistercharts.algorithms.layers.LayerType
import com.meistercharts.algorithms.layers.Layers
import com.meistercharts.canvas.CanvasRenderingContext
import com.meistercharts.canvas.ConfigurationDsl
import com.meistercharts.canvas.DebugFeature
import com.meistercharts.canvas.paintMark
import com.meistercharts.canvas.paintTextBox
import com.meistercharts.canvas.saved
import com.meistercharts.canvas.text.LineSpacing
import com.meistercharts.canvas.textService
import com.meistercharts.color.Color
import com.meistercharts.color.ColorProvider
import com.meistercharts.font.FontDescriptorFragment
import com.meistercharts.font.FontDescriptorFragmentProvider
import com.meistercharts.geometry.BasePointProvider
import com.meistercharts.geometry.DirectionBasedBasePointProvider
import com.meistercharts.model.Anchoring
import com.meistercharts.model.Insets
import com.meistercharts.style.BoxStyle
import it.neckar.geometry.Direction
import it.neckar.geometry.Direction.Center
import it.neckar.geometry.Distance
import it.neckar.geometry.HorizontalAlignment
import it.neckar.geometry.Rectangle
import it.neckar.geometry.Size
import it.neckar.open.annotations.HotPath
import it.neckar.open.annotations.HotPathAllocation
import it.neckar.open.i18n.TextKey
import it.neckar.open.i18n.TextService
import it.neckar.open.i18n.resolve
import it.neckar.open.kotlin.lang.asProvider
import it.neckar.open.unit.other.px


/**
 * Shows a text as layer in the center of the canvas
 */
class TextLayer(
  val configuration: Configuration,
  additionalConfiguration: Configuration.() -> Unit = {},
) : AbstractLayer() {

  constructor(
    lines: LinesProvider,
    additionalConfiguration: Configuration.() -> Unit = {},

    ) : this(Configuration(lines), additionalConfiguration)

  init {
    configuration.additionalConfiguration()
  }

  override var type: LayerType = LayerType.Content

  private val painter = TextPainter()

  @HotPath
  override fun paint(paintingContext: LayerPaintingContext) {
    val gc = paintingContext.gc
    @HotPathAllocation("Once per frame - combining the font fragment into a FontDescriptor allocates")
    gc.font(configuration.font())

    gc.saved {
      @HotPathAllocation("Once per frame - the bounding box and the anchor point allocate one object each")
      val anchorPoint = configuration.anchorPointProvider.calculateBasePoint(gc.boundingBox)
      gc.translate(anchorPoint.x, anchorPoint.y)
      if (DebugFeature.ShowBounds.enabled(paintingContext)) {
        gc.paintMark()
      }
      painter.paintText(
        gc,
        lines = configuration.linesProvider(paintingContext.chartSupport.textService, paintingContext.i18nConfiguration),
        textColor = configuration.textColor(),
        boxStyle = configuration.boxStyle,
        lineSpacing = configuration.lineSpacing,
        horizontalAlignment = configuration.horizontalAlignment,
        anchorDirection = configuration.anchorDirection,
        anchorGapHorizontal = configuration.anchorGapHorizontal,
        anchorGapVertical = configuration.anchorGapVertical,
      )

      //painter.paint(
      //  gc,
      //  lines = data.messageProvider(paintingContext.chartSupport.textService, paintingContext.chartSupport.i18nSupport.textLocale),
      //  textColor = style.textColor,
      //  boxStyle = style.boxStyle,
      //  lineSpacing = style.lineSpacing,
      //  horizontalAlignment = style.horizontalAlignment,
      //  anchorDirection = style.anchorDirection,
      //  anchorGap = style.anchorGap,
      //  insets = style.margin
      //)
    }
  }

  @ConfigurationDsl
  class Configuration(
    var linesProvider: LinesProvider,
  ) {
    /**
     * The color of the text
     */
    var textColor: ColorProvider = Color.black

    /**
     * The style for the box (background fill + border stroke)
     */
    var boxStyle: BoxStyle = BoxStyle.none

    /**
     * Describes the font.
     */
    var font: FontDescriptorFragmentProvider = FontDescriptorFragment(26.0).asProvider()

    /**
     * The line spacing
     */
    var lineSpacing: LineSpacing = LineSpacing.Single

    /**
     * The base point provider that is used to calculate the base point
     */
    var anchorPointProvider: BasePointProvider = DirectionBasedBasePointProvider(Center)

    fun topLeft(distance: Distance = Distance.of(20.0, 20.0)) {
      anchorDirection = Direction.TopLeft
      anchorPointProvider = DirectionBasedBasePointProvider(Direction.TopLeft, distance)
    }

    fun bottomLeft(distance: Distance = Distance.of(20.0, -20.0)) {
      anchorDirection = Direction.BottomLeft
      anchorPointProvider = DirectionBasedBasePointProvider(Direction.BottomLeft, distance)
    }

    /**
     * The anchor direction - describes where the text is painted relative to the base point
     */
    var anchorDirection: Direction = Center

    /**
     * The gap for
     */
    var anchorGapHorizontal: Double = 0.0
    var anchorGapVertical: Double = 0.0

    /**
     * The alignment of the text (within the box)
     * Only relevant for multi line text
     */
    var horizontalAlignment: HorizontalAlignment = HorizontalAlignment.Center

    /**
     * The distance between the box and the anchor point.
     * Not relevant when the anchor is [Center]
     */
    var margin: Insets = Insets.empty

  }

  companion object {
    /**
     * A text layer that prints a hello message
     */
    val helloMeisterChart: TextLayer = forText({ _, _ -> "Hello MeisterCharts" })

    fun forText(text: TextProvider, additionalConfiguration: Configuration.() -> Unit = {}): TextLayer {
      return TextLayer(text.asLinesProvider(), additionalConfiguration)
    }

    /**
     * Creates a new text layer that shows the lines
     */
    fun forLines(lines: LinesProvider, additionalConfiguration: Configuration.() -> Unit = {}): TextLayer {
      return TextLayer(lines, additionalConfiguration)
    }

    /**
     * Creates a new text layer that has no text
     */
    fun empty(additionalConfiguration: Configuration.() -> Unit = {}): TextLayer {
      return TextLayer(lines = { _, _ -> emptyList() }, additionalConfiguration)
    }
  }
}

/**
 * Adds a text layer with a text that is resolved
 */
@IgnorableReturnValue
fun Layers.addTextColored(textKey: TextKey, color: ColorProvider = Color.blueviolet): TextLayer {
  return addTextColored(listOf(textKey), color)
}

/**
 * Adds a text layer with texts that are resolved
 */
@IgnorableReturnValue
fun Layers.addTextColored(textKeys: List<TextKey>, color: ColorProvider = Color.blueviolet): TextLayer {
  return addText(textKeys, additionalConfiguration = { textColor = color })
}

/**
 * Adds a text layer with a text that is not resolved
 */
@IgnorableReturnValue
fun Layers.addTextUnresolvedColored(text: String, color: ColorProvider): TextLayer {
  return addTextUnresolvedColored(listOf(text), color)
}

/**
 * Adds a message layer with texts that are not resolved
 */
@IgnorableReturnValue
fun Layers.addTextUnresolvedColored(texts: List<String>, color: ColorProvider): TextLayer {
  return addTextUnresolved(texts, additionalConfiguration = { textColor = color })
}

/**
 * Adds a text layer with a text that is resolved
 */
@IgnorableReturnValue
fun Layers.addText(textKey: TextKey, additionalConfiguration: TextLayer.Configuration.() -> Unit): TextLayer {
  return addText(listOf(textKey), additionalConfiguration)
}

@IgnorableReturnValue
fun Layers.addText(text: String, additionalConfiguration: TextLayer.Configuration.() -> Unit): TextLayer {
  return addText(listOf(TextKey.simple(text)), additionalConfiguration)
}

/**
 * Adds a text layer with texts that are resolved
 */
@IgnorableReturnValue
fun Layers.addText(textKeys: List<TextKey>, additionalConfiguration: TextLayer.Configuration.() -> Unit): TextLayer {
  return addText(textKeys.asLinesProvider(), additionalConfiguration)
}

/**
 * Adds a message layer with a fixed string that is not resolved.
 */
@IgnorableReturnValue
fun Layers.addTextUnresolved(texts: String, additionalConfiguration: TextLayer.Configuration.() -> Unit = {}): TextLayer {
  return addTextUnresolved(listOf(texts), additionalConfiguration)
}

/**
 * Adds a message layer with fixed strings that are not resolved.
 */
@IgnorableReturnValue
fun Layers.addTextUnresolved(lines: List<String>, additionalConfiguration: TextLayer.Configuration.() -> Unit): TextLayer {
  return addText({ _, _ -> lines }, additionalConfiguration)
}


/**
 * Adds a message layer
 */
@IgnorableReturnValue
fun Layers.addText(
  linesProvider: LinesProvider,
  additionalConfiguration: TextLayer.Configuration.() -> Unit = {},
): TextLayer {
  return TextLayer(linesProvider, additionalConfiguration)
    .also {
      addLayer(it)
    }
}

/**
 * Adds a text layer containing multiple lines
 */
@IgnorableReturnValue
fun Layers.addTexts(
  linesProvider: LinesProvider,
): TextLayer {
  return TextLayer(linesProvider) { }
    .also {
      addLayer(it)
    }
}

/**
 * Adds a single line text layer
 */
@IgnorableReturnValue
fun Layers.addText(
  textprovider: TextProvider,
): TextLayer {
  return TextLayer.forText(textprovider) { }
    .also {
      addLayer(it)
    }
}

/**
 * Paints the text
 */
class TextPainter {
  @HotPath
  fun paintText(
    gc: CanvasRenderingContext,
    lines: List<String>,

    textColor: Color,
    boxStyle: BoxStyle,

    lineSpacing: LineSpacing,
    horizontalAlignment: HorizontalAlignment,

    anchoring: Anchoring,

    /**
     * The max string width
     */
    maxStringWidth: Double = Double.MAX_VALUE,
    /**
     * A callback that adjusts the size of the text-box
     */
    textBoxSizeAdjustment: ((textBox: @px Rectangle, gc: CanvasRenderingContext) -> Size)? = null,
  ) {
    gc.translate(anchoring.anchorX, anchoring.anchorY)
    gc.paintTextBox(
      lines,
      lineSpacing,
      horizontalAlignment,
      anchoring.anchorDirection,
      anchoring.gapHorizontal,
      anchoring.gapVertical,
      boxStyle,
      textColor,
      maxStringWidth,
      textBoxSizeAdjustment
    )
  }

  /**
   * Paints the message at 0/0
   */
  @HotPath
  fun paintText(
    gc: CanvasRenderingContext,
    lines: List<String>,

    textColor: Color,
    boxStyle: BoxStyle,

    lineSpacing: LineSpacing,
    horizontalAlignment: HorizontalAlignment,

    anchorDirection: Direction,
    anchorGapHorizontal: @px Double = 0.0,
    anchorGapVertical: @px Double = 0.0,

    /**
     * The max string width
     */
    maxStringWidth: Double = Double.MAX_VALUE,
    /**
     * A callback that adjusts the size of the text-box
     */
    textBoxSizeAdjustment: ((textBox: @px Rectangle, gc: CanvasRenderingContext) -> Size)? = null,
  ) {
    gc.paintTextBox(
      lines,
      lineSpacing,
      horizontalAlignment,
      anchorDirection,
      anchorGapHorizontal,
      anchorGapVertical,
      boxStyle,
      textColor,
      maxStringWidth,
      textBoxSizeAdjustment
    )
  }
}

/**
 * Returns the resolved text keys
 */
private fun List<TextKey>.asLinesProvider(): LinesProvider {
  return { textService: TextService, i18nSupport ->
    map {
      it.resolve(textService, i18nSupport)
    }
  }
}
