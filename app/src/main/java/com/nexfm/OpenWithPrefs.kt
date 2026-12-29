package com.nexfm

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Penyimpanan persisten untuk preferensi lanjutan dialog "Buka dengan...":
 * urutan tool, tool yang disematkan (pinned), tool tersembunyi, dan default per ekstensi.
 */
object OpenWithPrefs {
    const val PREFS_NAME = "openwith_prefs"
    private const val KEY_PINNED = "pinned_ids"
    private const val KEY_HIDDEN = "hidden_ids"
    private const val KEY_ORDER = "order_ids"
    private const val KEY_DEFAULTS = "default_by_ext"

    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getPinned(ctx: Context): Set<String> =
        sp(ctx).getStringSet(KEY_PINNED, emptySet())?.toSet() ?: emptySet()

    fun togglePinned(ctx: Context, toolId: String): Set<String> {
        val cur = getPinned(ctx).toMutableSet()
        if (!cur.add(toolId)) cur.remove(toolId)
        sp(ctx).edit().putStringSet(KEY_PINNED, cur).apply()
        return cur
    }

    fun getHidden(ctx: Context): Set<String> =
        sp(ctx).getStringSet(KEY_HIDDEN, emptySet())?.toSet() ?: emptySet()

    fun hideTool(ctx: Context, toolId: String): Set<String> {
        val cur = getHidden(ctx).toMutableSet()
        cur.add(toolId)
        sp(ctx).edit().putStringSet(KEY_HIDDEN, cur).apply()
        return cur
    }

    fun unhideAll(ctx: Context) {
        sp(ctx).edit().remove(KEY_HIDDEN).apply()
    }

    fun unhideTool(ctx: Context, toolId: String): Set<String> {
        val cur = getHidden(ctx).toMutableSet()
        cur.remove(toolId)
        sp(ctx).edit().putStringSet(KEY_HIDDEN, cur).apply()
        return cur
    }

    fun getOrder(ctx: Context): List<String> {
        val raw = sp(ctx).getString(KEY_ORDER, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { arr.getString(it) }
        }.getOrDefault(emptyList())
    }

    fun saveOrder(ctx: Context, ids: List<String>) {
        val arr = JSONArray()
        ids.forEach { arr.put(it) }
        sp(ctx).edit().putString(KEY_ORDER, arr.toString()).apply()
    }

    fun getDefaultForExt(ctx: Context, ext: String): String? {
        if (ext.isBlank()) return null
        val raw = sp(ctx).getString(KEY_DEFAULTS, null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            val key = ext.lowercase()
            if (obj.has(key)) obj.getString(key) else null
        }.getOrNull()
    }

    fun setDefaultForExt(ctx: Context, ext: String, toolId: String?) {
        if (ext.isBlank()) return
        val raw = sp(ctx).getString(KEY_DEFAULTS, "{}") ?: "{}"
        val obj = runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
        val key = ext.lowercase()
        if (toolId == null) obj.remove(key) else obj.put(key, toolId)
        sp(ctx).edit().putString(KEY_DEFAULTS, obj.toString()).apply()
    }

    fun resetAll(ctx: Context) {
        sp(ctx).edit().clear().apply()
    }
}
