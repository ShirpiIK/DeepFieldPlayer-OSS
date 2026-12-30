package com.shirpi.deepfield

import android.app.Activity
import android.view.*
import android.graphics.drawable.GradientDrawable
import android.content.res.Configuration
import kotlin.math.*
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import android.content.Intent
import android.graphics.Color
import android.media.audiofx.AudioEffect
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.media3.common.*
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

@UnstableApi
class ExternalPlayerActivity : MainActivity()

@UnstableApi
class NetworkActivity : MainActivity()

@UnstableApi
open class MainActivity : Activity() {
    private val external get() = this is ExternalPlayerActivity || this is NetworkActivity
    private var pairedAudio:String?=null
    private fun youtube(text:String) {
        startActivity(Intent(this,YouTubeActivity::class.java).apply {
            action=Intent.ACTION_SEND
            type="text/plain"
            putExtra(Intent.EXTRA_TEXT,text)
        })
    }

    private fun networkDialog() {
        val form=col().apply {pad(20,8)}
        fun field(prompt:String)=EditText(this).apply {
            hint=prompt
            inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI
            setSingleLine()
            isSaveEnabled=false
            importantForAutofill=View.IMPORTANT_FOR_AUTOFILL_NO
            form.put(this)
        }
        val source=field("YouTube or direct HTTPS video URL")
        val sound=field("Optional direct HTTPS audio URL")
        val hint=label("Direct media uses DeepField Player. YouTube links open the embedded player without native sound controls.",14,dim).apply {maxLines=7;pad(4,12)}
        form.put(hint)
        val dialog=android.app.AlertDialog.Builder(this)
            .setTitle("Open network stream")
            .setView(ScrollView(this).apply {addView(form)})
            .setNegativeButton("Cancel",null).setPositiveButton("Play",null).show()
        dialog.getButton(-1).setOnClickListener {
            val raw=source.text.toString().trim()
            val extra=sound.text.toString().trim()
            val mime=NetworkLink.type(raw)
            val yt=if(mime==null) YouTubeLink.parse(raw) else null
            when {
                yt!=null && extra.isNotEmpty()->sound.error="Only direct media supports a separate soundtrack"
                yt!=null->{dialog.dismiss();youtube(yt.watchUrl)}
                mime==null->source.error="Enter a YouTube link or a direct HTTPS media address"
                extra.isNotEmpty() && NetworkLink.type(extra)==null->sound.error="Enter a direct HTTPS audio address"
                else->{
                    dialog.dismiss()
                    startActivity(Intent(this,NetworkActivity::class.java).apply {
                        action=Intent.ACTION_VIEW
                        setDataAndType(Uri.parse(raw),mime)
                        putExtra(Intent.EXTRA_TITLE,Uri.parse(raw).host)
                        if(extra.isNotEmpty()) putExtra("soundtrack",extra)
                    })
                }
            }
        }
    }
    private var streamType:String?=null
    private var streamTitle="External video"

    private companion object {
        var pairing=Pairing()
        val expiry=android.os.Handler(android.os.Looper.getMainLooper())
        val clearPair=Runnable { pairing=Pairing() }
    }
    private fun now()=android.os.SystemClock.elapsedRealtime()
    private fun pairButton(menu:LinearLayout) {
        val source=uri ?: return
        if(this !is ExternalPlayerActivity || source.scheme!="https" ||
            pairedAudio!=null || streamType?.startsWith("audio/")==true) return
        menu.put(btn("Pair NewPipe audio",red){
            if(streamTitle=="External video") {
                notice("No title supplied. Open the video directly from NewPipe.")
            } else {
                val at=player?.currentPosition?.coerceAtLeast(0) ?: 0L
                pairing.arm(Pairing.Video(source.toString(),streamType,streamTitle,at,now()))
                expiry.removeCallbacks(clearPair)
                expiry.postDelayed(clearPair,180000L)
                notice("Within 3 minutes, tap Background on the same video and choose DeepField Player.")
                leave()
            }
        },-1,dp(46),0f,4)
    }
    private fun receiveAudio(sound:Uri) {
        val candidate=pairing.match(streamTitle,now())
        fun audioOnly() {
            streamType="audio/*"
            watch(sound,C.TIME_UNSET)
        }
        if(candidate==null) {
            notice("Audio only. No matching pending video. Start with ••• → Pair NewPipe audio.")
            audioOnly()
            return
        }
        android.app.AlertDialog.Builder(this)
            .setTitle("Play video with this audio?")
            .setMessage(candidate.title+"\n\nCheck that both are from the same video. Resume at "+time(candidate.position)+"?")
            .setPositiveButton("Play together"){_,_->
                if(pairing.take(candidate,now())) {
                    expiry.removeCallbacks(clearPair)
                    pairedAudio=sound.toString()
                    streamType=candidate.type
                    watch(Uri.parse(candidate.url),candidate.position)
                } else { notice("Video pairing expired");finish() }
            }
            .setNeutralButton("Audio only"){_,_->pairing.clear(candidate);audioOnly()}
            .setNegativeButton("Cancel"){_,_->finish()}
            .setOnCancelListener {finish()}.show()
    }
    private fun openIncoming() {
        val u=intent.data
        val type=intent.type ?: u?.takeIf { it.scheme=="content" }?.let {
            runCatching { contentResolver.getType(it) }.getOrNull()
        }
        val isAudio=this is ExternalPlayerActivity && u?.scheme=="https" && !u.host.isNullOrBlank() && type?.startsWith("audio/",true)==true
        if(intent.action!=Intent.ACTION_VIEW || u==null || (!isAudio && !ExternalVideo.accepts(u.scheme,u.host,type))
            || u.userInfo!=null) {
            notice("Open a playable HTTPS video or a shared video file.")
            finish()
            return
        }
        if(this is NetworkActivity) pairedAudio=intent.getStringExtra("soundtrack")?.takeIf { NetworkLink.type(it)!=null }
        streamType=ExternalVideo.format(type)
        streamTitle=runCatching {
            (intent.getStringExtra(Intent.EXTRA_TITLE) ?: intent.getStringExtra("title"))
                ?.take(180)?.trim()?.takeIf { it.isNotEmpty() }
        }.getOrNull() ?: "External video"
        if(isAudio) receiveAudio(u) else watch(u,C.TIME_UNSET)
    }

