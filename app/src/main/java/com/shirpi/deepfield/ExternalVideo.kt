package com.shirpi.deepfield

internal object ExternalVideo {
    // Android intent resolution can be case-sensitive. Normalize after dispatch.
    fun format(type:String?):String? = when(val mime=type?.substringBefore(';')?.trim()?.lowercase()) {
        "application/x-mpegurl","application/vnd.apple.mpegurl","video/mpegurl",
        "video/x-mpegurl" -> "application/x-mpegURL"
        "application/dash+xml","application/vnd.ms-sstr+xml" -> mime
        else -> mime?.takeIf { it.startsWith("video/") && it.length>6 }
    }
    fun accepts(scheme:String?,host:String?,mime:String?) =
        !host.isNullOrBlank() && when(scheme) {
            "https" -> format(mime)!=null
            "content" -> format(mime)?.startsWith("video/")==true
            else -> false
        }
}
