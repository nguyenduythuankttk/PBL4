package com.pbl4.food.v2.ui.app

import com.pbl4.food.v2.data.SessionStatus
import com.pbl4.food.v2.data.distanceM
import com.pbl4.food.v2.ui.qr.QrTarget
import com.pbl4.food.v2.ui.qr.parseQr
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Mã QR dán tại quán (HOP-DONG-API mục 4.1: `san://store/12?t=k3J9xP`) và khoảng cách 100 m. */
class QrCheckinTest {
    @Test
    fun storeCheckinQr() {
        assertEquals(QrTarget.StoreCheckin(12, "k3J9xP"), parseQr("san://store/12?t=k3J9xP"))
        assertEquals(QrTarget.StoreCheckin(7, "a_b-9"), parseQr("  san://store/7?t=a_b-9 "))
    }

    @Test
    fun badStoreCheckinQr() {
        assertNull(parseQr("san://store/12"))
        assertNull(parseQr("san://store/abc?t=x"))
        assertNull(parseQr("san://store/12?t=bad token"))
    }

    @Test
    fun oldFormatsStillWork() {
        assertEquals(QrTarget.Store(5), parseQr("pbl4://stores/5"))
    }

    @Test
    fun distance() {
        assertEquals(0, distanceM(16.0544, 108.2022, 16.0544, 108.2022))
        // 0,00031° vĩ độ ≈ 34–35 m (quán giả 12 trong FakeCheckinRepo)
        val d = distanceM(16.05471, 108.2022, 16.0544, 108.2022)
        assertTrue("d=$d", d in 33..36)
        assertTrue(distanceM(16.05471, 108.2022, 16.0712, 108.2195) > 100)
    }

    @Test
    fun sessionStatusFromApi() {
        assertEquals(SessionStatus.NotRecognized, SessionStatus.of("not_recognized"))
        assertEquals(SessionStatus.Confirmed, SessionStatus.of("confirmed"))
        assertEquals(SessionStatus.Idle, SessionStatus.of("???"))
    }
}
