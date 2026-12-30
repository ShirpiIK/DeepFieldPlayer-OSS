package com.shirpi.deepfield

import org.junit.Assert.*
import org.junit.Test

class PairingTest {
    private val p=Pairing()
    private fun video(name:String)=Pairing.Video("https://example.org/v","video/mp4",name,12500,100)
    @Test fun matchingAndConsumption() {
        val v=video("தமிழ்")
        p.arm(v)
        assertNull(p.match("Other",500))
        assertSame(v,p.match("தமிழ்",600))
        assertTrue(p.take(v,700))
        assertFalse(p.take(v,800))
    }
    @Test fun expiryReplacementAndMissingTitle() {
        val first=video("A")
        p.arm(first)
        val next=video("B")
        p.arm(next)
        p.clear(first)
        assertSame(next,p.match("B",180099))
        assertFalse(p.take(next,180100))
        p.arm(video("External video"))
        assertNull(p.match("External video",150))
    }
}
