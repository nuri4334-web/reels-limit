package com.reelslimit.app

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** SharedPreferences: limit, günlük kullanım (tarih anahtarıyla), debug modu. */
object Store {
    private const val FILE = "reels_limit"
    private const val KEY_LIMIT = "limit_minutes"
    private const val KEY_DEBUG = "debug_mode"
    private const val USED_PREFIX = "used_"
    const val DEFAULT_LIMIT_MIN = 30

    val LIMITS = listOf(5, 10, 15, 20, 30, 45, 60)
    const val MIN_LIMIT = 1
    const val MAX_LIMIT = 240

    private fun prefs(c: Context) =
        c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** Gece 00:00'da tarih değişince yeni anahtar kullanıldığı için sayaç kendiliğinden sıfırlanır. */
    private fun todayKey() = USED_PREFIX + LocalDate.now().toString()

    fun isLimitChosen(c: Context) = prefs(c).contains(KEY_LIMIT)
    fun limitMinutes(c: Context) = prefs(c).getInt(KEY_LIMIT, DEFAULT_LIMIT_MIN)
    fun limitSeconds(c: Context) = limitMinutes(c) * 60L
    fun setLimitMinutes(c: Context, m: Int) = prefs(c).edit().putInt(KEY_LIMIT, m).apply()

    fun usedSeconds(c: Context): Long = prefs(c).getLong(todayKey(), 0L)

    /** Bir saniye ekler, yeni toplamı döndürür. Eski günlerin anahtarlarını temizler. */
    fun addSecond(c: Context): Long {
        val p = prefs(c)
        val key = todayKey()
        val v = p.getLong(key, 0L) + 1
        val ed = p.edit()
        for (k in p.all.keys) if (k.startsWith(USED_PREFIX) && k != key) ed.remove(k)
        ed.putLong(key, v).apply()
        return v
    }

    fun isDebug(c: Context) = prefs(c).getBoolean(KEY_DEBUG, false)
    fun setDebug(c: Context, on: Boolean) = prefs(c).edit().putBoolean(KEY_DEBUG, on).apply()

    fun isServiceEnabled(c: Context): Boolean {
        val enabled = Settings.Secure.getInt(c.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 0) == 1
        if (!enabled) return false
        val list = Settings.Secure.getString(c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?: return false
        val cn = ComponentName(c, ReelsAccessibilityService::class.java)
        val full = cn.flattenToString()
        val short = cn.flattenToShortString()
        return list.split(':').any { it.equals(full, true) || it.equals(short, true) }
    }
}

/** Debug modunda servisin gördüğü view-id'ler (bellekte, uygulama ile aynı süreçte). */
object DebugLog {
    private const val MAX = 400
    private val _entries = MutableStateFlow<List<String>>(emptyList())
    val entries: StateFlow<List<String>> = _entries

    fun addAll(items: Collection<String>) {
        if (items.isEmpty()) return
        val merged = LinkedHashSet(_entries.value)
        merged.addAll(items)
        _entries.value = merged.toList().takeLast(MAX)
    }

    fun clear() {
        _entries.value = emptyList()
    }

    fun asText(): String = _entries.value.joinToString("\n")
}
