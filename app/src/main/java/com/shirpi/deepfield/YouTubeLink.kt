package com.shirpi.deepfield

import java.net.URI

internal data class YouTubeLink(val id:String,val start:Int) {
    val watchUrl get()="https://www.youtube.com/watch?v=$id"+if(start>0) "&t="+start+"s" else ""
    companion object {
        private val url=Regex("""https?://[^\s<>"']+""",RegexOption.IGNORE_CASE)
        private val valid=Regex("[a-zA-Z0-9_-]{11}")
        private val stamp=Regex("""(?:(\d{1,4})h)?(?:(\d{1,2})m)?(?:(\d{1,7})s?)?""")
        fun parse(text:String):YouTubeLink? {
            for(match in url.findAll(text.take(16384))) {
                val u=runCatching { URI(match.value.trimEnd('.',',',')',']','!',';')) }.getOrNull() ?: continue
                if(u.rawUserInfo!=null || u.port != -1) continue
                val parts=u.rawPath.trim('/').split('/')
                val params=u.rawQuery.orEmpty().split('&').associate {it.substringBefore('=') to it.substringAfter('=',"")}
                val id=when(u.host?.lowercase()) {
                    "youtu.be" -> parts.singleOrNull()
                    "youtube.com","www.youtube.com","m.youtube.com","music.youtube.com" -> when {
                        parts==listOf("watch") -> params["v"]
                        parts.size==2 && parts[0] in listOf("live","shorts","embed") -> parts[1]
                        else -> null
                    }
                    else -> null
                } ?: continue
                if(!valid.matches(id)) continue
                val t=params["t"] ?: params["start"] ?: u.rawFragment.orEmpty().removePrefix("t=")
                val values=stamp.matchEntire(t)?.groupValues
                fun field(i:Int)=values?.get(i)?.toIntOrNull() ?: 0
                return YouTubeLink(id,field(1)*3600+field(2)*60+field(3))
            }
            return null
        }
    }
}
