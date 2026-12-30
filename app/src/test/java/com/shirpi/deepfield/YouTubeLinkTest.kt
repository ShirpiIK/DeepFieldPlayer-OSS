package com.shirpi.deepfield

import org.junit.Test
import org.junit.Assert.*

class YouTubeLinkTest {
    private val id="AbC_123-456"
    @Test fun sharedText() {
        assertEquals(YouTubeLink(id,83),YouTubeLink.parse("Tamil song\nhttps://youtu.be/$id?si=test&t=1m23s"))
        assertEquals(YouTubeLink(id,25),YouTubeLink.parse("https://m.youtube.com/watch?list=a&v=$id&t=25"))
        for(p in listOf("shorts","live","embed"))
            assertEquals(id,YouTubeLink.parse("https://www.youtube.com/$p/$id")?.id)
        assertEquals("https://www.youtube.com/watch?v=$id",YouTubeLink.parse("https://music.youtube.com/watch?v=$id&si=x")?.watchUrl)
    }
    @Test fun rejectUntrustedInput() {
        for(s in listOf("nothing","https://youtube.com.example.org/watch?v=$id",
            "https://example.org@youtu.be/$id","https://youtu.be/bad","https://youtu.be/${id}q",
            "https://youtube.com/playlist?list=$id","javascript:alert(1)"))
            assertNull(YouTubeLink.parse(s))
    }
}
