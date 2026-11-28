package com.transformation.system

import android.app.Activity
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.content.Context
import android.content.Intent
import org.json.JSONObject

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
                // Mirror the app's existing local-only habit data into Android widget storage.
                view.evaluateJavascript("(function(){try{var d=JSON.parse(localStorage.getItem('transformation-system-v1')||'{}');var k=new Date().toLocaleDateString('en-CA');var day=(d.days||{})[k]||{};var habits=d.habits||[];var done=habits.filter(function(_,i){return !!day['h'+i]}).length;var total=habits.length;var pct=total?Math.round(done/total*100):0;AndroidWidget.updateData(JSON.stringify({percent:pct,done:done,total:total,habits:habits.slice(0,3).map(function(h,i){return {name:h,done:!!day['h'+i]}})}));}catch(e){}})();", null)
                view.evaluateJavascript("if(!window.__widgetSyncTimer){window.__widgetSyncTimer=setInterval(function(){try{var d=JSON.parse(localStorage.getItem('transformation-system-v1')||'{}');var k=new Date().toLocaleDateString('en-CA');var day=(d.days||{})[k]||{};var habits=d.habits||[];var done=habits.filter(function(_,i){return !!day['h'+i]}).length;AndroidWidget.updateData(JSON.stringify({percent:habits.length?Math.round(done/habits.length*100):0,done:done,total:habits.length,habits:habits.slice(0,3).map(function(h,i){return {name:h,done:!!day['h'+i]}})}));}catch(e){}},1500);}", null)
            }
        }
        if (savedInstanceState == null) webView.loadUrl("https://porrasaisaac10-tech.github.io/transformation-system/") else webView.restoreState(savedInstanceState)
    }

    override fun onSaveInstanceState(outState: Bundle) { super.onSaveInstanceState(outState); webView.saveState(outState) }
    override fun onBackPressed() { if (::webView.isInitialized && webView.canGoBack()) webView.goBack() else super.onBackPressed() }
}

class WidgetBridge(private val context: Context) {
    @JavascriptInterface fun updateData(json: String) {
        context.getSharedPreferences("widget_data", Context.MODE_PRIVATE).edit().putString("today", json).apply()
        context.sendBroadcast(Intent(context, ProgressWidgetProvider::class.java).setAction(ProgressWidgetProvider.ACTION_REFRESH))
    }
}
