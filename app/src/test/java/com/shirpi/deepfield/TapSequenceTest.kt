package com.shirpi.deepfield

import org.junit.Assert.*
import org.junit.Test

class TapSequenceTest {
    @Test fun singleShowsControlsOnlyAfterTimeout() {
        val taps=TapSequence()
        assertNull(taps.add(false))
        assertEquals(TapAction.SINGLE,taps.finish())
        assertNull(taps.finish())
    }
    @Test fun doubleTogglesOnlyAfterTimeout() {
        val taps=TapSequence()
        assertNull(taps.add(true))
        assertNull(taps.add(true))
        assertEquals(TapAction.TOGGLE,taps.finish())
        assertNull(taps.finish())
        // Double tap across the center also toggles play/pause.
        assertNull(taps.add(false))
        assertNull(taps.add(true))
        assertEquals(TapAction.TOGGLE,taps.finish())
    }
    @Test fun tripleRightSeeksWithoutToggling() {
        val taps=TapSequence()
        assertNull(taps.add(true))
        assertNull(taps.add(true))
        assertEquals(TapAction.FORWARD,taps.add(true))
        assertNull(taps.finish())
    }
    @Test fun tripleLeftSeeksWithoutToggling() {
        val taps=TapSequence()
        assertNull(taps.add(false))
        assertNull(taps.add(false))
        assertEquals(TapAction.BACK,taps.add(false))
        assertNull(taps.finish())
    }
    @Test fun mixedTripleAndCancelledTapDoNotChangePlayback() {
        val taps=TapSequence()
        taps.add(false);taps.add(true)
        assertEquals(TapAction.IGNORE,taps.add(false))
        assertNull(taps.finish())
        taps.add(true);taps.add(true);taps.cancel()
        assertNull(taps.finish())
        taps.add(false)
        assertEquals(TapAction.SINGLE,taps.finish())
    }
    @Test fun intervalAcceptsSupportedChoicesDefaultsToTen() {
        for(seconds in listOf(5,10,15,20,30)) assertEquals(seconds,SeekInterval.normalize(seconds))
        assertEquals(10,SeekInterval.normalize(0))
        assertEquals(10,SeekInterval.normalize(100))
    }
}
