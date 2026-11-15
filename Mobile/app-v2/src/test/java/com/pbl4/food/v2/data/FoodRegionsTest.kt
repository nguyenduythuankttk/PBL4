package com.pbl4.food.v2.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Bảng phân miền phải phủ đúng 30 mã món của model (CLAUDE.md mục A.11), mỗi món đúng 1 miền. */
class FoodRegionsTest {
    private val modelLabels = (
        "banh_beo banh_bot_loc banh_can banh_canh banh_chung banh_cuon banh_duc banh_gio banh_khot banh_mi banh_pia " +
            "banh_tet banh_trang_nuong banh_xeo bun_bo_hue bun_dau_mam_tom bun_mam bun_rieu bun_thit_nuong ca_kho_to " +
            "canh_chua cao_lau chao_long com_tam goi_cuon hu_tieu mi_quang nem_chua pho xoi_xeo"
        ).split(" ").toSet()

    @Test
    fun coversExactlyThe30ModelLabels() {
        val all = FoodRegions.byRegion.values.flatten()
        assertEquals(30, all.size)
        assertEquals("mỗi món chỉ 1 miền", all.size, all.toSet().size)
        assertEquals(modelLabels, all.toSet())
        assertEquals(30, FoodRegions.total)
    }

    @Test
    fun approvedCounts() {
        assertEquals(9, FoodRegions.byRegion.getValue(FoodRegion.North).size)
        assertEquals(10, FoodRegions.byRegion.getValue(FoodRegion.Central).size)
        assertEquals(11, FoodRegions.byRegion.getValue(FoodRegion.South).size)
        assertEquals(FoodRegion.Central, FoodRegions.regionOf("banh_xeo"))
        assertNull(FoodRegions.regionOf("pizza"))
    }
}
