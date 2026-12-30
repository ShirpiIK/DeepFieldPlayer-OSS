package com.shirpi.deepfield

import java.net.URI

internal object StreamPolicy {
    // Only direct YouTube media endpoints, never arbitrary links or redirects.
    fun compatible(url:String):Boolean {
        val u=runCatching { URI(url) }.getOrNull() ?: return false
        val host=u.host?.lowercase() ?: return false
        return u.scheme=="https" && u.rawUserInfo==null && (u.port==-1 || u.port==443) &&
            (host=="googlevideo.com" || host.endsWith(".googlevideo.com")) &&
            u.rawPath=="/videoplayback"
    }
    fun retryable(code:Int)=code==400 || code==403 || code==405
    fun message(code:Int?)=when(code) {
        401,403 -> "The server refused this stream. Return to NewPipe and open a fresh link or try another quality."
        404,410 -> "This video link is unavailable. Open the video again in the source app."
        429 -> "Too many requests. Wait before trying again."
        416 -> "The requested position is unavailable. Try from the beginning."
        in 500..599 -> "The video server reported a problem. Try again later."
        else -> "Try again or choose a different stream in the source app."
    }
}
