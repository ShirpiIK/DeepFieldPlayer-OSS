package com.shirpi.deepfield

/** Video is scheduled against the audio clock. A negative offset holds the
 * picture back, so a voice that was late is heard earlier relative to it. */
internal class AudioSync {
    @Volatile var delayMs = 0
        set(value) { field = value.coerceIn(-3000,3000) }

    // Captions scheduled later need to see an earlier timeline position.
    fun subtitlePositionUs(raw:Long):Long {
        if(raw==Long.MIN_VALUE) return raw
        return raw - delayMs * 1000L
    }

    fun positionUs(raw:Long):Long {
        if(raw==Long.MIN_VALUE) return raw
        return (raw + delayMs * 1000L).coerceAtLeast(0L)
    }
}