    private lateinit var video: PlayerView
    private lateinit var status: TextView
    private lateinit var effects: TextView
    private lateinit var audio: TextView
    private var player: ExoPlayer? = null
    private var uri: Uri? = null
    private var preferredTrack: String? = null
    private var session = 0
    private var inPanel = false
    private var position = 0L
    private val prefs by lazy { getSharedPreferences("library", MODE_PRIVATE) }
    private var music = false
    private var rate = 1f
    private val red = 0xffec233d.toInt()
    private val rose = 0xffff6372.toInt()
    private val dim = 0xffb5b5be.toInt()
    private val glass = 0xa624242a.toInt()
    private val center = Gravity.CENTER
    private val io = java.util.concurrent.Executors.newFixedThreadPool(2)
    private val cache = object: android.util.LruCache<String, android.graphics.Bitmap>(20*1024*1024) {
        override fun sizeOf(key:String, value:android.graphics.Bitmap) = value.byteCount
    }
    private val library = mutableListOf<Uri>()
    private var page = "Home"
    private var detail: Uri? = null
    private var query = ""
    private lateinit var root: FrameLayout
    private fun dp(n:Int) = (resources.displayMetrics.density*n).roundToInt()
    private fun landscape() = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    private fun rounded(color:Int,r:Int=24) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(r).toFloat()
        if(color==glass) setStroke(1,0x40ffffff)
    }
    private fun row() = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
    private fun col() = row().apply { orientation = LinearLayout.VERTICAL; gravity=Gravity.TOP }
    private fun label(s:String,n:Int=15,c:Int=Color.WHITE,b:Boolean=false) = TextView(this).apply {
        text=s; textSize=n.toFloat(); setTextColor(c); gravity=Gravity.CENTER_VERTICAL
        if(b) typeface=android.graphics.Typeface.DEFAULT_BOLD
        maxLines=1; ellipsize=android.text.TextUtils.TruncateAt.END
    }
    private fun btn(s:String,bg:Int=0,action:()->Unit) = label(s,14,Color.WHITE,true).apply {
        background=rounded(bg); gravity=center; setPadding(dp(10),0,dp(10),0)
        minHeight=dp(44)
        setOnClickListener {
            animate().scaleX(.95f).scaleY(.95f).setDuration(65).withEndAction {
                animate().scaleX(1f).scaleY(1f).setDuration(180).setInterpolator(android.view.animation.OvershootInterpolator()).start()
            }.start()
            action()
        }
    }
    private fun LinearLayout.put(v:View,w:Int=-1,h:Int=-2,weight:Float=0f,gap:Int=0) {
        addView(v,LinearLayout.LayoutParams(w,h,weight).apply { setMargins(dp(gap),dp(gap),dp(gap),dp(gap)) })
    }
    private fun FrameLayout.layer(v:View,g:Int=center,w:Int=-1,h:Int=-1,m:Int=0) {
        addView(v,FrameLayout.LayoutParams(w,h,g).apply {setMargins(dp(m),dp(m),dp(m),dp(m))})
    }
    private fun View.pad(x:Int,y:Int) = setPadding(dp(x),dp(y),dp(x),dp(y))
    private fun notice(msg:String) = Toast.makeText(this,msg,Toast.LENGTH_LONG).show()
    private fun time(ms:Long):String {
        val t=ms.coerceAtLeast(0)/1000
        return (if(t>=3600) "${t/3600}:" else "")+"%02d:%02d".format(t/60%60,t%60)
    }
    private fun bars(hide:Boolean) {
        if(android.os.Build.VERSION.SDK_INT>=28) {
            window.attributes=window.attributes.apply {
                layoutInDisplayCutoutMode=if(!hide) 0 else if(android.os.Build.VERSION.SDK_INT>=30) 3 else 1
            }
        }
        if(android.os.Build.VERSION.SDK_INT>=30) window.setDecorFitsSystemWindows(!hide)
        if(hide) root.setPadding(0,0,0,0)
        root.requestApplyInsets()
        window.decorView.systemUiVisibility=if(hide) 5894 else 0
        if(android.os.Build.VERSION.SDK_INT>=30) window.insetsController?.apply {
            systemBarsBehavior=WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if(hide) hide(WindowInsets.Type.systemBars()) else show(WindowInsets.Type.systemBars())
        }
    }
    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        root=FrameLayout(this)
        root.setBackgroundColor(0xff09090c.toInt())
        root.setOnApplyWindowInsetsListener { v,i ->
            if(uri!=null) {
                v.setPadding(0,0,0,0)
                insetControls?.invoke(i)
            } else v.setPadding(i.systemWindowInsetLeft,i.systemWindowInsetTop,i.systemWindowInsetRight,i.systemWindowInsetBottom)
            i
        }
        setContentView(root)
        root.addOnLayoutChangeListener { _,_,_,_,_,_,_,_,_ -> if(player!=null) layoutVideo() }
        music=prefs.getBoolean("music",false)
        if(external) {
            openIncoming()
            return
        }
        prefs.getString("uris","")!!.lines().filter { it.isNotBlank() }.mapTo(library) { Uri.parse(it) }
        browse()
    }

    // Only store grants for videos explicitly selected in the system picker.
    private fun pick() {
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type="video/*"
            putExtra(Intent.EXTRA_LOCAL_ONLY,true)
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        },1)
    }
    private fun saveList() = prefs.edit().putString("uris",library.joinToString("\n")).apply()
    override fun onActivityResult(code:Int,result:Int,data:Intent?) {
        super.onActivityResult(code,result,data)
        if(code==2) { inPanel=false; showControls(); return }
        if(code!=1 || result!=RESULT_OK || data==null) return
        val clip=data.clipData
        val files=if(clip!=null) List(clip.itemCount){clip.getItemAt(it).uri}.filterNotNull() else listOfNotNull(data.data)
        if(files.isEmpty()) return
        notice("Adding ${files.size} video(s)…")
        io.execute {
            for(u in files) {
                runCatching { contentResolver.takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                val name=runCatching { contentResolver.query(u,arrayOf("_display_name"),null,null,null)?.use {
                    if(it.moveToFirst()) it.getString(0) else null
                } }.getOrNull() ?: "Video"
                prefs.edit().putString("name$u",name).apply()
            }
            runOnUiThread {
                if(!isDestroyed) {
                    library.removeAll(files.toSet()); library.addAll(0,files.distinct()); saveList()
                    if(player==null) { page="Home"; query=""; browse() }
                }
            }
        }
    }
    private fun titleOf(u:Uri) = if(external) streamTitle else prefs.getString("name$u","Video")!!.substringBeforeLast('.').replace('_',' ')
    private fun saved(u:Uri) = prefs.getLong("pos$u",0)
    private fun favorite(u:Uri) = prefs.getBoolean("fav$u",false)
    private fun art(u:Uri,at:Long=-1):ImageView {
        val im=ImageView(this).apply {
            scaleType=ImageView.ScaleType.CENTER_CROP
            setBackgroundColor(0xff25252b.toInt())
        }
        val key="$u@$at"
        cache.get(key)?.let { im.setImageBitmap(it); return im }
        im.post {
            if(im.isAttachedToWindow && !io.isShutdown) io.execute {
                val retriever=android.media.MediaMetadataRetriever()
                try {
                    retriever.setDataSource(this@MainActivity,u)
                    val len=retriever.extractMetadata(9)?.toLongOrNull() ?: 0L
                    val width=retriever.extractMetadata(18)?.toIntOrNull() ?: 640
                    val height=retriever.extractMetadata(19)?.toIntOrNull() ?: 360
                    prefs.edit().putLong("len$u",len).putString("res$u","$width × $height").apply()
                    val t=if(at<0) len*120 else at*1000
                    val scale=min(1f,800f/max(width,height).coerceAtLeast(1))
                    val bmp=if(android.os.Build.VERSION.SDK_INT>=27)
                        retriever.getScaledFrameAtTime(t,2,max(1,(width*scale).toInt()),max(1,(height*scale).toInt()))
                        else retriever.getFrameAtTime(t,2)
                    if(bmp!=null) {
                        cache.put(key,bmp)
                        runOnUiThread { if(im.isAttachedToWindow) { im.alpha=0f; im.setImageBitmap(bmp); im.animate().alpha(1f).setDuration(220).start() } }
                    }
                } catch(_:Exception) {} finally { runCatching { retriever.release() } }
            }
        }
        return im
    }
    private fun shade() = View(this).apply {
        background=GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,intArrayOf(0x99000000.toInt(),0,0x22000000,0xdd09090c.toInt(),0xff09090c.toInt()))
    }
    private fun browse(selected:Uri?=null) {
        detail=selected
        bars(false)
        root.removeAllViews()
        val body=col()
        root.layer(ScrollView(this).apply { addView(body); isVerticalScrollBarEnabled=false })
        body.setPadding(0,0,0,dp(105))
        val history=library.filter { saved(it)>0 }.sortedByDescending { prefs.getLong("last$it",0) }
        val film=selected ?: if(page=="Home") history.firstOrNull() ?: library.firstOrNull() else null
        val top=row().apply { pad(14,6) }
        if(selected!=null) top.put(btn("‹  Back",glass){browse()},-2)
        else {
            top.put(ImageView(this).apply { setImageResource(R.drawable.brand) },dp(30),dp(30),0f,5)
            top.put(label(if(page=="Home") "DeepField" else page,21,Color.WHITE,true),0,-2,1f)
        }
        if(selected!=null) top.put(View(this),0,1,1f)
        if(selected==null) {
            top.put(btn("Stream",red){networkDialog()},-2)
            top.put(btn("＋ Add",glass){pick()},-2,-2,0f,3)
        }
        else top.put(btn(if(favorite(selected)) "✓ Watchlist" else "＋ Watchlist",glass){
            prefs.edit().putBoolean("fav$selected",!favorite(selected)).apply(); browse(selected)
        },-2)
        if(film!=null) {
            val hero=FrameLayout(this)
            val poster=art(film)
            hero.layer(poster)
            (body.parent as ScrollView).setOnScrollChangeListener { _,_,y,_,_ ->
                poster.translationY=min(y,hero.height)*.22f
            }
             hero.layer(shade()); hero.layer(top,Gravity.TOP,-1,-2)
            val info=col().apply { pad(20,16) }
            info.put(label(titleOf(film),30,Color.WHITE,true).apply { maxLines=2;gravity=center;letterSpacing=-.02f })
            val len=prefs.getLong("len$film",0)
            val meta=listOfNotNull(prefs.getString("res$film",null),if(len>0) time(len) else null,
                if(saved(film)>0) "Resume at "+time(saved(film)) else null)
            if(meta.isNotEmpty()) info.put(label(meta.joinToString("   ·   "),13,dim).apply { gravity=center },-1,dp(32))
            val actions=row()
            actions.put(btn(if(saved(film)>0) "▶   Resume" else "▶   Play",red){watch(film)},0,dp(48),1f,4)
            if(selected==null) actions.put(btn("Details",glass){browse(film)},-2,dp(48),0f,4)
            else if(saved(film)>0) actions.put(btn("Restart",glass){watch(film,0)},-2,dp(48),0f,4)
            info.put(actions); hero.layer(info,Gravity.BOTTOM,-1,-2)
            body.put(hero,-1,dp(if(landscape()) 300 else 420))
            if(selected!=null) {
                if(len>0) {
                    body.put(label("Jump to scene",19,-1,true).apply { pad(16,10) })
                    val scenes=row()
                    for(i in 0..5) {
                        val t=len*i/6
                        val tile=FrameLayout(this)
                        tile.layer(art(film,t)); tile.layer(shade())
                        tile.layer(label(time(t),13),Gravity.BOTTOM,-1,-2,8)
                        tile.setOnClickListener {watch(film,t)}
                        scenes.put(tile,dp(148),dp(90),0f,4)
                    }
                    body.put(HorizontalScrollView(this).apply {addView(scenes)})
                }
                body.put(btn("Remove from library") {
                    library.remove(film); saveList()
                    runCatching { contentResolver.releasePersistableUriPermission(film,Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                    prefs.edit().remove("captions$film").remove("sync$film").remove("fav$film").remove("pos$film").remove("name$film").remove("len$film").remove("res$film").remove("last$film").apply()
                    browse()
                })
                return
            }
        } else body.put(top)
        fun shelf(name:String,items:List<Uri>) {
            if(items.isEmpty()) return
            body.put(label(name,20,-1,true).apply {pad(16,12)})
            val strip=row().apply {pad(10,0)}
            items.forEach { u ->
                val tile=col()
                val frame=FrameLayout(this).apply { background=rounded(glass,12); clipToOutline=true }
                frame.layer(art(u))
                val total=prefs.getLong("len$u",0)
                if(total>0) frame.layer(label(time(total),11).apply {background=rounded(0xb0000000.toInt(),5);pad(5,2)},Gravity.BOTTOM or Gravity.END,-2,-2,6)
                if(saved(u)>0 && total>0) frame.layer(View(this).apply {setBackgroundColor(red)},Gravity.BOTTOM or Gravity.START,(dp(174)*saved(u)/total).toInt(),dp(3))
                tile.put(frame,-1,dp(104)); tile.put(label(titleOf(u),14,-1,true),-1,dp(34))
                tile.setOnClickListener {browse(u)}
                strip.put(tile,dp(174),-2,0f,5)
            }
            body.put(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled=false; addView(strip) })
        }
        if(library.isEmpty()) {
            val welcome=col().apply {
                background=GradientDrawable(GradientDrawable.Orientation.TL_BR,intArrayOf(0xff580e1c.toInt(),0xff19191e.toInt(),0xff101015.toInt())).apply { cornerRadius=dp(26).toFloat() }
                pad(22,36)
            }
            welcome.put(ImageView(this).apply {setImageResource(R.drawable.brand)},dp(52),dp(52))
            welcome.put(label("Your cinema, offline.",26,-1,true).apply {maxLines=2;pad(0,14)})
            welcome.put(label("Choose one or more videos. Your files stay on this device.",16,dim).apply { maxLines=4 })
            welcome.put(View(this),1,dp(30))
            welcome.put(btn("Choose videos",red){pick()})
            body.put(welcome,-1,-2,0f,16)
        } else if(page=="Home") {
            shelf("Continue Watching",history.take(10))
            shelf("Recently Added",library.take(12))
            shelf("Watchlist",library.filter(::favorite).take(10))
        } else {
            val items=if(page=="Watchlist") library.filter(::favorite) else library.sortedBy {titleOf(it).lowercase()}
            val results=col()
            fun refresh() {
                results.removeAllViews()
                val filtered=items.filter {page!="Search" || titleOf(it).contains(query,true)}
                if(filtered.isEmpty()) results.put(label(if(page=="Watchlist") "Add videos from their Details screen" else "No matching videos",15,dim).apply {pad(18,22)})
                filtered.forEach { u ->
                    val line=row()
                    line.put(art(u),dp(102),dp(62),0f,8)
                    line.put(label(titleOf(u),15,-1,true).apply {maxLines=2},0,-2,1f,6)
                    line.put(label("›",22,dim),-2,-2,0f,10)
                    line.setOnClickListener {browse(u)}
                    results.put(line)
                }
            }
            if(page=="Search") body.put(EditText(this).apply {
                hint="Search your videos"; setText(query); setSingleLine(); background=rounded(glass);pad(16,12)
                addTextChangedListener(object:android.text.TextWatcher {
                    override fun beforeTextChanged(s:CharSequence?,a:Int,b:Int,c:Int) {}
                    override fun onTextChanged(s:CharSequence?,a:Int,b:Int,c:Int) {}
                    override fun afterTextChanged(s:android.text.Editable?) {query=s.toString();refresh()}
                })
            },-1,-2,0f,14)
            body.put(results); refresh()
        }
        val nav=row().apply {
            background=rounded(0xef1d1d22.toInt(),36).apply {setStroke(1,0x45ffffff)}
            pad(5,4); elevation=dp(8).toFloat()
        }
        val icons=listOf(R.drawable.ic_home,R.drawable.ic_library,R.drawable.ic_watchlist,R.drawable.ic_search)
        listOf("Home","Library","Watchlist","Search").forEachIndexed { i,name ->
            val active=page==name
            nav.put(btn(name,if(active) 0x28ff3549 else 0){if(!active){page=name; browse()}}.apply {
                textSize=11f; pad(1,6)
                val color=if(active) rose else Color.WHITE
                setTextColor(color)
                val icon=getDrawable(icons[i])!!.mutate().apply {setTint(color)}
                setCompoundDrawablesWithIntrinsicBounds(null,icon,null,null)
                compoundDrawablePadding=dp(3)
            },0,dp(54),1f)
        }
        root.layer(nav,Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL,min(dp(460),resources.displayMetrics.widthPixels-dp(28)),dp(64),12)
        body.alpha=0f;body.animate().alpha(1f).setDuration(180).start()
    }

    private val sync = AudioSync()
    private val captions = AudioSync()
    private var insetControls: ((WindowInsets) -> Unit)? = null
    private lateinit var controls: FrameLayout
    private lateinit var transport: TextView
    private lateinit var rewindKey: TextView
    private lateinit var forwardKey: TextView
    private val seekSeconds get()=SeekInterval.normalize(prefs.getInt("seek_interval",10))
    private var cancelGestures: (() -> Unit)? = null
    private lateinit var lockKey: TextView
    private lateinit var toastView: TextView
    private lateinit var elapsed: TextView
    private lateinit var remaining: TextView
    private lateinit var seek: SeekBar
    private var locked=false
    private var dragging=false
    private var sheet: FrameLayout?=null
    private var lastSave=0L
    private var zoom=1f
    private var brightness=-1f
    private var speedLabel:TextView?=null
    private fun watch(u:Uri,start:Long=saved(u)) {
        cancelGestures?.invoke()
        captions.delayMs=if(external) 0 else prefs.getInt("captions$u",0)
        sync.delayMs=if(external) 0 else prefs.getInt("sync$u",0)
        uri=u; position=start; preferredTrack=null; locked=false; zoom=1f; rate=1f
        brightness=window.attributes.screenBrightness
        requestedOrientation=android.content.pm.ActivityInfo.SCREEN_ORIENTATION_USER
        bars(true)
        root.removeAllViews()
        root.setBackgroundColor(Color.BLACK)
        video=PlayerView(this).apply {useController=false; keepScreenOn=true}
        sizeIndex=0;boost=100;crop=Border()
        video.resizeMode=androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FILL
        root.layer(video)
        buildControls()
        play(true)
        root.post(ticker)
    }
    private fun checkpoint() {
        if(external) return
        val p=player ?: return
        val u=uri ?: return
        if(p.duration<=0) return
        prefs.edit().putLong("len$u",p.duration).putLong("last$u",System.currentTimeMillis())
            .putLong("pos$u",if(p.currentPosition>=p.duration-1500) 0 else p.currentPosition).apply()
    }
    private fun leave() {
        cancelGestures?.invoke(); cancelGestures=null
        checkpoint(); dismiss(); root.removeCallbacks(ticker); root.removeCallbacks(hideTask)
        stopPlayer()
        window.attributes=window.attributes.apply {screenBrightness=brightness}
        insetControls=null
        uri=null
        requestedOrientation=android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        root.setBackgroundColor(0xff09090c.toInt())
        if(external) finish() else browse(detail)
    }
    private val ticker=object:Runnable {
        override fun run() {
            val p=player ?: return
            val d=p.duration
            if(!dragging && d>0) {
                seek.progress=(10000L*p.currentPosition/d).toInt()
                elapsed.text=time(p.currentPosition); remaining.text="−"+time(d-p.currentPosition)
            }
            val icon=if(p.playWhenReady && p.playbackState!=Player.STATE_ENDED) "Ⅱ" else "▶"
            if(transport.text.toString()!=icon) transport.text=icon
            if(android.os.SystemClock.elapsedRealtime()-lastSave>5000) {
                checkpoint(); lastSave=android.os.SystemClock.elapsedRealtime()
            }
            root.postDelayed(this,if(controls.visibility==View.VISIBLE) 300 else 1000)
        }
    }
    private val hideTask=Runnable {
        if(!dragging && sheet==null && (locked || player?.isPlaying==true)) hideControls()
        else if(player?.playWhenReady==true && sheet==null) root.postDelayed({ if(player?.isPlaying==true && !dragging) hideControls() },1000)
    }
    private fun hideControls() {
        controls.animate().alpha(0f).setDuration(190).withEndAction {controls.visibility=View.GONE}.start()
    }
    private fun showControls() {
        if(!::controls.isInitialized || isInPictureInPictureMode) return
        controls.animate().cancel(); controls.visibility=View.VISIBLE
        controls.animate().alpha(1f).setDuration(160).start()
        root.removeCallbacks(hideTask); root.postDelayed(hideTask,3000)
    }
    private fun jump(ms:Long) {
        val p=player ?: return
        if(p.duration>0) p.seekTo(ms.coerceIn(0,p.duration))
        showControls()
    }
    private fun seekBy(forward:Boolean) {
        val p=player ?: return
        if(p.duration<=0 || !p.isCurrentMediaItemSeekable) return
        val seconds=seekSeconds
        jump(p.currentPosition + (if(forward) seconds else -seconds)*1000L)
        flash("${if(forward) "+" else "−"}${seconds}s")
    }
    private fun refreshSeekKeys() {
        if(::rewindKey.isInitialized) {
            rewindKey.text="−$seekSeconds";rewindKey.contentDescription="Back $seekSeconds seconds"
        }
        if(::forwardKey.isInitialized) {
            forwardKey.text="+$seekSeconds";forwardKey.contentDescription="Forward $seekSeconds seconds"
        }
    }
    private fun toggle() {
        val p=player ?: return
        if(p.playbackState==Player.STATE_ENDED) {p.seekTo(0);p.play()}
        else if(p.playWhenReady) p.pause() else p.play()
        showControls()
    }
    private fun buildControls() {
        dragging=false
        controls=FrameLayout(this)
        val touch=View(this)
        gestures(touch)
        controls.layer(touch)
        val top=row().apply {
            pad(9,6)
            background=GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,intArrayOf(0xc9000000.toInt(),0))
        }
        top.put(btn("⌄",glass){leave()}.apply {textSize=22f;contentDescription="Back"},dp(44),dp(44))
        val title=col()
        title.put(label(titleOf(uri!!),17,-1,true))
        status=label("Opening…",12,dim)
        title.put(status); top.put(title,0,-2,1f,7)
        effects=btn("DeepField",glass){openPanel()}.apply {
            setCompoundDrawablesWithIntrinsicBounds(R.drawable.brand,0,0,0)
            compoundDrawablePadding=dp(5);isEnabled=false
        }
        top.put(effects,-2,dp(44),0f,2)
        top.put(btn("•••",glass){options()}.apply {contentDescription="More options"},dp(46),dp(44),0f,2)
        controls.layer(top,Gravity.TOP,-1,-2)
        val mid=row()
        rewindKey=btn("−$seekSeconds",glass){seekBy(false)}
        mid.put(rewindKey,dp(54),dp(54),0f,10)
        transport=btn("Ⅱ",glass){toggle()}.apply {textSize=25f;contentDescription="Play or pause"}
        mid.put(transport,dp(68),dp(68),0f,8)
        forwardKey=btn("+$seekSeconds",glass){seekBy(true)}
        mid.put(forwardKey,dp(54),dp(54),0f,10)
        refreshSeekKeys()
        controls.layer(mid,center,-2,-2)
        val bottom=col().apply {
            background=GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,intArrayOf(0xe0000000.toInt(),0))
            pad(10,5)
        }
        val line=row()
        elapsed=label("00:00",12); remaining=label("",12)
        seek=SeekBar(this).apply {
            max=10000
            progressTintList=android.content.res.ColorStateList.valueOf(red)
            thumbTintList=progressTintList
            setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener {
                override fun onStartTrackingTouch(s:SeekBar) {dragging=true}
                override fun onStopTrackingTouch(s:SeekBar) {
                    dragging=false; jump((player?.duration ?: 0)*s.progress/10000)
                }
                override fun onProgressChanged(s:SeekBar,v:Int,user:Boolean) {
                    if(user) elapsed.text=time((player?.duration ?: 0)*v/10000)
                }
            })
        }
        line.put(elapsed,-2);line.put(seek,0,dp(38),1f);line.put(remaining,-2)
        bottom.put(line)
        val tools=row()
        audio=btn("Audio"){tracks(false)}
        tools.put(audio,0,dp(44),1f)
        tools.put(btn("Subtitles"){tracks(true)},-2)
        speedLabel=btn("${rate}×"){speeds()}
        tools.put(speedLabel!!,-2)
        tools.put(btn("Size"){resize()},-2)
        tools.put(btn(""){rotate()}.apply {setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_screen,0,0,0);contentDescription="Rotate fullscreen"},-2)
        bottom.put(tools)
        controls.layer(bottom,Gravity.BOTTOM,-1,-2)
        lockKey=btn(if(locked) "Unlock" else "Lock",glass){
            cancelGestures?.invoke()
            locked=!locked
            listOf(top,mid,bottom).forEach {it.visibility=if(locked) View.GONE else View.VISIBLE}
            lockKey.text=if(locked) "Unlock" else "Lock"
            showControls()
        }
        controls.layer(lockKey,Gravity.END or Gravity.CENTER_VERTICAL,-2,dp(44),8)
        if(locked) listOf(top,mid,bottom).forEach {it.visibility=View.GONE}
        // The bar backgrounds remain full bleed. Only inset their contents.
        insetControls = { insets ->
            val cut=if(android.os.Build.VERSION.SDK_INT>=28) insets.displayCutout else null
            val l=cut?.safeInsetLeft ?: 0
            val r=cut?.safeInsetRight ?: 0
            val t=cut?.safeInsetTop ?: 0
            val b=cut?.safeInsetBottom ?: 0
            top.setPadding(dp(9)+l,dp(6)+t,dp(9)+r,dp(6))
            bottom.setPadding(dp(10)+l,dp(5),dp(10)+r,dp(5)+b)
            val lp=lockKey.layoutParams as FrameLayout.LayoutParams
            if(lp.rightMargin!=dp(8)+r || lp.leftMargin!=dp(8)+l) {
                lp.rightMargin=dp(8)+r
                lp.leftMargin=dp(8)+l
                lockKey.layoutParams=lp
            }
        }
        root.layer(controls)
        root.rootWindowInsets?.let { insetControls?.invoke(it) }
        root.requestApplyInsets()
        toastView=label("",15,-1,true).apply { background=rounded(glass);pad(18,9);visibility=View.GONE }
        root.layer(toastView,Gravity.CENTER_HORIZONTAL or Gravity.TOP,-2,-2,76)
        // Gesture surface stays reachable even after the overlay fades out.
        controls.removeView(touch)
        root.addView(touch,1,FrameLayout.LayoutParams(-1,-1))
        showControls()
    }
    private fun flash(msg:String) {
        toastView.text=msg; toastView.visibility=View.VISIBLE
        toastView.animate().cancel();toastView.alpha=1f
        toastView.animate().alpha(0f).setStartDelay(650).setDuration(180).withEndAction {toastView.visibility=View.GONE}.start()
    }
    private fun rotate() {
        requestedOrientation=if(landscape()) android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            else android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }
    private val sizing=listOf("Fit","Fill","Stretch","Fit width","Fit height","16:9","4:3","2.39:1","Auto crop")
    private var sizeIndex=0
    private var crop=Border()
    private fun layoutVideo() {
        val size=player?.videoSize ?: return
        val surface=video.videoSurfaceView ?: return
        val w=root.width
        val h=root.height
        if(w<=0 || h<=0 || size.width<=0 || size.height<=0) return
        val aspect=size.width.toDouble()*size.pixelWidthHeightRatio/size.height
        if(!aspect.isFinite() || aspect<=0) return
        val (vw,vh)=Picture.bounds(w,h,aspect,sizeIndex,zoom,crop)
        // Resize only the decoded picture. Keep captions and controls inside the screen.
        val lp=surface.layoutParams as FrameLayout.LayoutParams
        if(lp.width!=vw || lp.height!=vh || lp.gravity!=Gravity.CENTER) {
            lp.gravity=Gravity.CENTER
            lp.width=vw;lp.height=vh
            surface.layoutParams=lp
        }
    }
    private fun scanBorders() {
        val target=video.videoSurfaceView as? SurfaceView ?: return
        val original=player
        val bmp=android.graphics.Bitmap.createBitmap(320,180,android.graphics.Bitmap.Config.ARGB_8888)
        try {
            PixelCopy.request(target,bmp,{result ->
                try {
                    if(player===original && sizeIndex==8 && target.isAttachedToWindow) {
                        if(result==PixelCopy.SUCCESS) {
                            val pixels=IntArray(320*180)
                            bmp.getPixels(pixels,0,320,0,0,320,180)
                            crop=Picture.borders(320,180,pixels)
                            layoutVideo()
                            flash(if(crop==Border()) "Fill · pinch to zoom" else "Auto crop")
                        } else flash("Fill · retry on a bright scene")
                    }
                } finally { bmp.recycle() }
            },android.os.Handler(mainLooper))
        } catch(_:IllegalArgumentException) {bmp.recycle();flash("Retry after playback starts")}
    }
    private fun resize() {
        val menu=panel()
        menu.put(label("Picture size",21,-1,true).apply {pad(12,8)})
        val descriptions=listOf("Show the whole frame","Crop to cover the screen","Use every pixel, change proportions",
            "Match the screen width","Match the screen height","Widescreen","Classic TV","Cinema","Fill and trim black borders in this frame")
        listOf(8,0,1,2,3,4,5,6,7).forEach { index ->
            val name=sizing[index]
            val line=col().apply {pad(12,7)}
            val active=index==sizeIndex && zoom==1f
            line.put(label(if(active) "✓   $name" else name,16,if(active) rose else -1,true))
            line.put(label(descriptions[index],12,dim))
            line.setOnClickListener {
                sizeIndex=index
                zoom=1f;crop=Border()
                layoutVideo(); dismiss();flash(name)
                if(index==8) scanBorders()
            }
            menu.put(line)
        }
        menu.put(btn("Close"){dismiss()})
    }

    private var enhancer: android.media.audiofx.LoudnessEnhancer?=null
    private var boost=100
    private fun releaseBoost() {
        runCatching { enhancer?.release() }
        enhancer=null
    }
    private fun applyBoost(percent:Int) {
        boost=percent.coerceIn(100,200)
        if(boost==100) { releaseBoost();return }
        if(session<=0) return
        try {
            val fx=enhancer ?: android.media.audiofx.LoudnessEnhancer(session).also {enhancer=it}
            fx.setTargetGain((2000*log10(boost/100.0)).roundToInt())
            if(!fx.enabled) check(fx.setEnabled(true)==AudioEffect.SUCCESS)
        } catch(_:RuntimeException) {
            releaseBoost();boost=100;notice("Boost unavailable on this audio output")
        }
    }
    private fun delayText(clock:AudioSync=sync) = (if(clock.delayMs>0) "+" else "")+"${clock.delayMs} ms"

    private fun delayPanel(subtitles:Boolean=false) {
        val clock=if(subtitles) captions else sync
        val key=if(subtitles) "captions" else "sync"
        val source=uri ?: return
        val menu=panel()
        menu.put(label(if(subtitles) "Subtitle delay" else "Audio delay",20,-1,true).apply {pad(10,5)})
        menu.put(label(if(subtitles) "Subtitles late? Use − to show them earlier.\nSubtitles early? Use + to show them later." else "Voice late? Use − to hear it earlier.\nVoice early? Use + to hear it later.",14,dim).apply {
            maxLines=4;pad(10,4)
        })
        val value=label(delayText(clock),26,rose,true).apply {gravity=center}
        menu.put(value,-1,dp(46))
        fun update(ms:Int) {
            clock.delayMs=ms
            value.text=delayText(clock)
            if(!external) prefs.edit().putInt("$key$source",clock.delayMs).apply()
        }
        val steps=row()
        for(step in listOf(-500,-50,50,500)) {
            steps.put(btn(if(step>0) "+$step" else "−${-step}",glass){
                update(clock.delayMs+step)
            }.apply { pad(0,0) },0,dp(44),1f,2)
        }
        menu.put(steps)
        menu.put(label(if(external) "This session only  ·  ±3 seconds" else "Saved for this video  ·  ±3 seconds",12,dim).apply {gravity=center},-1,dp(30))
        val actions=row()
        actions.put(btn("Reset",glass){update(0)},0,dp(44),1f,2)
        actions.put(btn("Done",red){dismiss()},0,dp(44),1f,2)
        menu.put(actions)
    }

    private fun soundPanel() {
        val menu=panel()
        menu.put(label("Volume boost",22,-1,true).apply {pad(10,10)})
        menu.put(label("Lower your device volume first. Higher gain can distort loud passages.",14,dim).apply {maxLines=4;pad(10,6)})
        val amount=label("$boost%",28,rose,true).apply {gravity=center}
        menu.put(amount,-1,dp(56))
        val slider=SeekBar(this).apply {
            max=100;progress=boost-100
            progressTintList=android.content.res.ColorStateList.valueOf(red)
            thumbTintList=progressTintList
            setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener {
                override fun onStartTrackingTouch(s:SeekBar) {}
                override fun onStopTrackingTouch(s:SeekBar) {s.progress=boost-100}
                override fun onProgressChanged(s:SeekBar,v:Int,user:Boolean) {
                    if(user) {applyBoost(v+100);amount.text="$boost%"}
                }
            })
        }
        menu.put(slider,-1,dp(52))
        val levels=row()
        for(n in listOf(100,125,150,200)) levels.put(btn("$n%",glass) {
            applyBoost(n);amount.text="$boost%";slider.progress=boost-100
        }.apply {pad(1,0)},0,dp(44),1f,2)
        menu.put(levels)
        menu.put(btn("Done",red){dismiss()},-1,dp(46),0f,6)
    }
    private fun gestures(v:View) {
        val sound=getSystemService(android.media.AudioManager::class.java)
        val maxVolume=sound.getStreamMaxVolume(3)
        var volume=0; var light=.5f;var base=0L;var target=0L
        var mode=0
        var x=0f;var y=0f;var canTap=false
        val sequence=TapSequence()
        fun dispatch(action:TapAction?) {
            if(!v.isAttachedToWindow || player==null || sheet!=null || isInPictureInPictureMode) return
            when(action) {
                TapAction.SINGLE -> if(controls.visibility==View.VISIBLE) hideControls() else showControls()
                TapAction.TOGGLE -> if(!locked) toggle()
                TapAction.BACK -> if(!locked) seekBy(false)
                TapAction.FORWARD -> if(!locked) seekBy(true)
                else -> Unit
            }
        }
        val commit=Runnable {dispatch(sequence.finish())}
        fun cancelTaps() {v.removeCallbacks(commit);sequence.cancel();canTap=false}
        cancelGestures={cancelTaps()}
        v.addOnAttachStateChangeListener(object:View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view:View) {}
            override fun onViewDetachedFromWindow(view:View) {cancelTaps()}
        })
        fun normalSpeed(){if(mode==4) player?.setPlaybackSpeed(rate)}
        val scale=ScaleGestureDetector(this,object:ScaleGestureDetector.SimpleOnScaleGestureListener(){
            override fun onScaleBegin(d:ScaleGestureDetector):Boolean {cancelTaps();normalSpeed();mode=3;return true}
            override fun onScale(d:ScaleGestureDetector):Boolean {
                zoom=(zoom*d.scaleFactor).coerceIn(1f,3f)
                layoutVideo();flash("Zoom ${(zoom*100).toInt()}%");return true
            }
        }).apply {isQuickScaleEnabled=false}
        // Wait for the tap sequence instead of acting on the second tap immediately.
        val hold=GestureDetector(this,object:GestureDetector.SimpleOnGestureListener(){
            override fun onDown(e:MotionEvent)=true
            override fun onLongPress(e:MotionEvent) {
                cancelTaps()
                if(!locked && mode==0 && player?.isPlaying==true) {
                    mode=4;player?.setPlaybackSpeed(2f);flash("2×")
                }
            }
        }).apply {setOnDoubleTapListener(null)}
        v.setOnTouchListener { _,e ->
            if(e.actionMasked==MotionEvent.ACTION_DOWN) {
                v.removeCallbacks(commit)
                x=e.x;y=e.y;mode=0;base=player?.currentPosition ?: 0L;canTap=true
                volume=sound.getStreamVolume(3)
                light=window.attributes.screenBrightness.takeIf {it>=0} ?:
                    android.provider.Settings.System.getInt(contentResolver,"screen_brightness",128)/255f
            }
            val dx=e.x-x;val dy=y-e.y
            if(e.actionMasked==MotionEvent.ACTION_POINTER_DOWN ||
                e.actionMasked==MotionEvent.ACTION_CANCEL ||
                (e.actionMasked==MotionEvent.ACTION_MOVE && max(abs(dx),abs(dy))>dp(14))) cancelTaps()
            hold.onTouchEvent(e)
            if(!locked) {
                scale.onTouchEvent(e)
                if(e.actionMasked==MotionEvent.ACTION_MOVE && e.pointerCount==1) {
                    if(mode==0 && max(abs(dx),abs(dy))>dp(14)) mode=if(abs(dx)>abs(dy)) 1 else 2
                    if(mode==1) {
                        val length=player?.duration?.coerceAtLeast(0) ?: 0L
                        target=(base+(dx/v.width*min(length,120000L)).toLong()).coerceIn(0,length)
                        flash(time(target))
                    } else if(mode==2 && x<v.width/2) {
                        val level=(light+dy/v.height).coerceIn(.02f,1f)
                        window.attributes=window.attributes.apply {screenBrightness=level}
                        flash("Brightness  ${(level*100).toInt()}%")
                    } else if(mode==2) {
                        val level=(volume+dy/v.height*maxVolume).roundToInt().coerceIn(0,maxVolume)
                        runCatching {sound.setStreamVolume(3,level,0)}
                        flash("Volume  $level / $maxVolume")
                    }
                }
                if(e.actionMasked==MotionEvent.ACTION_UP && mode==1) jump(target)
            }
            if(e.actionMasked==MotionEvent.ACTION_UP) {
                if(canTap && mode==0 && e.pointerCount==1 &&
                    max(abs(dx),abs(dy))<=dp(14) && e.eventTime-e.downTime<ViewConfiguration.getLongPressTimeout().toLong()) {
                    val action=sequence.add(x>=v.width/2f)
                    if(action!=null) dispatch(action)
                    else v.postDelayed(commit,ViewConfiguration.getDoubleTapTimeout().toLong())
                } else cancelTaps()
                normalSpeed()
            } else if(e.actionMasked==MotionEvent.ACTION_CANCEL) normalSpeed()
            true
        }
    }

    private fun dismiss() {
        sheet?.let {root.removeView(it)}
        sheet=null
        showControls()
    }
    private fun panel():LinearLayout {
        cancelGestures?.invoke()
        dismiss()
        root.removeCallbacks(hideTask)
        controls.visibility=View.GONE
        val overlay=FrameLayout(this).apply {setBackgroundColor(0x50000000);setOnClickListener {dismiss()}}
        sheet=overlay
        val menu=col().apply {pad(14,12)}
        val scroll=ScrollView(this).apply {
            background=rounded(0xf3212127.toInt(),22); isClickable=true
            addView(menu)
        }
        overlay.layer(scroll,if(landscape()) Gravity.END or center else Gravity.BOTTOM,
            if(landscape()) min(dp(355),root.width*55/100) else -1,-2,12)
        root.layer(overlay)
        if(landscape()) scroll.translationX=dp(80).toFloat() else scroll.translationY=dp(80).toFloat()
        scroll.alpha=0f
        scroll.animate().translationX(0f).translationY(0f).alpha(1f).setDuration(210).start()
        return menu
    }
    private fun tracks(sub:Boolean) {
        val p=player ?: return
        val menu=panel()
        val tabs=row()
        tabs.put(btn("Audio",if(!sub) red else glass){tracks(false)},0,dp(44),1f,2)
        tabs.put(btn("Subtitles",if(sub) red else glass){tracks(true)},0,dp(44),1f,2)
        menu.put(tabs)
        if(!sub) pairButton(menu)
        if(sub) menu.put(btn("Subtitle delay   ·   "+delayText(captions),glass){delayPanel(true)},-1,dp(44),0f,4)
        if(!sub) menu.put(btn("Audio delay   ·   "+delayText(),glass){delayPanel()},-1,dp(44),0f,4)
        val kind=if(sub) C.TRACK_TYPE_TEXT else C.TRACK_TYPE_AUDIO
        val all=mutableListOf<Audio>()
        for(g in p.currentTracks.groups) if(g.type==kind)
            for(i in 0 until g.length) all.add(Audio(g,i,all.size+1))
        if(sub) menu.put(btn(if(all.none {it.selected}) "✓   Off" else "Off"){
            p.trackSelectionParameters=p.trackSelectionParameters.buildUpon()
                .clearOverridesOfType(kind).setTrackTypeDisabled(kind,true).build()
            dismiss()
        })
        if(all.isEmpty()) menu.put(label(if(external && !sub)
            "No audio track detected. Choose a stream with sound or use Stream with matching video and audio URLs."
            else "No embedded tracks detected",14,dim).apply {maxLines=6;pad(10,14)})
        all.forEach { t ->
            val entry=col().apply {pad(12,9)}
            entry.put(label((if(t.selected) "✓   " else "")+t.name,16,if(t.selected) rose else -1,true))
            entry.put(label((if(t.supported) "" else "Unsupported · ")+t.details,12,dim))
            entry.setOnClickListener {
                if(!t.supported) notice("Unsupported track")
                else {
                    if(sub) p.trackSelectionParameters=p.trackSelectionParameters.buildUpon()
                        .setTrackTypeDisabled(kind,false)
                        .setOverrideForType(TrackSelectionOverride(t.group.mediaTrackGroup,t.index)).build()
                    else select(p,t)
                    dismiss()
                }
            }
            menu.put(entry)
        }
        if(!sub) menu.put(btn("Volume boost   ·   $boost%",glass){soundPanel()},-1,dp(44),0f,4)
        if(!sub) menu.put(btn("Open DeepField  ↗",red){
            dismiss(); if(effects.isEnabled) openPanel() else notice("No active audio session")
        })
        menu.put(btn("Close"){dismiss()})
    }
    private fun speeds() {
        val list=panel()
        for(x in listOf(.5f,.75f,1f,1.25f,1.5f,1.75f,2f))
            list.put(btn("$x×",if(rate==x) red else 0){
                rate=x;player?.setPlaybackSpeed(x);speedLabel?.text="$x×";dismiss()
            })
    }
    private fun seekSettings() {
        val menu=panel()
        menu.put(label("Seek interval",22,-1,true).apply {pad(10,10)})
        menu.put(label("For triple taps and skip buttons",14,dim).apply {pad(10,6);maxLines=2})
        for(seconds in SeekInterval.choices) {
            val selected=seconds==seekSeconds
            menu.put(btn("$seconds seconds"+(if(selected) "  ✓" else ""),if(selected) red else glass) {
                prefs.edit().putInt("seek_interval",seconds).apply()
                refreshSeekKeys();dismiss();flash("Seek: $seconds seconds")
            },-1,dp(46),0f,4)
        }
        menu.put(btn("Done",glass){dismiss()})
    }
    private fun options() {
        val menu=panel()
        pairButton(menu)
        menu.put(btn("Audio delay   ·   "+delayText()){delayPanel()})
        menu.put(btn("Subtitle delay   ·   "+delayText(captions)){delayPanel(true)})
        menu.put(btn("Seek interval   ·   $seekSeconds seconds"){seekSettings()})
        menu.put(btn("Volume boost   ·   $boost%"){soundPanel()})
        menu.put(btn("Picture size   ·   "+sizing[sizeIndex]){resize()})
        menu.put(btn("Audio mode  ·  "+(if(music) "Music" else "Movie")+"   ⇄",glass) {
            dismiss()
            val resume=player?.playWhenReady ?: true
            stopPlayer(); music=!music; prefs.edit().putBoolean("music",music).apply()
            play(resume);flash(if(music) "Music mode" else "Movie mode")
        })
        menu.put(btn("Picture in picture") {
            dismiss()
            controls.visibility=View.GONE
            if(!runCatching {enterPictureInPictureMode(android.app.PictureInPictureParams.Builder().build())}.getOrDefault(false)) {
                showControls();notice("Picture in picture unavailable")
            }
        })
        menu.put(btn("Play from beginning"){dismiss();jump(0);player?.play()})
        menu.put(btn(if(external) "Close video" else "Back to library"){detail=null;leave()})
        menu.put(btn("Close"){dismiss()})
    }
    override fun onBackPressed() {
        when {
            sheet!=null -> dismiss()
            player!=null && locked -> {showControls();flash("Tap Unlock")}
            player!=null -> leave()
            detail!=null -> browse()
            page!="Home" -> {page="Home";browse()}
            else -> super.onBackPressed()
        }
    }
    override fun onConfigurationChanged(config:Configuration) {
        cancelGestures?.invoke()
        super.onConfigurationChanged(config)
        if(player==null && !external) browse(detail) else if(sheet!=null) dismiss()
    }
    override fun onPictureInPictureModeChanged(active:Boolean,config:Configuration) {
        cancelGestures?.invoke()
        super.onPictureInPictureModeChanged(active,config)
        if(player!=null) {
            if(active) controls.visibility=View.GONE else {bars(true);showControls()}
        }
    }
    override fun onStop() {
        cancelGestures?.invoke()
        checkpoint()
        if(!inPanel) player?.pause()
        super.onStop()
    }
    override fun onDestroy() {
        cancelGestures?.invoke();cancelGestures=null
        root.removeCallbacks(ticker);root.removeCallbacks(hideTask)
        stopPlayer();io.shutdownNow()
        super.onDestroy()
    }
    private fun playbackFailure(p:ExoPlayer,error:PlaybackException,alternate:Boolean) {
        val code=generateSequence<Throwable>(error){it.cause}.take(12)
            .filterIsInstance<androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException>()
            .firstOrNull()?.responseCode
        val heading=code?.let {"HTTP $it"} ?: "Playback failed"
        val detail=code?.let {StreamPolicy.message(it)} ?: error.errorCodeName.removePrefix("ERROR_CODE_").replace('_',' ')
        p.pause()
        status.text=heading
        if(locked) lockKey.performClick()
        val menu=panel()
        menu.put(label(heading,22,rose,true).apply {pad(10,8)})
        menu.put(label(detail,15).apply {maxLines=6;pad(10,8)})
        if(alternate) menu.put(label("Compatibility request attempted",13,dim).apply {pad(10,6)})
        menu.put(btn("Retry",red){
            dismiss()
            if(code==416) p.seekToDefaultPosition()
            status.text="Retrying…"
            p.prepare(); p.play()
        },-1,dp(46),0f,4)
        menu.put(btn(if(this is NetworkActivity) "Back to library" else "Return to source app"){leave()})
    }

    private fun play(resume: Boolean) {
        val requests=VideoRequests()
        val source = uri ?: return
        status.text = "Loading video…"
        val factory = object:DefaultRenderersFactory(this) {
            override fun buildTextRenderers(context:android.content.Context,
                output:androidx.media3.exoplayer.text.TextOutput, outputLooper:android.os.Looper,
                extensionRendererMode:Int, out:ArrayList<androidx.media3.exoplayer.Renderer>) {
                val first=out.size
                super.buildTextRenderers(context,output,outputLooper,extensionRendererMode,out)
                // Keep Media3's stream changes, seek resets and decoder lifecycle.
                for(i in first until out.size) {
                    val original=out[i]
                    out[i]=object:androidx.media3.exoplayer.Renderer by original {
                        override fun render(positionUs:Long,elapsedRealtimeUs:Long) {
                            original.render(captions.subtitlePositionUs(positionUs),elapsedRealtimeUs)
                        }
                    }
                }
            }
            override fun buildAudioSink(context:android.content.Context,enableFloatOutput:Boolean,
                enableAudioOutputPlaybackParams:Boolean):AudioSink? {
                val original=super.buildAudioSink(context,enableFloatOutput,enableAudioOutputPlaybackParams)
                    ?: return null
                return object:ForwardingAudioSink(original) {
                    override fun getCurrentPositionUs(sourceEnded:Boolean):Long =
                        sync.positionUs(super.getCurrentPositionUs(sourceEnded))
                }
            }
        }
            .setEnableDecoderFallback(true)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
        val p = ExoPlayer.Builder(this, factory).build()
        p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
            .setPreferredAudioLanguage("ta").build()
        player = p
        video.player = p
        p.setAudioAttributes(AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(if (music) C.AUDIO_CONTENT_TYPE_MUSIC else C.AUDIO_CONTENT_TYPE_MOVIE)
            .build(), true)
        p.addListener(object : Player.Listener {
            override fun onVideoSizeChanged(videoSize:VideoSize) {
                if(player===p) layoutVideo()
            }
            var restored = false
            override fun onTracksChanged(tracks: Tracks) {
                if (player !== p) return
                val list = audioTracks(tracks)
                if (list.isEmpty() && tracks.groups.isEmpty()) return
                val current = list.find { it.selected }
                audio.isEnabled = true
                audio.text = when {
                    list.isEmpty() -> "No audio"
                    current == null -> "Audio (${list.size})"
                    else -> "${current.name} ▾"
                }
                effects.isEnabled = current != null && session > 0
                if (!restored && list.isNotEmpty()) {
                    restored = true
                    list.find { it.key == preferredTrack && it.supported && !it.selected }
                        ?.let { select(p, it) }
                }
                updateStatus()
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                if (player !== p || session == audioSessionId) return
                closeSession()
                if (audioSessionId <= 0) return
                session = audioSessionId
                applyBoost(boost)
                sendBroadcast(request(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION))
                updateStatus()
            }

            override fun onPlayerError(error: PlaybackException) {
                if(player !== p) return
                closeSession()
                if(external) playbackFailure(p,error,requests.usedAlternate)
                else { notice(error.errorCodeName); showControls() }
            }
        })
        val item=MediaItem.Builder().setUri(source).apply {
            streamType?.takeIf { it.startsWith("application/") }?.let {setMimeType(it)}
        }.build()
        when {
            external && source.scheme=="https" -> {
                // Never let remote playlists resolve through local file or content providers.
                val remote=androidx.media3.exoplayer.source.DefaultMediaSourceFactory(requests)
                    .createMediaSource(item)
                val companionUrl=pairedAudio
                if(companionUrl==null) p.setMediaSource(remote,position)
                else {
                    val sound=androidx.media3.exoplayer.source.DefaultMediaSourceFactory(VideoRequests())
                        .createMediaSource(MediaItem.fromUri(companionUrl))
                    p.setMediaSource(androidx.media3.exoplayer.source.MergingMediaSource(true,remote,sound),position)
                }
            }
            external -> {
                val file=androidx.media3.exoplayer.source.ProgressiveMediaSource.Factory(
                    androidx.media3.datasource.DataSource.Factory {
                        androidx.media3.datasource.ContentDataSource(this@MainActivity)
                    }).createMediaSource(item)
                p.setMediaSource(file,position)
            }
            else -> p.setMediaItem(item,position)
        }
        p.setPlaybackSpeed(rate)
        p.prepare()
        p.playWhenReady = resume
    }

    private class Audio(val group: Tracks.Group, val index: Int, val number: Int) {
        val format = group.getTrackFormat(index)
        val key = "$number/${format.id}/${format.language}/${format.label}"
        val selected = group.isTrackSelected(index)
        val supported = group.isTrackSupported(index, true)
        val name = format.language?.takeUnless { it == "und" }?.let {
            java.util.Locale.forLanguageTag(it).getDisplayLanguage(java.util.Locale.ENGLISH)
        }?.takeIf { it.isNotBlank() } ?: format.label ?: "Track $number"
        val details = listOfNotNull(format.label?.takeIf { it != name },
            format.sampleMimeType, format.channelCount.takeIf { it > 0 }?.let { "$it ch" },
            format.sampleRate.takeIf { it > 0 }?.let { "$it Hz" }).joinToString(" · ")
    }

    private fun audioTracks(tracks: Tracks): List<Audio> = buildList {
        for (group in tracks.groups) if (group.type == C.TRACK_TYPE_AUDIO) {
            for (i in 0 until group.length) add(Audio(group, i, size + 1))
        }
    }

    private fun updateStatus() {
        val list = audioTracks(player?.currentTracks ?: return)
        val current = list.find { it.selected }
        effects.isEnabled = current != null && session > 0
        status.text = when {
            list.isEmpty() -> "No audio detected yet"
            current == null -> "Tap Audio for track support details"
            session <= 0 -> "Waiting for audio session"
            else -> current.name + "   ·   " + (current.format.sampleMimeType?.substringAfter("/")?.uppercase() ?: "Audio")
        }
    }

    private fun select(p: ExoPlayer, track: Audio) {
        preferredTrack = track.key
        p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            .setOverrideForType(TrackSelectionOverride(track.group.mediaTrackGroup, track.index))
            .build()
    }

    private fun request(action: String) = Intent(action).apply {
        putExtra(AudioEffect.EXTRA_AUDIO_SESSION, session)
        putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
        putExtra(AudioEffect.EXTRA_CONTENT_TYPE,
            if (music) AudioEffect.CONTENT_TYPE_MUSIC else AudioEffect.CONTENT_TYPE_MOVIE)
    }

    private fun openPanel() {
        if (session <= 0) return
        try {
            inPanel = true
            startActivityForResult(request(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL), 2)
        } catch (e: android.content.ActivityNotFoundException) {
            inPanel = false
            status.text = "No system effects panel found"
        } catch (e: SecurityException) {
            inPanel = false
            status.text = "System blocked effects access"
        }
    }

    private fun closeSession() {
        releaseBoost()
        if (session > 0) sendBroadcast(request(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION))
        session = 0
        effects.isEnabled = false
    }

    private fun stopPlayer() {
        val p = player ?: return
        position = p.currentPosition
        audio.isEnabled = false
        audio.text = "Audio tracks"
        player = null
        closeSession()
        video.player = null
        p.release()
    }

}
