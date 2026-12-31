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
package com.meistercharts.api.line

import com.meistercharts.algorithms.layers.AxisConfiguration
import com.meistercharts.algorithms.layers.HistoryEnumLayer.Companion.guessFillColor
import com.meistercharts.algorithms.layers.LayerPaintingContext
import com.meistercharts.algorithms.layers.axis.HudElementIndex
import com.meistercharts.algorithms.layers.axis.ValueAxisLayer
import com.meistercharts.algorithms.layers.debug.FramesPerSecondLayer
import com.meistercharts.algorithms.layers.debug.PaintPerformanceLayer
import com.meistercharts.algorithms.layers.visibleIf
import com.meistercharts.algorithms.painter.stripe.enums.RectangleEnumStripePainter
import com.meistercharts.annotations.DomainRelative
import com.meistercharts.annotations.Window
import com.meistercharts.annotations.WindowRelative
import com.meistercharts.api.MeisterChartsApiLegacy
import com.meistercharts.api.PointType
import com.meistercharts.api.StripeStyle
import com.meistercharts.api.TimeRange
import com.meistercharts.api.Zoom
import com.meistercharts.api.applyCrossWireStyle
import com.meistercharts.api.applyEnumAxisStyle
import com.meistercharts.api.applyThresholdStyles
import com.meistercharts.api.applyTimeAxisStyle
import com.meistercharts.api.applyTitleStyle
import com.meistercharts.api.applyValueAxisStyle
import com.meistercharts.api.toBoxStyles
import com.meistercharts.api.toColor
import com.meistercharts.api.toColors
import com.meistercharts.api.toFontDescriptorFragment
import com.meistercharts.api.toHistoryQueryDescriptorJs
import com.meistercharts.api.toJs
import com.meistercharts.api.toModel
import com.meistercharts.api.toNumberFormat
import com.meistercharts.canvas.RoundingStrategy
import com.meistercharts.canvas.TargetRefreshRate
import com.meistercharts.canvas.timerSupport
import com.meistercharts.canvas.translateOverTime
import com.meistercharts.charts.timeline.ConfigurationAssistant
import com.meistercharts.charts.timeline.TimeLineChartGestalt
import com.meistercharts.charts.timeline.TimeLineChartWithToolbarGestalt
import com.meistercharts.charts.timeline.setUpDemo
import com.meistercharts.color.ColorProvider
import com.meistercharts.design.Theme
import com.meistercharts.design.valueAt
import com.meistercharts.history.DecimalDataSeriesIndex
import com.meistercharts.history.DecimalDataSeriesIndexInt
import com.meistercharts.history.DecimalDataSeriesIndexProvider
import com.meistercharts.history.EnumDataSeriesIndex
import com.meistercharts.history.EnumDataSeriesIndexProvider
import com.meistercharts.history.HistoryEnum
import com.meistercharts.history.HistoryEnumOrdinal
import com.meistercharts.history.HistoryStorageCache
import com.meistercharts.history.HistoryStorageQueryMonitor
import com.meistercharts.history.InMemoryHistoryStorage
import com.meistercharts.history.SamplingPeriod
import com.meistercharts.history.fastForEach
import com.meistercharts.js.MeisterchartJS
import com.meistercharts.model.Vicinity
import com.meistercharts.style.withBorderColorIfNull
import com.meistercharts.style.withFillIfNull
import com.meistercharts.zoom.UpdateReason
import it.neckar.geometry.Coordinates
import it.neckar.geometry.Side
import it.neckar.logging.Logger
import it.neckar.open.dispose.disposeOn
import it.neckar.logging.LoggerFactory
import it.neckar.open.charting.api.sanitizing.sanitize
import it.neckar.open.collections.Cache
import it.neckar.open.collections.cache
import it.neckar.open.collections.fastForEachIndexed
import it.neckar.open.formatting.formatUtc
import it.neckar.open.kotlin.lang.asProvider
import it.neckar.open.provider.DoublesProvider1
import it.neckar.open.provider.MultiProvider
import it.neckar.open.provider.MultiProvider2
import it.neckar.open.unit.other.px
import it.neckar.open.unit.si.ms
import it.neckar.open.unit.si.s
import kotlin.math.max
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * A time related line chart
 */
