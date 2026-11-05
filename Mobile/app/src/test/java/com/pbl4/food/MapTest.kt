package com.pbl4.food

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MapTest {
    @Test
    fun nearbyPointsRoundIntoTheSameGridCell() {
        val a = toGridCell(21.02851, 105.80481)
        val b = toGridCell(21.02858, 105.80476) // lệch vài mét trong cùng ô ~150 m
        val far = toGridCell(21.03100, 105.80481) // cách ~275 m về phía bắc
        assertEquals(a, b)
        assertFalse(a == far)
        assertEquals(21.0285, a.centerLat(), 0.0008)
        assertEquals(105.8048, a.centerLng(), 0.0008)
    }

    @Test
    fun filterCellsInBoundsKeepsVisibleAndMarginCellsOnly() {
        val inside = toGridCell(16.0600, 108.2200)
        val nearEdge = toGridCell(16.0710, 108.2200) // nằm trong biên nới 2 ô (0.003°)
        val outside = toGridCell(21.0285, 105.8048) // Hà Nội
        val visible = filterCellsInBounds(
            cells = listOf(inside, nearEdge, outside),
            minLat = 16.0500,
            maxLat = 16.0700,
            minLng = 108.2100,
            maxLng = 108.2300,
        )
        assertEquals(listOf(inside, nearEdge), visible)
    }

    @Test
    fun metersToPixelsConvertsAndSkipsSubPixelCircles() {
        assertEquals(60f, metersToPixels(120.0, metersPerPixel = 2.0), 0.001f)
        assertEquals(1f, metersToPixels(120.0, metersPerPixel = 120.0), 0.001f)
        // nhỏ hơn 1 px (zoom rất xa) thì trả 0f để bỏ qua
        assertEquals(0f, metersToPixels(120.0, metersPerPixel = 150.0), 0.0f)
        assertEquals(0f, metersToPixels(120.0, metersPerPixel = 0.0), 0.0f)
        assertEquals(0f, metersToPixels(120.0, metersPerPixel = Double.NaN), 0.0f)
    }

    @Test
    fun appendExploredCellDeduplicatesAndCapsAtLimit() {
        var cells = emptySet<GridCell>()
        val c1 = GridCell(100, 200)
        val c2 = GridCell(101, 200)
        val c3 = GridCell(102, 200)
        val c4 = GridCell(103, 200)
        cells = appendExploredCell(cells, c1, maxCells = 3)
        cells = appendExploredCell(cells, c2, maxCells = 3)
        cells = appendExploredCell(cells, c1, maxCells = 3) // đi lại ô c1 -> c1 thành mới nhất
        cells = appendExploredCell(cells, c3, maxCells = 3)
        assertEquals(setOf(c2, c1, c3), cells)
        cells = appendExploredCell(cells, c4, maxCells = 3) // vượt trần 3 -> bỏ c2 cũ nhất
        assertEquals(setOf(c1, c3, c4), cells)
    }

    @Test
    fun onlySelectedStoreShowsPopupAndIsDrawnOnTop() {
        val open = Store(1, "Mở", "ĐN", null, emptyList(), 16.0, 108.0, "07:00", "21:00", isOpen = true, rating = 4.5, ratingCount = 10)
        val fav = Store(2, "Yêu thích", "ĐN", null, emptyList(), 16.0, 108.0, "07:00", "21:00", isOpen = false, rating = 3.8, ratingCount = 5)
        val picked = Store(3, "Đang chọn", "ĐN", null, emptyList(), 16.0, 108.0, "07:00", "21:00", isOpen = false, rating = 2.0, ratingCount = 1)

        // Chưa chọn quán nào: chỉ có ghim, kể cả quán yêu thích
        assertTrue(placeStoreMarkers(listOf(open, fav, picked), favIds = setOf(2L), selectedId = null).none { it.showCard })

        // Chọn quán 3: chỉ quán đó hiện popup và vẽ trên cùng; ghim yêu thích vẽ trên ghim thường
        val placed = placeStoreMarkers(listOf(picked, fav, open), favIds = setOf(2L), selectedId = 3L)
        assertEquals(listOf(3L), placed.filter { it.showCard }.map { it.store.id })
        assertEquals(listOf(1L, 2L, 3L), placed.map { it.store.id })
        assertTrue(placed.single { it.store.id == 2L }.isFavorite)
    }
}
