package com.quitsmook.app.widget

import android.content.Context
import android.content.res.Configuration
import com.quitsmook.app.data.AppSnapshot
import org.json.JSONObject

data class WidgetInstanceConfig(val theme: String, val privacy: Boolean)

/**
 * Per-widget-instance configuration. A widget id has its own theme, privacy
 * choice and is independent from every other placed widget.
 */
object WidgetConfigStore {
    private const val PREFS = "widget_instance_config"

    fun read(context: Context, widgetId: Int): WidgetInstanceConfig? {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(key(widgetId), null) ?: return null
        val o = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        val theme = o.optString("theme", "system").let { if (it in listOf("system", "light", "dark")) it else "system" }
        return WidgetInstanceConfig(theme, o.optBoolean("privacy", false))
    }

    fun save(context: Context, widgetId: Int, theme: String, privacy: Boolean) {
        val safeTheme = if (theme in listOf("system", "light", "dark")) theme else "system"
        val json = JSONObject().apply {
            put("theme", safeTheme)
            put("privacy", privacy)
        }.toString()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(key(widgetId), json).apply()
    }

    fun remove(context: Context, widgetId: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(key(widgetId)).apply()
    }

    fun effectiveTheme(context: Context, widgetId: Int, snapshot: AppSnapshot): String {
        read(context, widgetId)?.theme?.let { return it }
        return when (snapshot.pref("widgetTheme", "")) {
            "light" -> "light"
            "dark" -> "dark"
            else -> "system"
        }
    }

    fun effectivePrivacy(context: Context, widgetId: Int, snapshot: AppSnapshot): Boolean =
        read(context, widgetId)?.privacy ?: (snapshot.pref("widgetPrivacy", "0") == "1")

    fun isLight(context: Context, widgetId: Int, snapshot: AppSnapshot): Boolean = when (effectiveTheme(context, widgetId, snapshot)) {
        "light" -> true
        "dark" -> false
        else -> (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }

    private fun key(widgetId: Int): String = "widget_$widgetId"
}
