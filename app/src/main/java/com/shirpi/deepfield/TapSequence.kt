package com.shirpi.deepfield

/** A double tap is committed only after the third-tap window has expired. */
internal enum class TapAction { SINGLE, TOGGLE, BACK, FORWARD, IGNORE }

internal class TapSequence {
    private var count=0
    private var firstRight=false
    private var sameSide=true

    /** Returns immediately only on the third tap; otherwise the caller waits. */
    fun add(right:Boolean):TapAction? {
        if(count==0) {
            firstRight=right
            sameSide=true
        } else if(right!=firstRight) {
            sameSide=false
        }
        count++
        if(count<3) return null
        val action=if(!sameSide) TapAction.IGNORE else if(firstRight) TapAction.FORWARD else TapAction.BACK
        cancel()
        return action
    }

    fun finish():TapAction? {
        val action=when(count) {
            1 -> TapAction.SINGLE
            2 -> TapAction.TOGGLE
            else -> null
        }
        cancel()
        return action
    }

    fun cancel() {
        count=0
        sameSide=true
    }
}

internal object SeekInterval {
    val choices=listOf(5,10,15,20,30)
    fun normalize(seconds:Int)=if(seconds in choices) seconds else 10
}
