package za.co.stratatrace.mobile.domain.analysis

import za.co.stratatrace.mobile.domain.model.TrendPoint

data class NormalizedTrendPoint(
    val label: String,
    val widthMm: Double,
    val xFraction: Float,
    val yFraction: Float
)

data class TrendSeries(
    val points: List<NormalizedTrendPoint>,
    val minimumWidthMm: Double?,
    val maximumWidthMm: Double?,
    val isFlat: Boolean
) {
    val hasReadableTrend: Boolean
        get() = points.size >= 2

    companion object {
        fun from(source: List<TrendPoint>): TrendSeries {
            val validPoints =
                source.filter {
                    it.widthMm.isFinite() && it.widthMm >= 0.0
                }

            if (validPoints.isEmpty()) {
                return TrendSeries(
                    points = emptyList(),
                    minimumWidthMm = null,
                    maximumWidthMm = null,
                    isFlat = false
                )
            }

            val minimum = validPoints.minOf { it.widthMm }
            val maximum = validPoints.maxOf { it.widthMm }
            val isFlat = maximum == minimum
            val range = (maximum - minimum).takeUnless { isFlat } ?: 1.0

            val normalized =
                validPoints.mapIndexed { index, point ->
                    NormalizedTrendPoint(
                        label = point.label,
                        widthMm = point.widthMm,
                        xFraction =
                            if (validPoints.size == 1) {
                                0.5f
                            } else {
                                index.toFloat() / validPoints.lastIndex
                            },
                        yFraction =
                            if (isFlat) {
                                0.5f
                            } else {
                                ((point.widthMm - minimum) / range).toFloat()
                            }
                    )
                }

            return TrendSeries(
                points = normalized,
                minimumWidthMm = minimum,
                maximumWidthMm = maximum,
                isFlat = isFlat
            )
        }
    }
}
