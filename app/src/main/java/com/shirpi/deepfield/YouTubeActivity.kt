package com.shirpi.deepfield

import android.app.Activity
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.media.audiofx.AudioEffect
import android.net.Uri
import android.os.Bundle
import android.view.*
import android.webkit.*
import android.widget.*

class YouTubeActivity:Activity() {
    private lateinit var web:WebView
    private lateinit var root:FrameLayout
    private lateinit var header:LinearLayout
    private lateinit var footer:ScrollView
    private lateinit var link:YouTubeLink
    private var full:View?=null
    private var callback:WebChromeClient.CustomViewCallback?=null
    private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
    private fun message(text:String)=Toast.makeText(this,text,Toast.LENGTH_LONG).show()

    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        val parsed=if(intent.action==Intent.ACTION_SEND && intent.type=="text/plain")
            runCatching {YouTubeLink.parse(intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString().orEmpty())}.getOrNull()
            else null
        if(parsed==null) {
            message("Share a YouTube video link to DeepField Player.")
            finish()
            return
        }
        link=parsed
        root=FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            setOnApplyWindowInsetsListener { v,i ->
                v.setPadding(i.systemWindowInsetLeft,i.systemWindowInsetTop,i.systemWindowInsetRight,i.systemWindowInsetBottom)
                i
            }
        }
        val screen=LinearLayout(this).apply {orientation=LinearLayout.VERTICAL}
        root.addView(screen)
        setContentView(root)
        fun button(name:String,click:()->Unit)=Button(this).apply {
            text=name;isAllCaps=false;textSize=14f;setTextColor(Color.WHITE)
            background=GradientDrawable().apply {cornerRadius=dp(24).toFloat();setColor(0xff28282d.toInt())}
            setOnClickListener {click()}
        }
        header=LinearLayout(this).apply {
            gravity=Gravity.CENTER_VERTICAL
            setPadding(dp(12),dp(6),dp(12),dp(6))
            addView(button("‹ Back"){finish()},dp(76),dp(44))
            addView(TextView(context).apply {
                text="DeepField";textSize=19f;gravity=Gravity.CENTER
                setTextColor(Color.WHITE)
            },LinearLayout.LayoutParams(0,-2,1f))
            addView(button("Reload"){loadVideo()},dp(76),dp(44))
        }
        screen.addView(header,-1,-2)
        web=WebView(this)
        screen.addView(web,LinearLayout.LayoutParams(-1,0,1f))
        val actions=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            setPadding(dp(18),dp(8),dp(18),dp(16))
            addView(button("Open in YouTube"){
                openLink(Uri.parse(link.watchUrl))
            }.apply {(background as GradientDrawable).setColor(0xffcc1834.toInt())},-1,dp(48))
            addView(TextView(context).apply {
                text="YouTube controls playback. Vivo effects may have no effect on this stream."
                textSize=14f;setTextColor(0xffccccd0.toInt());setPadding(0,dp(12),0,dp(12))
            })
            addView(button("Test system effects"){
                val panel=Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL)
                    .putExtra(AudioEffect.EXTRA_PACKAGE_NAME,packageName)
                    .putExtra(AudioEffect.EXTRA_CONTENT_TYPE,AudioEffect.CONTENT_TYPE_MOVIE)
                runCatching {startActivity(panel)}.onFailure {message("No compatible system effects panel")}
            },-1,dp(48))
        }
        footer=ScrollView(this).apply {addView(actions)}
        screen.addView(footer,-1,-2)
        web.setBackgroundColor(Color.BLACK)
        web.settings.apply {
            javaScriptEnabled=true
            domStorageEnabled=true
            allowFileAccess=false
            allowContentAccess=false
            mixedContentMode=WebSettings.MIXED_CONTENT_NEVER_ALLOW
            mediaPlaybackRequiresUserGesture=true
        }
        web.webViewClient=object:WebViewClient() {
            override fun shouldOverrideUrlLoading(view:WebView,request:WebResourceRequest):Boolean {
                if(!request.isForMainFrame) return false
                if(request.hasGesture() && request.url.scheme=="https") openLink(request.url)
                return true
            }
        }
        web.webChromeClient=object:WebChromeClient() {
            override fun onShowCustomView(view:View,cb:CustomViewCallback) {
                if(full!=null) {cb.onCustomViewHidden();return}
                full=view;callback=cb
                root.addView(view,FrameLayout.LayoutParams(-1,-1))
                window.decorView.systemUiVisibility=5894
            }
            override fun onHideCustomView()=exitFull()
        }
        orient(resources.configuration)
        loadVideo()
    }

    private fun openLink(u:Uri) {
        runCatching { startActivity(Intent(Intent.ACTION_VIEW,u)) }.onFailure {message("Cannot open YouTube")}
    }
    private fun loadVideo() {
        // Build the iframe exclusively from a validated video ID and numeric timestamp.
        val origin="https://$packageName"
        val html="""<!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1">
          <meta name="referrer" content="strict-origin-when-cross-origin">
          <style>html,body,iframe{margin:0;width:100%;height:100%;border:0;background:black;display:block}</style>
          </head><body><iframe title="YouTube video" allowfullscreen
          allow="encrypted-media; picture-in-picture; fullscreen"
          src="https://www.youtube.com/embed/${link.id}?playsinline=1&amp;controls=1&amp;start=${link.start}&amp;origin=$origin"></iframe></body></html>"""
        web.loadDataWithBaseURL("$origin/",html,"text/html","UTF-8",null)
    }
    private fun orient(c:Configuration) {
        val compact=c.orientation==Configuration.ORIENTATION_LANDSCAPE || c.screenHeightDp<500
        header.visibility=if(compact) View.GONE else View.VISIBLE
        footer.visibility=header.visibility
    }
    override fun onConfigurationChanged(c:Configuration) {
        super.onConfigurationChanged(c)
        if(::footer.isInitialized) orient(c)
    }
    private fun exitFull() {
        val view=full ?: return
        full=null
        root.removeView(view)
        window.decorView.systemUiVisibility=0
        val cb=callback;callback=null;cb?.onCustomViewHidden()
    }
    override fun onBackPressed() {if(full!=null) exitFull() else finish()}
    override fun onPause() {
        if(::web.isInitialized) web.onPause()
        super.onPause()
    }
    override fun onResume() {
        super.onResume()
        if(::web.isInitialized) web.onResume()
    }
    override fun onDestroy() {
        if(::web.isInitialized) {
            exitFull()
            (web.parent as? ViewGroup)?.removeView(web)
            web.destroy()
        }
        super.onDestroy()
    }
}
