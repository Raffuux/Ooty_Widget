package fr.rafu.ooty

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebView

/** Full view of the routine: the same page as the web version, sharing its checkboxes with the widget. */
class MainActivity : Activity() {
    private lateinit var web: WebView

    inner class Bridge {
        @JavascriptInterface fun get(k: String): String? = Routine.get(this@MainActivity, k)
        @JavascriptInterface fun set(k: String, v: String) {
            Routine.set(this@MainActivity, k, v)
            TodayWidget.updateAll(this@MainActivity)
            TodayWidget.schedule(this@MainActivity)
        }
    }

    @SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = getColor(R.color.w_bg_solid)
        web = WebView(this)
        web.setBackgroundColor(getColor(R.color.w_bg_solid))
        web.settings.javaScriptEnabled = true
        web.addJavascriptInterface(Bridge(), "Android")
        setContentView(web)
        web.loadUrl("file:///android_asset/index.html")
        TodayWidget.channel(this)
        TodayWidget.schedule(this)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    }

    override fun onResume() {
        super.onResume()
        web.evaluateJavascript("window.render&&render()", null)
        TodayWidget.updateAll(this)
    }
}
