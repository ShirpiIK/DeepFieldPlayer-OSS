package com.shirpi.deepfield

import org.junit.Assert.*
import org.junit.Test

class AudioSyncTest {
    @Test fun directionsAndReset() {
        val sync=AudioSync()
        assertEquals(1000000L,sync.positionUs(1000000L))
        sync.delayMs=-200
        assertEquals(800000L,sync.positionUs(1000000L))
        assertEquals(0L,sync.positionUs(1000L))
        sync.delayMs=150
        assertEquals(1150000L,sync.positionUs(1000000L))
        assertEquals(Long.MIN_VALUE,sync.positionUs(Long.MIN_VALUE))
        sync.delayMs=0
        assertEquals(1000000L,sync.positionUs(1000000L))
    }
    @Test fun limits() {
        val sync=AudioSync()
        sync.delayMs=4000
        assertEquals(3000,sync.delayMs)
        sync.delayMs=-4000
        assertEquals(-3000,sync.delayMs)
    }
}
