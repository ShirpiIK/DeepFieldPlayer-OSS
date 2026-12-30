package com.shirpi.deepfield
import org.junit.Test
import org.junit.Assert.*
class NetworkLinkTest {
    @Test fun routes() {
        assertEquals("application/x-mpegURL",NetworkLink.type("https://example.org/live.M3U8?q=1"))
        assertEquals("application/dash+xml",NetworkLink.type("https://example.org/video.mpd"))
        assertEquals("video/*",NetworkLink.type("https://example.org/movie.mp4"))
        for(s in listOf("file:///a","content://media/a","https://user@example.org/a","http://example.org","https://youtu.be/AbC_123-456","https://www.youtube.com/watch?v=AbC_123-456")) assertNull(NetworkLink.type(s))
    }
}
