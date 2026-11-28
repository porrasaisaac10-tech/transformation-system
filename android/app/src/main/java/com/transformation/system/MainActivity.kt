package com.transformation.system

import android.Manifest
import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.content.pm.PackageManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.content.Context
import android.content.Intent
import android.os.Bundle as AndroidBundle

class MainActivity : Activity() {
    private lateinit var webView: WebView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        webView = WebView(this)
        setContentView(webView)
        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.settings.loadsImagesAutomatically = true
        webView.addJavascriptInterface(WidgetBridge(this), "AndroidWidget")
        webView.webChromeClient = WebChromeClient()
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                super.onPageFinished(view, url)
                view.evaluateJavascript(
                    "(function(){try{var d=JSON.parse(localStorage.getItem('transformation-system-v1')||'{}');var k=new Date().toLocaleDateString('en-CA');var day=(d.days||{})[k]||{};var h=d.habits||[];var done=h.filter(function(_,i){return !!day['h'+i]}).length;AndroidWidget.updateData(JSON.stringify({percent:h.length?Math.round(done/h.length*100):0,done:done,total:h.length,habits:h.slice(0,3).map(function(x,i){return {name:x,done:!!day['h'+i]}})}));}catch(e){}})();",
                    null
                )
                view.evaluateJavascript(
                    "if(!window.__widgetSyncTimer){window.__widgetSyncTimer=setInterval(function(){try{var d=JSON.parse(localStorage.getItem('transformation-system-v1')||'{}');var k=new Date().toLocaleDateString('en-CA');var day=(d.days||{})[k]||{};var h=d.habits||[];var done=h.filter(function(_,i){return !!day['h'+i]}).length;AndroidWidget.updateData(JSON.stringify({percent:h.length?Math.round(done/h.length*100):0,done:done,total:h.length,habits:h.slice(0,3).map(function(x,i){return {name:x,done:!!day['h'+i]}})}));}catch(e){}},1500);}",
                    null
                )
            }
        }
        if (savedInstanceState == null) {
            webView.loadUrl("https://porrasaisaac10-tech.github.io/transformation-system/")
        } else {
            webView.restoreState(savedInstanceState)
        }

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_NOTIFICATIONS)
        } else {
            ReminderScheduler.schedule(this)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        webView.saveState(outState)
    }

    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) webView.goBack() else super.onBackPressed()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_NOTIFICATIONS &&
            grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED
        ) {
            ReminderScheduler.schedule(this)
        }
    }

    companion object {
        private const val REQUEST_NOTIFICATIONS = 740
    }
}

class WidgetBridge(private val context: Context) {
    @JavascriptInterface
    fun updateData(json: String) {
        context.getSharedPreferences("widget_data", Context.MODE_PRIVATE)
            .edit().putString("today", json).apply()
        context.sendBroadcast(
            Intent(context, ProgressWidgetProvider::class.java)
                .setAction(ProgressWidgetProvider.ACTION_REFRESH)
        )
    }
}
