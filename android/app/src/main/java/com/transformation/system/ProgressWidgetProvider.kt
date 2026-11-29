package com.transformation.system
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import org.json.JSONObject
class ProgressWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(android.content.ComponentName(context, ProgressWidgetProvider::class.java))
            onUpdate(context, manager, ids)
        }
    }
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val raw = context.getSharedPreferences("widget_data", Context.MODE_PRIVATE).getString("today", null)
        val data = try { if (raw == null) JSONObject() else JSONObject(raw) } catch (_: Exception) { JSONObject() }
        val percent = data.optInt("percent", 0).coerceIn(0, 100)
        val steps = data.optLong("steps", 0L).coerceAtLeast(0L)
        val goal = data.optLong("stepGoal", 8000L).coerceAtLeast(500L)
        val tasks = data.optJSONArray("habits")
        val lines = StringBuilder()
        if (tasks == null || tasks.length() == 0) lines.append("Open the app to load today's habits.")
        else for (i in 0 until minOf(3, tasks.length())) {
            val item = tasks.optJSONObject(i) ?: continue
            lines.append(if (item.optBoolean("done")) "✓  " else "○  ")
            lines.append(item.optString("name", "Habit"))
            if (i < minOf(3, tasks.length()) - 1) lines.append("\n")
        }
        for (id in ids) {
            val views = RemoteViews(context.packageName, R.layout.progress_widget)
            views.setTextViewText(R.id.widget_percent, "$percent%")
            views.setProgressBar(R.id.widget_progress, 100, percent, false)
            views.setTextViewText(R.id.widget_steps, "$steps / $goal steps today")
            views.setTextViewText(R.id.widget_tasks, lines.toString())
            val pending = android.app.PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java),
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.widget_root, pending)
            manager.updateAppWidget(id, views)
        }
    }
    companion object { const val ACTION_REFRESH = "com.transformation.system.REFRESH_WIDGET" }
}
