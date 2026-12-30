package com.shirpi.deepfield

import kotlin.math.*

internal data class Border(val x:Double=0.0,val y:Double=0.0)
internal object Picture {
    fun borders(w:Int,h:Int,pixels:IntArray):Border {
        val rows=IntArray(h)
        val cols=IntArray(w)
        var lit=0
        for(i in pixels.indices) {
            val c=pixels[i]
            if(maxOf(c and 255,(c ushr 8) and 255,(c ushr 16) and 255)>22) {
                rows[i/w]++;cols[i%w]++;lit++
            }
        }
        if(lit<w*h/8) return Border()
        fun edge(a:IntArray,n:Int):Double {
            val first=a.indexOfFirst {it>n/40}
            val last=a.indexOfLast {it>n/40}
            val bars=first+a.size-1-last
            if(first<0 || bars<2 || bars>a.size*.45) return 0.0
            return (max(first,a.size-1-last)+1.0).coerceAtMost(a.size*.23)/a.size
        }
        return Border(edge(cols,h),edge(rows,w))
    }
    fun bounds(w:Int,h:Int,aspect:Double,mode:Int,zoom:Float,crop:Border):Pair<Int,Int> {
        val ratio=when(mode){5->16.0/9;6->4.0/3;7->2.39;else->aspect}
        val wide=w/ratio
        val height=when(mode) {
            1->max(wide,h.toDouble())
            2,4->h.toDouble()
            3->wide
            8->max(wide/(1-2*crop.x),h/(1-2*crop.y))
            else->min(wide,h.toDouble())
        }
        val width=if(mode==2) w.toDouble() else height*ratio
        return max(1,(width*zoom).roundToInt()) to max(1,(height*zoom).roundToInt())
    }
}
