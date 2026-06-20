package pl.gwsh.stockanalysis.presentation.screens.chart

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberBottom
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberStart
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberCandlestickCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoZoomState
import com.patrykandpatrick.vico.core.cartesian.Scroll
import com.patrykandpatrick.vico.core.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.core.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.CartesianLayerRangeProvider
import com.patrykandpatrick.vico.core.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.core.cartesian.data.candlestickSeries
import com.patrykandpatrick.vico.core.cartesian.data.lineSeries
import com.patrykandpatrick.vico.core.common.data.ExtraStore
import pl.gwsh.stockanalysis.domain.indicator.IndicatorResult
import pl.gwsh.stockanalysis.domain.model.Candle

/** Zakres Y dopasowany do danych — brak wymuszania 0 jako baseline. */
private val dataRangeProvider = object : CartesianLayerRangeProvider {
    override fun getMinX(minX: Double, maxX: Double, extraStore: ExtraStore) = minX
    override fun getMaxX(minX: Double, maxX: Double, extraStore: ExtraStore) = maxX
    override fun getMinY(minY: Double, maxY: Double, extraStore: ExtraStore) = minY
    override fun getMaxY(minY: Double, maxY: Double, extraStore: ExtraStore) = maxY
}

/**
 * Wykres Vico — swiece lub linia close, w zaleznosci od [type]. Opcjonalnie
 * nakladamy serie overlay (SMA, EMA — kazda jako linia o wlasnym kolorze).
 */
@Composable
fun VicoChart(
    candles: List<Candle>,
    type: ChartType,
    overlays: List<IndicatorResult.SingleLine> = emptyList(),
    modifier: Modifier = Modifier,
) {
    key(type, overlays.isNotEmpty()) {
        VicoChartInternal(candles = candles, type = type, overlays = overlays, modifier = modifier)
    }
}

@Composable
private fun VicoChartInternal(
    candles: List<Candle>,
    type: ChartType,
    overlays: List<IndicatorResult.SingleLine>,
    modifier: Modifier,
) {
    val hasOverlays = overlays.isNotEmpty()
    val modelProducer = remember { CartesianChartModelProducer() }

    // Formatter mapuje indeks X (Double) na datę świecy w formacie "MM-DD"
    val dateFormatter = remember(candles) {
        CartesianValueFormatter { _, value, _ ->
            candles.getOrNull(value.toInt())?.date
                ?.let { "%02d-%02d".format(it.monthValue, it.dayOfMonth) }
                ?: value.toInt().toString()
        }
    }

    LaunchedEffect(candles, type, overlays) {
        if (candles.isEmpty()) return@LaunchedEffect
        modelProducer.runTransaction {
            when (type) {
                ChartType.CANDLE -> candlestickSeries(
                    x = candles.indices.toList(),
                    opening = candles.map { it.open },
                    closing = candles.map { it.close },
                    low = candles.map { it.low },
                    high = candles.map { it.high },
                )
                ChartType.LINE -> lineSeries {
                    series(y = candles.map { it.close })
                }
            }
            if (hasOverlays) {
                lineSeries {
                    overlays.forEach { ov ->
                        val pairs = ov.values.withIndex()
                            .filter { (_, v) -> v != null }
                            .map { (i, v) -> i to v!! }
                        if (pairs.isNotEmpty()) {
                            series(x = pairs.map { it.first }, y = pairs.map { it.second })
                        }
                    }
                }
            }
        }
    }

    val candlestickLayer = rememberCandlestickCartesianLayer(rangeProvider = dataRangeProvider)
    val priceLineLayer = rememberLineCartesianLayer(rangeProvider = dataRangeProvider)
    val overlayLineLayer = rememberLineCartesianLayer(rangeProvider = dataRangeProvider)

    val bottomAxis = HorizontalAxis.rememberBottom(valueFormatter = dateFormatter)

    val chart = when (type) {
        ChartType.CANDLE -> if (hasOverlays) {
            rememberCartesianChart(
                candlestickLayer, overlayLineLayer,
                startAxis = VerticalAxis.rememberStart(),
                bottomAxis = bottomAxis,
            )
        } else {
            rememberCartesianChart(
                candlestickLayer,
                startAxis = VerticalAxis.rememberStart(),
                bottomAxis = bottomAxis,
            )
        }
        ChartType.LINE -> if (hasOverlays) {
            rememberCartesianChart(
                priceLineLayer, overlayLineLayer,
                startAxis = VerticalAxis.rememberStart(),
                bottomAxis = bottomAxis,
            )
        } else {
            rememberCartesianChart(
                priceLineLayer,
                startAxis = VerticalAxis.rememberStart(),
                bottomAxis = bottomAxis,
            )
        }
    }

    CartesianChartHost(
        chart = chart,
        modelProducer = modelProducer,
        modifier = modifier.fillMaxSize(),
        scrollState = rememberVicoScrollState(initialScroll = Scroll.Absolute.End),
        zoomState = rememberVicoZoomState(),
    )
}