@JsExport
class TimeLineChart internal constructor(
  internal val gestalt: TimeLineChartWithToolbarGestalt,
  meisterCharts: MeisterchartJS,
  internal val historyStorageQueryMonitor: HistoryStorageQueryMonitor<InMemoryHistoryStorage>,
) : MeisterChartsApiLegacy<TimeLineChartData, TimeLineChartStyle>(meisterCharts) {

  private val historyStorage: InMemoryHistoryStorage = historyStorageQueryMonitor.historyStorage

  init {
    gestalt.timeLineChartGestalt.applyEasyApiDefaults()
  }

  private val configurationAssistant: ConfigurationAssistant = ConfigurationAssistant.withSamplingPeriod(SamplingPeriod.EveryHundredMillis)

  /**
   * The window for the time range changed events.
   * Only one event is published for each window
   */
  private val visibleTimeRangeChangedEventWindow = 250.milliseconds

  /**
   * The last visible time range. Is used to compare if a notification bout the change is necessary
   */
  private var previousVisibleTimeRange: com.meistercharts.time.TimeRange = com.meistercharts.time.TimeRange(0.0, 0.0)

  /**
   * Notifies the observers about a time range change - if the time range has changed
   */
  private fun notifyVisibleTimeRangeChangedIfNecessary() {
    val currentVisibleTimeRange = meisterCharts.chartSupport.chartCalculator.visibleTimeRangeXinWindow(gestalt.timeLineChartGestalt.configuration.contentAreaTimeRange)
    if (currentVisibleTimeRange == previousVisibleTimeRange) {
      return
    }
    //Notify listeners whenever the visible x-axis range changes
    previousVisibleTimeRange = currentVisibleTimeRange
    dispatchCustomEvent("visible-time-range-changed", currentVisibleTimeRange.toJs())
  }

  /**
   * The history store cache that is used to add the values
   */
  private val historyStorageCache = HistoryStorageCache(historyStorage)

  init {
    //decrease number of repaints
    meisterCharts.chartSupport.translateOverTime.roundingStrategy = RoundingStrategy.round

    meisterCharts.chartSupport.targetRenderRate = TargetRefreshRate.veryFast60

    meisterCharts.chartSupport.rootChartState.windowTranslationProperty.consume {
      scheduleTimeRangeChangedNotification()
    }.disposeOn(meisterCharts.chartSupport)
    meisterCharts.chartSupport.rootChartState.windowSizeProperty.consume {
      scheduleTimeRangeChangedNotification()
    }.disposeOn(meisterCharts.chartSupport)
    meisterCharts.chartSupport.rootChartState.contentAreaSizeProperty.consume {
      scheduleTimeRangeChangedNotification()
    }.disposeOn(meisterCharts.chartSupport)
    meisterCharts.chartSupport.rootChartState.zoomProperty.consume {
      scheduleTimeRangeChangedNotification()
    }.disposeOn(meisterCharts.chartSupport)
    gestalt.timeLineChartGestalt.configuration.contentAreaTimeRangeProperty.consume {
      scheduleTimeRangeChangedNotification()
    }.disposeOn(meisterCharts.chartSupport)

    //If the history configuration changes we need to clear the history because
    //managing different configurations in a single history is not supported yet.
    gestalt.timeLineChartGestalt.configuration.historyConfigurationProperty.consume {
      clearHistory()
    }.disposeOn(meisterCharts.chartSupport)

    //Add refresh listener as debug
    meisterCharts.layerSupport.layers.addLayer(PaintPerformanceLayer().visibleIf {
      meisterCharts.layerSupport.recordPaintStatistics
    })
    meisterCharts.layerSupport.layers.addLayer(FramesPerSecondLayer().visibleIf {
      meisterCharts.layerSupport.recordPaintStatistics
    })

    //Apply the defaults for all axis styles
    gestalt.timeLineChartGestalt.configuration.valueAxisStyleConfiguration = { style: ValueAxisLayer.Configuration, dataSeriesIndex: DecimalDataSeriesIndex ->
      style.applyTimeLineChartStyle()
    }

    //Fire a custom event if a new history query has been executed
    historyStorageQueryMonitor.onQueryForNewDescriptor {
      logger.debug("history-query-update: ${it.start.formatUtc()} - ${it.end.formatUtc()} @ ${it.samplingPeriod}")
      dispatchCustomEvent("history-query-update", it.toHistoryQueryDescriptorJs())
    }
  }

  /**
   * Schedules a notification about a changed time range change
   */
  private fun scheduleTimeRangeChangedNotification() {
    meisterCharts.chartSupport.timerSupport.throttleLast(visibleTimeRangeChangedEventWindow, this) {
      notifyVisibleTimeRangeChangedIfNecessary()
    }
  }

  override fun setData(jsData: TimeLineChartData) {
    logger.debug("TimeLineChartGestalt.setData", jsData)

    jsData.historySettings?.let { jsHistorySettings ->
      jsHistorySettings.downSamplingMode?.sanitize()?.let {
        logger.debug("TimeLineChartGestalt.setData", "downSamplingMode: $it")

        when (it) {
          DownSamplingMode.Automatic -> {
            logger.debug("--> scheduleDownSampling")
            historyStorage.scheduleDownSampling()
          }

          DownSamplingMode.None -> {
            logger.debug("--> stopDownSampling")
            historyStorage.stopDownSampling()
          }
        }
      }

      jsHistorySettings.durationBetweenSamples?.sanitize()?.let { duration ->
        configurationAssistant.setDurationBetweenSamples(duration)
      }

      jsHistorySettings.minGapSizeFactor?.sanitize()?.let { factor ->
        configurationAssistant.setGapFactor(factor)
      }

      @s val guaranteedHistoryLength = jsHistorySettings.guaranteedHistoryLength.sanitize()

      configurationAssistant.applyToStorage(historyStorage, guaranteedHistoryLength.seconds)
      configurationAssistant.applyToGestalt(gestalt.timeLineChartGestalt)
    }

    jsData.play?.let {
      meisterCharts.chartSupport.translateOverTime.animated = it
    }

    markAsDirty()
  }

  override fun setStyle(jsStyle: TimeLineChartStyle) {
    gestalt.timeLineChartGestalt.applyStyle(jsStyle)

    jsStyle.showToolbar?.let {
      gestalt.configuration.showToolbar = it
    }

    jsStyle.showMouseWheelModifierHint?.let {
      gestalt.configuration.showMouseWheelModifierHint = it
    }

    jsStyle.visibleTimeRange?.toModel()?.let {
      @DomainRelative val startDateRelative = gestalt.timeLineChartGestalt.configuration.contentAreaTimeRange.time2relative(it.start)
      @DomainRelative val endDateRelative = gestalt.timeLineChartGestalt.configuration.contentAreaTimeRange.time2relative(it.end)
      meisterCharts.chartSupport.zoomAndTranslationSupport.fitX(startDateRelative, endDateRelative, reason = UpdateReason.ApiCall)
    }

    jsStyle.crossWirePosition?.let {
      gestalt.timeLineChartGestalt.configuration.crossWirePositionX = it
    }

    gestalt.timeLineChartGestalt.crossWireLayerDecimalValues.configuration.applyCrossWireStyle(jsStyle.crossWireStyle)
    gestalt.timeLineChartGestalt.crossWireLayerEnumValues.configuration.applyCrossWireStyle(jsStyle.crossWireStyle)

    markAsDirty()
  }

  private fun TimeLineChartGestalt.applyStyle(jsStyle: TimeLineChartStyle) {
    logger.debug("TimeLineChartGestalt.applyStyle", jsStyle)

    jsStyle.crossWireFont?.toFontDescriptorFragment()?.let {
      crossWireLayerDecimalValues.configuration.applyCrossWireFont(it)
      crossWireLayerEnumValues.configuration.applyCrossWireFont(it)
    }

    jsStyle.crossWireDecimalsFormat?.let {
      this.configuration.crossWireDecimalFormat = TimeLineChartConverter.toCrossWireFormat(it)
    }

    jsStyle.crossWireDecimalsLabelTextColor?.toColor()?.let {
      this.configuration.crossWireDecimalsLabelTextColors = MultiProvider.always(it)
    }

    jsStyle.crossWireDecimalsLabelBoxStyles?.let { jsBoxStyles ->
      toBoxStyles<DecimalDataSeriesIndex>(jsBoxStyles)?.let { this.configuration.crossWireDecimalsLabelBoxStyles = it }
      toColors<DecimalDataSeriesIndex>(jsBoxStyles)?.let { this.configuration.crossWireDecimalsLabelTextColors = it }
    }

    jsStyle.crossWireEnumsLabelBoxStyles?.let { jsBoxStyles ->
      val boxStyles = toBoxStyles<EnumDataSeriesIndex>(jsBoxStyles) ?: return@let

      this.configuration.crossWireEnumsLabelBoxStyles = MultiProvider2 { dataSeriesIndexAsInt, firstSetOrdinal, historyEnum ->
        val guessedFillColor = historyEnumLayer.guessFillColor(EnumDataSeriesIndex(dataSeriesIndexAsInt), firstSetOrdinal, historyEnum)
        val borderColor = Theme.borderColorConverter.resolve()(guessedFillColor)

        val original = boxStyles.valueAt(dataSeriesIndexAsInt, firstSetOrdinal, historyEnum)

        original
          .withFillIfNull(guessedFillColor.asProvider())
          .withBorderColorIfNull(borderColor.asProvider())
      }

      toColors<EnumDataSeriesIndex>(jsBoxStyles)?.let { this.configuration.crossWireEnumsLabelTextColors = it }
    }

    jsStyle.visibleLines?.let { jsVisibleLines ->
      if (jsVisibleLines.size == 1 && jsVisibleLines[0] == -1) { //check for magic "-1" value
        this.configuration.showAllDecimalSeries()
      } else {
        val map = jsVisibleLines.map { DecimalDataSeriesIndex(it) }
        this.configuration.requestedVisibleDecimalSeriesIndices = DecimalDataSeriesIndexProvider.forList(map.toList())
      }
    }

    jsStyle.visibleValueAxes?.let { jsVisibleValueAxes ->
      if (jsVisibleValueAxes.size == 1 && jsVisibleValueAxes[0] == -1) {
        //Special handling: "-1" results in all value axis visible
        val styleConfigurationsSize = jsStyle.decimalDataSeriesStyles?.size ?: 0
        this.configuration.requestedVisibleValueAxesIndices = DecimalDataSeriesIndexProvider.indices { max(styleConfigurationsSize, this.configuration.historyConfiguration.decimalDataSeriesCount.value) }
      } else {
        this.configuration.requestedVisibleValueAxesIndices = DecimalDataSeriesIndexProvider.forList(jsVisibleValueAxes.toList().map { DecimalDataSeriesIndex(it) })
      }
    }

    jsStyle.visibleEnumStripes?.let { jsVisibleEnumStripes ->
      if (jsVisibleEnumStripes.size == 1 && jsVisibleEnumStripes[0] == -1) { //check for magic "-1" value
        this.configuration.showAllEnumSeries()
      } else {
        val map = jsVisibleEnumStripes.map { EnumDataSeriesIndex(it) }
        this.configuration.requestVisibleEnumSeriesIndices = EnumDataSeriesIndexProvider.forList(map.toList())
      }
    }

    jsStyle.valueAxesBackground?.toColor()?.let {
      this.configuration.valueAxesBackground = it.asProvider()
    }

    jsStyle.valueAxesGap?.let {
      this.multiValueAxisLayer.configuration.valueAxesGap = it
    }

    //TODO think about applying jsStyle.valueAxesStyle if decimalDataSeriesStyles is not set
    jsStyle.decimalDataSeriesStyles?.fastForEachIndexed { index: @DecimalDataSeriesIndexInt Int, jsDecimalDataSeriesStyle ->
      //The value axis layer for this decimal data series
      val valueAxisLayer = this.getValueAxisLayer(DecimalDataSeriesIndex(index))
      val topTitleLayer = this.getValueAxisTopTitleLayer(DecimalDataSeriesIndex(index))

      //Call this method *before* applying the (more specific) properties from the jsDecimalDataSeriesStyle
      jsStyle.valueAxesStyle?.let { jsValueAxisStyle ->
        valueAxisLayer.configuration.applyValueAxisStyle(jsValueAxisStyle)
        topTitleLayer.configuration.applyTitleStyle(jsValueAxisStyle)
      }

      jsDecimalDataSeriesStyle.valueAxisTitle?.let { jsTitle ->
        valueAxisLayer.configuration.setTitle(jsTitle)
      }

      //Overwrites the default ticks format that might have been applied by applyValueAxisStyle
      jsDecimalDataSeriesStyle.ticksFormat?.toNumberFormat()?.let {
        valueAxisLayer.configuration.ticksFormat = it
      }
    }


    jsStyle.enumAxisStyle?.let { jsEnumAxisStyle ->
      enumCategoryAxisLayer.configuration.applyEnumAxisStyle(jsEnumAxisStyle)
    }

    jsStyle.timeAxisStyle?.let { jsTimeAxisStyle ->
      this.timeAxisLayer.configuration.applyTimeAxisStyle(jsTimeAxisStyle)

      //Apply the size of the axis at the gestalt, too.
      //This is necessary to update clipping etc.
      jsTimeAxisStyle.axisSize?.let {
        this.configuration.timeAxisSize = it
      }
    }

    jsStyle.decimalDataSeriesStyles?.let { jsDecimalDataSeriesStyles: Array<DecimalDataSeriesStyle> ->
      this.configuration.lineValueRanges = TimeLineChartConverter.toValueRangeProvider(jsDecimalDataSeriesStyles)

      this.configuration.thresholdValueProvider = object : DoublesProvider1<DecimalDataSeriesIndex> {
        override fun size(param1: DecimalDataSeriesIndex): @HudElementIndex Int {
          val jsDataSeriesStyle: DecimalDataSeriesStyle = jsDecimalDataSeriesStyles.getOrNull(param1.value) ?: return 0
          return jsDataSeriesStyle.thresholds?.size ?: 0
        }

        override fun valueAt(index: @HudElementIndex Int, param1: DecimalDataSeriesIndex): Double {
          val threshold = jsDecimalDataSeriesStyles.getOrNull(param1.value)
            ?.thresholds
            ?.getOrNull(index) ?: throw IllegalStateException("no threshold found for $index")
          return threshold.value
        }
      }

      this.configuration.thresholdLabelProvider = object : MultiProvider2<HudElementIndex, List<String>, DecimalDataSeriesIndex, LayerPaintingContext> {
        override fun valueAt(index: @HudElementIndex Int, param1: DecimalDataSeriesIndex, param2: LayerPaintingContext): List<String> {
          val jsDataSeriesStyle = jsDecimalDataSeriesStyles.getOrNull(param1.value)
          val threshold = jsDataSeriesStyle?.thresholds?.getOrNull(index)

          val label = threshold?.label ?: return listOf("Threshold $param1 / $index")

          return splitLinesCache.getOrStore(label) {
            label.split("\n")
          }
        }
      }

      //Apply the styles for each threshold on the layer directly
      jsDecimalDataSeriesStyles.fastForEachIndexed { index: @DecimalDataSeriesIndexInt Int, jsDecimalDataSeriesStyle ->
        val dataSeriesIndex = DecimalDataSeriesIndex(index)

        this.thresholdsSupport.applyThresholdStyles(jsDecimalDataSeriesStyle.thresholds, dataSeriesIndex)
      }
    }

    jsStyle.lineStyles?.let { jsLineStyles ->
      this.configuration.lineStyles = TimeLineChartConverter.toLineStyles(jsLineStyles)

      this.configuration.linePainters = TimeLineChartConverter.toLinePainters(jsLineStyles)
      this.configuration.pointPainters = TimeLineChartConverter.toPointPainters(jsLineStyles)
      this.configuration.minMaxAreaPainters = TimeLineChartConverter.toMinMaxAreaPainters(jsLineStyles)
      this.configuration.minMaxAreaColors = TimeLineChartConverter.toMinMaxAreaColors(jsLineStyles)


      val atLeastOneLineWithDots: Boolean = jsLineStyles.any { it.pointType?.sanitize() == PointType.Dot }

      if (atLeastOneLineWithDots) {
        val maxPointSize: @px Double? = jsLineStyles.mapNotNull { it.pointSize }.maxOrNull()
        configurationAssistant.useDots(dotDiameter = maxPointSize)
      } else {
        configurationAssistant.usePlainLine()
      }
    }

    jsStyle.enumDataSeriesStyles?.let { jsEnumDataSeriesStyles ->
      val enumBarPainters = jsEnumDataSeriesStyles.map { jsEnumDataSeriesStyle ->
        RectangleEnumStripePainter {

          jsEnumDataSeriesStyle.stripeStyles?.let { jsStripeStyles ->
            //TODO support other fill types, too

            val fillColors: List<ColorProvider> = jsStripeStyles.mapIndexed { index: Int, jsStripeStyle: StripeStyle? ->
              jsStripeStyle?.backgroundColor?.toColor()?.asProvider() ?: Theme.enumColors.valueAt(index)
            }

            fillProvider = { value: HistoryEnumOrdinal, _: HistoryEnum ->
              @Suppress("DEPRECATION")
              fillColors.getOrNull(value.value)?.invoke() ?: Theme.enumColors.resolve().valueAt(value.value)
            }
          }

          jsEnumDataSeriesStyle.aggregationMode?.let {
            aggregationMode = it.sanitize().toModel()
          }
        }
      }

      historyEnumLayer.configuration.stripePainters = MultiProvider.forListOr(enumBarPainters, RectangleEnumStripePainter())
    }

    jsStyle.enumStripeHeight?.let {
      historyEnumLayer.configuration.stripeHeight = it
    }

    jsStyle.enumsStripesDistance?.let {
      historyEnumLayer.configuration.stripesDistance = it
    }

    jsStyle.enumsBackgroundColor?.toColor()?.let {
      historyEnumLayer.configuration.background = it
    }


    //calculate the viewport top margin based on the visible axis
    var max = 0.0

    configuration.actualVisibleValueAxesIndices.fastForEach { decimalSeriesIndex ->
      val topForThisKey = valueAxisSupport.calculateContentViewportMarginTop(decimalSeriesIndex, chartSupport())
      max = max.coerceAtLeast(topForThisKey)
    }

    contentViewportMargin = contentViewportMargin.withTop(max)

    //Currently not supported for timeline chart
    //Apply the content viewport margin
    //jsStyle.contentViewportMargin?.let {
    //  contentViewportMargin = contentViewportMargin.withValues(it)
    //}


    configurationAssistant.applyToGestalt(gestalt.timeLineChartGestalt)
  }

  /**
   * Get the currently visible time range (in UTC)
   */
  @Suppress("unused")
  @JsName("getVisibleTimeRange")
  fun getVisibleTimeRange(): TimeRange {
    return with(meisterCharts.chartSupport) {
      chartCalculator.visibleTimeRangeXinWindow(gestalt.timeLineChartGestalt.configuration.contentAreaTimeRange).toJs()
    }
  }

  /**
   * Prepare the history to store the given data series
   */
  @Suppress("unused")
  @JsName("setDataSeries")
  fun setDataSeries(
    jsDecimalDataSeries: Array<DecimalDataSeries>,
    jsEnumDataSeries: Array<EnumDataSeries>,
  ) {
    gestalt.timeLineChartGestalt.configuration.historyConfiguration = TimeLineChartConverter.toHistoryConfiguration(jsDecimalDataSeries, jsEnumDataSeries)
  }

  /**
   * Adds a sample to the history stored by this chart
   */
  @Suppress("unused")
  @JsName("addSample")
  fun addSample(jsSample: Sample) {
    val historyConfiguration = gestalt.timeLineChartGestalt.configuration.historyConfiguration
    TimeLineChartConverter.toHistoryChunk(jsSample, historyConfiguration)?.let {
      historyStorageCache.scheduleForStore(it, historyStorage.naturalSamplingPeriod)
    }
  }

  /**
   * Adds samples to the history stored by this chart.
   * Uses the natural sampling period of the history storage.
   */
  @Suppress("unused")
  @JsName("addSamples")
  fun addSamples(jsSamples: Array<Sample>) {
    if (jsSamples.isEmpty()) {
      return
    }

    loggerSamples.debug("addSamples", jsSamples)

    val historyConfiguration = gestalt.timeLineChartGestalt.configuration.historyConfiguration
    TimeLineChartConverter.toHistoryChunk(jsSamples, historyConfiguration)?.let {
      historyStorageCache.scheduleForStore(it, historyStorage.naturalSamplingPeriod)
    }
  }

  /**
   * Adds samples to the history stored by this chart.
   *
   * Uses the given distance between samples to calculate the sampling period.
   */
  @Suppress("unused")
  @JsName("addSamplesDirectly")
  fun addSamplesDirectly(jsSamples: Array<Sample>, durationBetweenSamples: @ms Double) {
    if (jsSamples.isEmpty()) {
      return
    }

    loggerSamples.debug("addSamplesDirectly with durationBetweenSamples of $durationBetweenSamples", jsSamples)

    val samplingPeriod = SamplingPeriod.withMaxDistance(durationBetweenSamples)

    val historyConfiguration = gestalt.timeLineChartGestalt.configuration.historyConfiguration
    TimeLineChartConverter.toHistoryChunk(jsSamples, historyConfiguration)?.let {
      historyStorageCache.scheduleForStore(it, samplingPeriod)
    }
  }

  /**
   * Removes all samples added to the history
   */
  @Suppress("unused")
  fun clearHistory() {
    logger.debug("clearHistory called")
    historyStorageCache.clear()
    historyStorage.clear()

    //Forget about the know descriptors - will notify the client about the change
    historyStorageQueryMonitor.clearKnownDescriptors()

    //Clear the tile cache to force recreation of the tiles, which re-triggers [historyStorageQueryMonitor]
    gestalt.timeLineChartGestalt.tileProvider.clear()

    markAsDirty()
  }

  /**
   * Reset zoom and translation
   */
  @Suppress("unused")
  @JsName("resetView")
  fun resetView() {
    meisterCharts.chartSupport.zoomAndTranslationSupport.resetToDefaults(reason = UpdateReason.ApiCall)
  }

  /**
   * Returns the current zoom
   */
  @Suppress("unused")
  @JsName("getZoom")
  fun getZoom(): Zoom {
    meisterCharts.chartSupport.zoomAndTranslationSupport.chartState.zoom.let {
      return object : Zoom {
        override val scaleX: Double = it.scaleX
        override val scaleY: Double = it.scaleY
      }
    }
  }

  /**
   * Modifies the current Zoom.
   * @param zoom the new Zoom
   * @param zoomCenterX: a value in [0..1] that is the x-coordinate of the center of the zoom with 0 being the left edge of the window and 1 being the right edge of the window.
   * @param zoomCenterY: a value in [0..1] that is the y-coordinate of the center of the zoom with 0 being the top edge of the window and 1 being the bottom edge of the window.
   */
  @Suppress("unused")
  @JsName("modifyZoom")
  fun modifyZoom(zoom: Zoom?, zoomCenterX: @WindowRelative Double?, zoomCenterY: @WindowRelative Double?) {
    requireNotNull(zoom) { "no zoom provided" }
    zoom.toModel().let {
      with(meisterCharts.chartSupport) {
        @Window val centerX = chartCalculator.windowRelative2WindowX(zoomCenterX ?: 0.5)
        @Window val centerY = chartCalculator.windowRelative2WindowY(zoomCenterY ?: 0.5)
        zoomAndTranslationSupport.setZoom(it.scaleX, it.scaleY, Coordinates(centerX, centerY), reason = UpdateReason.ApiCall)
      }
    }
  }

  /**
   * Set up with nice data for a demo.
   */
  @Suppress("unused")
  fun setUpDemo() {
    gestalt.timeLineChartGestalt.setUpDemo(historyStorage).also {
      gestalt.timeLineChartGestalt.onDispose(it)
    }
  }

  companion object {
    internal val logger: Logger = LoggerFactory.getLogger("com.meistercharts.api.line.TimeLineChart")
    internal val loggerSamples: Logger = LoggerFactory.getLogger("com.meistercharts.api.line.TimeLineChart-Samples")
  }
}

/**
 * Applies the default style for the timeline chart style
 */
private fun ValueAxisLayer.Configuration.applyTimeLineChartStyle() {
  side = Side.Left
  tickOrientation = Vicinity.Outside
  paintRange = AxisConfiguration.PaintRange.Continuous
}

/**
 * Cache that can be used to optimize splitting of strings into lines
 */
private val splitLinesCache: Cache<String, List<String>> = cache("split lines", 100)
