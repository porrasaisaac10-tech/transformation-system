package com.transformation.system

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.aggregate.AggregateRequest
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId

class MainActivity : ComponentActivity() {
    private lateinit var webView: WebView
    private lateinit var healthPermissionLauncher: ActivityResultLauncher<Set<String>>
    private val stepsPermission = HealthPermission.getReadPermission(StepsRecord::class)
    private val healthPermissions = setOf(stepsPermission)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        healthPermissionLauncher = registerForActivityResult(PermissionController.createRequestPermissionResultContract()) { granted ->
            if (granted.contains(stepsPermission)) readTodayAndWeekSteps()
            else sendSteps(status = "Step permission was not granted. You can connect Samsung Health any time from this screen.")
        }
        webView = WebView(this)
        setContentView(webView)
        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.settings.loadsImagesAutomatically = true
        webView.addJavascriptInterface(AndroidBridge(this), "AndroidHealth")
        webView.webChromeClient = WebChromeClient()
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                super.onPageFinished(view, url)
                view.evaluateJavascript("(function(){try{var d=JSON.parse(localStorage.getItem('transformation-system-v1')||'{}');var n=new Date();var k=n.getFullYear()+'-'+String(n.getMonth()+1).padStart(2,'0')+'-'+String(n.getDate()).padStart(2,'0');var day=(d.days||{})[k]||{};var h=d.habits||[];var done=h.filter(function(_,i){return !!day['h'+i]}).length;AndroidHealth.updateData(JSON.stringify({percent:h.length?Math.round(done/h.length*100):0,done:done,total:h.length,steps:Number((d.stepCounts||{})[k]||0),stepGoal:Number(d.stepGoal||8000),habits:h.slice(0,3).map(function(x,i){return {name:x,done:!!day['h'+i]}})}));}catch(e){}})();", null)
                view.evaluateJavascript("if(!window.__widgetSyncTimer){window.__widgetSyncTimer=setInterval(function(){try{var d=JSON.parse(localStorage.getItem('transformation-system-v1')||'{}');var n=new Date();var k=n.getFullYear()+'-'+String(n.getMonth()+1).padStart(2,'0')+'-'+String(n.getDate()).padStart(2,'0');var day=(d.days||{})[k]||{};var h=d.habits||[];var done=h.filter(function(_,i){return !!day['h'+i]}).length;AndroidHealth.updateData(JSON.stringify({percent:h.length?Math.round(done/h.length*100):0,done:done,total:h.length,steps:Number((d.stepCounts||{})[k]||0),stepGoal:Number(d.stepGoal||8000),habits:h.slice(0,3).map(function(x,i){return {name:x,done:!!day['h'+i]}})}));}catch(e){}},2000);}", null)
                refreshSteps()
            }
        }
        if (savedInstanceState == null) webView.loadUrl("https://porrasaisaac10-tech.github.io/transformation-system/")
        else webView.restoreState(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_NOTIFICATIONS)
        else ReminderScheduler.schedule(this)
    }

    fun requestStepsPermission() {
        if (HealthConnectClient.getSdkStatus(this, HealthConnectClient.DEFAULT_PROVIDER_PACKAGE_NAME) != HealthConnectClient.SDK_AVAILABLE) {
            sendSteps(status = "Health Connect is not ready on this phone. Install or update Health Connect, then try again.")
            return
        }
        CoroutineScope(Dispatchers.Main).launch {
            try {
                val client = HealthConnectClient.getOrCreate(this@MainActivity)
                val granted = client.permissionController.getGrantedPermissions()
                if (granted.contains(stepsPermission)) readTodayAndWeekSteps()
                else healthPermissionLauncher.launch(healthPermissions)
            } catch (_: Exception) {
                sendSteps(status = "Could not open Health Connect. Check that it is installed and updated.")
            }
        }
    }

    fun refreshSteps() {
        if (HealthConnectClient.getSdkStatus(this, HealthConnectClient.DEFAULT_PROVIDER_PACKAGE_NAME) != HealthConnectClient.SDK_AVAILABLE) {
            sendSteps(status = "Health Connect is unavailable. Install or update it, then try again.")
            return
        }
        readTodayAndWeekSteps()
    }

    private fun readTodayAndWeekSteps() {
        CoroutineScope(Dispatchers.Main).launch {
            try {
                val client = HealthConnectClient.getOrCreate(this@MainActivity)
                if (!client.permissionController.getGrantedPermissions().contains(stepsPermission)) {
                    sendSteps(status = "Tap Connect Samsung Health and allow The Transformation System to read Steps in Health Connect.")
                    return@launch
                }
                val today = LocalDate.now()
                val history = JSONObject()
                var todayCount = 0L
                for (offset in 6 downTo 0) {
                    val date = today.minusDays(offset.toLong())
                    val start = date.atStartOfDay(ZoneId.systemDefault()).toInstant()
                    val end = date.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant()
                    val aggregate = client.aggregate(AggregateRequest(setOf(StepsRecord.COUNT_TOTAL), TimeRangeFilter.between(start, end)))
                    val count = aggregate[StepsRecord.COUNT_TOTAL] ?: 0L
                    history.put(date.toString(), count)
                    if (offset == 0) todayCount = count
                }
                sendSteps(steps = todayCount, history = history, status = "Synced from Health Connect. Samsung Health and Galaxy Watch data appear when their sync is complete.")
            } catch (_: Exception) {
                sendSteps(status = "Could not read steps right now. Open Samsung Health, sync it with Health Connect, then refresh.")
            }
        }
    }

    private fun sendSteps(steps: Long? = null, history: JSONObject? = null, status: String? = null) {
        val payload = JSONObject().apply {
            put("date", LocalDate.now().toString())
            if (steps != null) put("steps", steps)
            if (history != null) put("history", history)
            if (status != null) put("status", status)
        }.toString()
        runOnUiThread {
            if (::webView.isInitialized) {
                webView.evaluateJavascript("if(window.onNativeSteps){window.onNativeSteps(" + JSONObject.quote(payload) + ")}", null)
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        webView.saveState(outState)
    }

    @Deprecated("Deprecated in Android API")
    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) webView.goBack() else super.onBackPressed()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_NOTIFICATIONS && grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED)
            ReminderScheduler.schedule(this)
    }

    companion object { private const val REQUEST_NOTIFICATIONS = 740 }
}

class AndroidBridge(private val activity: MainActivity) {
    @JavascriptInterface
    fun updateData(json: String) {
        activity.getSharedPreferences("widget_data", Context.MODE_PRIVATE).edit().putString("today", json).apply()
        activity.sendBroadcast(Intent(activity, ProgressWidgetProvider::class.java).setAction(ProgressWidgetProvider.ACTION_REFRESH))
    }
    @JavascriptInterface fun requestStepsPermission() { activity.runOnUiThread { activity.requestStepsPermission() } }
    @JavascriptInterface fun refreshSteps() { activity.runOnUiThread { activity.refreshSteps() } }
}
