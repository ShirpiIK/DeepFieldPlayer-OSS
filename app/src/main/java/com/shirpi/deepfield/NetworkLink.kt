package com.shirpi.deepfield

import java.net.URI

internal object NetworkLink {
    fun type(raw:String):String? {
        if(raw.length>16384) return null
        val u=runCatching { URI(raw) }.getOrNull() ?: return null
        if(u.scheme!="https" || u.host.isNullOrBlank() || u.rawUserInfo!=null) return null
        val host=u.host.lowercase().trimEnd('.')
        if(listOf("youtube.com","youtu.be","youtube-nocookie.com").any {host==it || host.endsWith(".$it")}) return null
        val path=u.path.lowercase()
        return when {
            path.endsWith(".m3u8")->"application/x-mpegURL"
            path.endsWith(".mpd")->"application/dash+xml"
            path.endsWith(".ism/manifest")->"application/vnd.ms-sstr+xml"
            else->"video/*"
        }
    }
}
