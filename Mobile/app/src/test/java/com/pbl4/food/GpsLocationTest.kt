package com.pbl4.food

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GpsLocationTest {
    private val here = Place(16.06, 108.22, "123 Nguyễn Văn Linh")
    private val lat50m = 16.06045 // ~50 m về phía bắc
    private val lat150m = 16.06135 // ~150 m về phía bắc

    @Test
    fun manualPickThisSessionIsNeverOverwritten() {
        assertFalse(shouldUseGpsFix(here, currentFromGps = false, lat = lat150m, lng = 108.22, followGps = false))
    }

    @Test
    fun firstFixIsUsedWhenThereIsNoPlace() {
        assertTrue(shouldUseGpsFix(null, currentFromGps = false, lat = 16.06, lng = 108.22, followGps = true))
    }

    @Test
    fun placeChosenInAnEarlierSessionIsReplacedEvenWhenNearby() {
        assertTrue(shouldUseGpsFix(here, currentFromGps = false, lat = lat50m, lng = 108.22, followGps = true))
    }

    @Test
    fun smallGpsDriftIsIgnored() {
        assertFalse(shouldUseGpsFix(here, currentFromGps = true, lat = lat50m, lng = 108.22, followGps = true))
    }

    @Test
    fun movingFartherThan100mUpdatesThePlace() {
        assertTrue(shouldUseGpsFix(here, currentFromGps = true, lat = lat150m, lng = 108.22, followGps = true))
    }

    @Test
    fun missingAddressIsLookedUpAgain() {
        assertTrue(shouldUseGpsFix(here.copy(address = null), currentFromGps = true, lat = 16.06, lng = 108.22, followGps = true))
    }

    @Test
    fun thresholdIs100mInAnyDirection() {
        assertFalse(shouldUseGpsFix(here, currentFromGps = true, lat = 16.06085, lng = 108.22, followGps = true)) // ~94,5 m
        assertTrue(shouldUseGpsFix(here, currentFromGps = true, lat = 16.06095, lng = 108.22, followGps = true)) // ~105,6 m
        assertTrue(shouldUseGpsFix(here, currentFromGps = true, lat = 16.06, lng = 108.2214, followGps = true)) // ~149,6 m về phía đông
    }

    @Test
    fun oldLastKnownFixDoesNotReplaceTheSavedPlace() {
        assertFalse(shouldUseGpsFix(here, currentFromGps = false, lat = lat150m, lng = 108.22, followGps = true, fixAgeMs = 11 * 60_000))
    }

    @Test
    fun oldFixIsStillBetterThanNoPlace() {
        assertTrue(shouldUseGpsFix(null, currentFromGps = false, lat = 16.06, lng = 108.22, followGps = true, fixAgeMs = 11 * 60_000))
    }

    @Test
    fun pointsWithin20mCountAsTheSameSpot() {
        assertTrue(samePoint(16.06, 108.22, 16.06017, 108.22)) // ~18,9 m
        assertFalse(samePoint(16.06, 108.22, 16.06019, 108.22)) // ~21,1 m
    }
}
