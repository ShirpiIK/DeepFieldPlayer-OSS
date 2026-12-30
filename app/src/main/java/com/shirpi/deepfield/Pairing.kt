package com.shirpi.deepfield

internal class Pairing {
    class Video(val url:String,val type:String?,val title:String,val position:Long,val created:Long)
    private var pending:Video?=null
    fun arm(video:Video) { pending=video }
    fun clear(video:Video) { if(pending===video) pending=null }
    fun match(title:String,now:Long):Video? {
        val v=pending ?: return null
        if(now-v.created !in 0L until 180000L) {clear(v);return null}
        return v.takeIf { title.isNotBlank() && title!="External video" && title.trim()==it.title.trim() }
    }
    fun take(video:Video,now:Long):Boolean {
        if(match(video.title,now)!==video) return false
        clear(video)
        return true
    }
}
