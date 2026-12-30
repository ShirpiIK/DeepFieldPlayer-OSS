package com.shirpi.deepfield

import org.junit.Assert.*
import org.junit.Test

class SubtitleSyncTest {
    @Test fun lateSubtitlesAdvanceAndEarlySubtitlesWait() {
        val sub=AudioSync()
        sub.delayMs=-200
        assertEquals(1000000L,sub.subtitlePositionUs(800000))
        sub.delayMs=200
        assertEquals(1000000L,sub.subtitlePositionUs(1200000))
        assertTrue(sub.subtitlePositionUs(0)<0)
        sub.delayMs=0
        assertEquals(800000L,sub.subtitlePositionUs(800000))
    }
    @Test fun independentOfAudioAndPreviousPosition() {
        val sub=AudioSync()
        val sound=AudioSync()
        sound.delayMs=-500
        sub.delayMs=5000
        assertEquals(3000,sub.delayMs)
        assertEquals(97000000L,sub.subtitlePositionUs(100000000))
        assertEquals(1000000L,sub.subtitlePositionUs(4000000))
        sub.delayMs=-5000
        assertEquals(7000000L,sub.subtitlePositionUs(4000000))
        assertEquals(-500,sound.delayMs)
        assertEquals(Long.MIN_VALUE,sub.subtitlePositionUs(Long.MIN_VALUE))
    }
}
