package za.co.stratatrace.mobile.domain.analysis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import za.co.stratatrace.mobile.domain.model.TrendPoint

class TrendSeriesTest {

    @Test
    fun emptyInput_returnsEmptySeries() {
        val series = TrendSeries.from(emptyList())

        assertTrue(series.points.isEmpty())
        assertNull(series.minimumWidthMm)
        assertNull(series.maximumWidthMm)
        assertFalse(series.hasReadableTrend)
    }

    @Test
    fun invalidWidths_areExcluded() {
        val series =
            TrendSeries.from(
                listOf(
                    TrendPoint("Invalid", Double.NaN),
                    TrendPoint("Negative", -1.0),
                    TrendPoint("Valid", 1.2)
                )
            )

        assertEquals(1, series.points.size)
        assertEquals("Valid", series.points.single().label)
        assertFalse(series.hasReadableTrend)
    }

    @Test
    fun singlePoint_isCentred() {
        val series =
            TrendSeries.from(
                listOf(TrendPoint("13 Aug 2026", 3.4))
            )

        assertEquals(0.5f, series.points.single().xFraction)
        assertEquals(0.5f, series.points.single().yFraction)
    }

    @Test
    fun flatSeries_isCentredVertically() {
        val series =
            TrendSeries.from(
                listOf(
                    TrendPoint("May", 2.0),
                    TrendPoint("Jun", 2.0),
                    TrendPoint("Jul", 2.0)
                )
            )

        assertTrue(series.isFlat)
        assertTrue(series.hasReadableTrend)
        assertTrue(series.points.all { it.yFraction == 0.5f })
        assertEquals(0.0f, series.points.first().xFraction)
        assertEquals(1.0f, series.points.last().xFraction)
    }

    @Test
    fun increasingSeries_normalizesAcrossFullPlotRange() {
        val series =
            TrendSeries.from(
                listOf(
                    TrendPoint("May", 2.0),
                    TrendPoint("Jun", 2.5),
                    TrendPoint("Jul", 3.0)
                )
            )

        assertEquals(2.0, series.minimumWidthMm ?: 0.0, 0.0)
        assertEquals(3.0, series.maximumWidthMm ?: 0.0, 0.0)
        assertEquals(0.0f, series.points.first().yFraction)
        assertEquals(0.5f, series.points[1].yFraction)
        assertEquals(1.0f, series.points.last().yFraction)
    }

    @Test
    fun decreasingSeries_preservesChronologyAndInvertsVerticalPositions() {
        val series =
            TrendSeries.from(
                listOf(
                    TrendPoint("01 Aug 2026", 3.0),
                    TrendPoint("11 Aug 2026", 2.5),
                    TrendPoint("21 Aug 2026", 2.0)
                )
            )

        assertEquals(
            listOf("01 Aug 2026", "11 Aug 2026", "21 Aug 2026"),
            series.points.map { it.label }
        )
        assertEquals(1.0f, series.points.first().yFraction)
        assertEquals(0.5f, series.points[1].yFraction)
        assertEquals(0.0f, series.points.last().yFraction)
    }

    @Test
    fun invalidPoints_doNotCreateGapsInHorizontalSpacing() {
        val series =
            TrendSeries.from(
                listOf(
                    TrendPoint("May", 1.0),
                    TrendPoint("Invalid", Double.POSITIVE_INFINITY),
                    TrendPoint("Jul", 2.0)
                )
            )

        assertEquals(2, series.points.size)
        assertEquals(0.0f, series.points.first().xFraction)
        assertEquals(1.0f, series.points.last().xFraction)
        assertTrue(series.hasReadableTrend)
    }

    @Test
    fun fourPoints_areEvenlyDistributedAcrossHorizontalRange() {
        val series =
            TrendSeries.from(
                listOf(
                    TrendPoint("May", 1.0),
                    TrendPoint("Jun", 1.5),
                    TrendPoint("Jul", 2.0),
                    TrendPoint("Aug", 2.5)
                )
            )

        assertEquals(0.0f, series.points[0].xFraction, 0.0001f)
        assertEquals(1f / 3f, series.points[1].xFraction, 0.0001f)
        assertEquals(2f / 3f, series.points[2].xFraction, 0.0001f)
        assertEquals(1.0f, series.points[3].xFraction, 0.0001f)
    }

    @Test
    fun zeroWidthMeasurements_areValidFlatRenderingData() {
        val series =
            TrendSeries.from(
                listOf(
                    TrendPoint("May", 0.0),
                    TrendPoint("Jun", 0.0)
                )
            )

        assertTrue(series.isFlat)
        assertTrue(series.hasReadableTrend)
        assertEquals(0.0, series.minimumWidthMm ?: -1.0, 0.0)
        assertTrue(series.points.all { it.yFraction == 0.5f })
    }
}
