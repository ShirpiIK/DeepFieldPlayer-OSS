package com.shirpi.deepfield

import org.junit.Assert.*
import org.junit.Test

class StreamPolicyTest {
    @Test fun restrictCompatibilityToPlayback() {
        assertTrue(StreamPolicy.compatible("https://r2.googlevideo.com/videoplayback?format=18"))
        for(url in listOf("https://notgooglevideo.com/videoplayback",
            "https://googlevideo.com.other.test/videoplayback",
            "https://googlevideo.com@other.test/videoplayback",
            "https://r2.googlevideo.com/other","http://googlevideo.com/videoplayback",
            "https://googlevideo.com:8443/videoplayback","content://video/1","bad url"))
            assertFalse(StreamPolicy.compatible(url))
    }
    @Test fun statusPolicy() {
        for(code in listOf(400,403,405)) assertTrue(StreamPolicy.retryable(code))
        for(code in listOf(401,404,410,416,429,500)) assertFalse(StreamPolicy.retryable(code))
        assertTrue(StreamPolicy.message(429).contains("Wait"))
    }
}
