package com.shirpi.deepfield

import org.junit.Assert.*
import org.junit.Test

class ExternalVideoTest {
    @Test fun newPipeStreams() {
        for(type in listOf("video/mp4","video/webm","video/*","application/x-mpegURL",
            "application/dash+xml","application/vnd.ms-sstr+xml")) {
            assertTrue(ExternalVideo.accepts("https","example.org",type))
        }
        assertEquals("application/x-mpegURL", ExternalVideo.format("application/vnd.apple.mpegurl"))
    }

    @Test fun sharedFileAndUnsupportedInputs() {
        assertTrue(ExternalVideo.accepts("content","media","video/mp4"))
        assertFalse(ExternalVideo.accepts("file","media","video/mp4"))
        assertFalse(ExternalVideo.accepts("https","example.org","text/html"))
        assertFalse(ExternalVideo.accepts("https","example.org",null))
        assertFalse(ExternalVideo.accepts("https","","video/mp4"))
        assertFalse(ExternalVideo.accepts("content","media","application/dash+xml"))
    }
}
