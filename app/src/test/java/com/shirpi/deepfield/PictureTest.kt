package com.shirpi.deepfield

import org.junit.Test
import org.junit.Assert.*

class PictureTest {
    @Test fun screenshotGeometry() {
        val pixels=IntArray(1536*689) { if(it%1536 in 83..1493 && it/1536 in 56..646) -1 else 0 }
        val bars=Picture.borders(1536,689,pixels)
        val (w,h)=Picture.bounds(1536,689,1536.0/689,8,1f,bars)
        assertTrue(w*(1-2*83.0/1536)>=1536)
        assertTrue(h*(1-2*56.0/689)>=689)
    }
    @Test fun standardModes() {
        for((w,h) in listOf(1536 to 689,689 to 1536,1920 to 1080)) {
            for(r in listOf(2.39,16.0/9,4.0/3)) {
                val (x,y)=Picture.bounds(w,h,r,1,1f,Border())
                assertTrue(x>=w && y>=h)
                assertEquals(w to h,Picture.bounds(w,h,r,2,1f,Border()))
                val fit=Picture.bounds(w,h,r,0,1f,Border())
                assertTrue(fit.first<=w && fit.second<=h)
            }
        }
    }
    @Test fun darkFrame() {
        assertEquals(Border(),Picture.borders(320,180,IntArray(320*180)))
    }
}
