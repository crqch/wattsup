package com.wattsup.app.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetGeometryTest {

    @Test
    fun sanitizeUsesDefaultsForMissingOrInvalidDimensions() {
        assertEquals(WidgetSize(250f, 110f), WidgetGeometry.sanitize(null, null))
        assertEquals(WidgetSize(250f, 110f), WidgetGeometry.sanitize(0f, -4f))
        assertEquals(WidgetSize(250f, 110f), WidgetGeometry.sanitize(Float.NaN, Float.POSITIVE_INFINITY))
        assertEquals(WidgetSize(104f, 88f), WidgetGeometry.sanitize(10f, 10f))
        assertEquals(WidgetSize(720f, 720f), WidgetGeometry.sanitize(2000f, 2000f))
    }

    @Test
    fun layoutModesMatchTypicalWidgetResizes() {
        assertEquals(
            WidgetLayoutMode.WIDE,
            WidgetGeometry.modeFor(WidgetGeometry.sanitize(250f, 110f)),
        )
        assertEquals(
            WidgetLayoutMode.STACKED,
            WidgetGeometry.modeFor(WidgetGeometry.sanitize(250f, 180f)),
        )
        assertEquals(
            WidgetLayoutMode.COMPACT,
            WidgetGeometry.modeFor(WidgetGeometry.sanitize(110f, 110f)),
        )
    }

    @Test
    fun gridFitsInsideBoundsAndIsCentered() {
        val left = 10f
        val top = 20f
        val right = 210f
        val bottom = 130f
        val grid = GridGeometry.fit(left, top, right, bottom, columns = 15, rows = 7)

        assertTrue(grid.cellSize > 0f)
        assertTrue(grid.gap > 0f)
        assertTrue(grid.originX >= left - 0.001f)
        assertTrue(grid.originY >= top - 0.001f)
        assertTrue(grid.originX + grid.gridWidth <= right + 0.001f)
        assertTrue(grid.originY + grid.gridHeight <= bottom + 0.001f)

        assertEquals(grid.cellSize * 15 + grid.gap * 14, grid.gridWidth, 0.001f)
        assertEquals(grid.cellSize * 7 + grid.gap * 6, grid.gridHeight, 0.001f)
        assertEquals(left + (right - left - grid.gridWidth) / 2f, grid.originX, 0.001f)
        assertEquals(top + (bottom - top - grid.gridHeight) / 2f, grid.originY, 0.001f)
    }

    @Test
    fun gridConstrainedByHeightStaysSquareAndCenteredHorizontally() {
        val grid = GridGeometry.fit(0f, 0f, 300f, 40f, columns = 15, rows = 7)
        assertTrue(grid.cellSize > 0f)
        assertEquals(40f, grid.gridHeight, 0.01f)
        assertTrue(grid.gridWidth < 300f)
        assertEquals((300f - grid.gridWidth) / 2f, grid.originX, 0.01f)
        assertEquals(0f, grid.originY, 0.01f)
    }

    @Test
    fun gridReturnsEmptyMetricsForInvalidInput() {
        val grid = GridGeometry.fit(10f, 20f, 100f, 80f, columns = 0, rows = 7)
        assertEquals(0f, grid.cellSize, 0f)
        assertEquals(0f, grid.gridWidth, 0f)
        assertEquals(0f, grid.gridHeight, 0f)
        assertEquals(10f, grid.originX, 0f)
        assertEquals(20f, grid.originY, 0f)
    }
}
