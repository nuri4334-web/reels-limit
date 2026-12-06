package com.reelslimit.app

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import androidx.core.content.ContextCompat
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class ReelsAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var lastProcessAt = 0L
    private var pending = false
    private var surface = Surface.NONE
    private var ticking = false
    private var enforcing = false
    private var tickCount = 0
    private var receiverRegistered = false

    private val processRunnable = Runnable {
        pending = false
        process()
    }

    private val tickRunnable = object : Runnable {
        override fun run() {
            onTick()
            if (ticking) handler.postDelayed(this, 1000)
        }
    }

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            setSurface(Surface.NONE)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        if (!receiverRegistered) {
            ContextCompat.registerReceiver(
                this, screenOffReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            receiverRegistered = true
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val e = event ?: return
        val pkg = e.packageName?.toString() ?: return
        if (pkg !in Detectors.PACKAGES) return
        when (e.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> schedule()
            else -> Unit
        }
    }

    override fun onInterrupt() {
        setSurface(Surface.NONE)
    }

    override fun onDestroy() {
        stopTicking()
        handler.removeCallbacksAndMessages(null)
        if (receiverRegistered) {
            try {
                unregisterReceiver(screenOffReceiver)
            } catch (_: IllegalArgumentException) {
            }
            receiverRegistered = false
        }
        super.onDestroy()
    }

    /** Olayları en fazla 300 ms'de bir işle; atlanan son olay için sondan tetikleme yap. */
    private fun schedule() {
        val wait = THROTTLE_MS - (SystemClock.uptimeMillis() - lastProcessAt)
        if (wait <= 0) {
            handler.removeCallbacks(processRunnable)
            pending = false
            process()
        } else if (!pending) {
            pending = true
            handler.postDelayed(processRunnable, wait)
        }
    }

    private fun process() {
        lastProcessAt = SystemClock.uptimeMillis()
        if (enforcing) return
        val root = rootInActiveWindow ?: return // geçiş anı: önceki durumu koru
        val pkg = root.packageName?.toString()
        if (pkg == null || pkg !in Detectors.PACKAGES) {
            setSurface(Surface.NONE)
            return
        }
        val debug = Store.isDebug(this)
        val collector: MutableSet<String>? = if (debug) LinkedHashSet() else null
        val s = Detectors.detect(root, collector)
        if (collector != null) {
            Log.d(TAG, "pkg=$pkg surface=$s nodes=${collector.size}")
            collector.forEach { Log.d(TAG, it) }
            DebugLog.addAll(collector)
        }
        setSurface(s)
    }

    private fun setSurface(s: Surface) {
        if (s != surface) {
            surface = s
            if (Store.isDebug(this)) {
                val t = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"))
                DebugLog.addAll(listOf("== $t durum: $s"))
                Log.d(TAG, "durum: $s")
            }
            if (s == Surface.NONE) stopTicking() else startTicking()
        }
        if (surface != Surface.NONE && limitReached()) enforce()
    }

    private fun startTicking() {
        if (ticking) return
        ticking = true
        tickCount = 0
        handler.postDelayed(tickRunnable, 1000)
    }

    private fun stopTicking() {
        ticking = false
        handler.removeCallbacks(tickRunnable)
    }

    private fun limitReached() = Store.usedSeconds(this) >= Store.limitSeconds(this)

    private fun onTick() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (!pm.isInteractive) {
            setSurface(Surface.NONE)
            return
        }
        val root = rootInActiveWindow ?: return // pencere yok: bu saniyeyi sayma
        val pkg = root.packageName?.toString()
        if (pkg == null || pkg !in Detectors.PACKAGES) {
            setSurface(Surface.NONE)
            return
        }
        if (enforcing) return
        tickCount++
        if (tickCount % 5 == 0) {
            // olay kaçırılmış olabilir: arada bir yeniden doğrula
            setSurface(Detectors.detect(root))
            if (surface == Surface.NONE) return
        }
        if (limitReached()) {
            enforce()
            return
        }
        Store.addSecond(this)
        if (limitReached()) enforce()
    }

    private fun enforce() {
        if (enforcing) return
        enforcing = true
        val insta = surface == Surface.INSTAGRAM_APP
        Toast.makeText(
            this,
            if (insta) Messages.LIMIT_REACHED_INSTAGRAM else Messages.LIMIT_REACHED_SHORTS,
            Toast.LENGTH_LONG,
        ).show()
        // Instagram'ın tamamı kapalı: geri ile uğraşmadan ana ekrana at.
        attempt(if (insta) 2 else 0)
    }

    /** Adım 0 ve 1: GERİ; hâlâ Shorts'taysa adım 2: ANA EKRAN. Instagram doğrudan adım 2. */
    private fun attempt(step: Int) {
        val action = if (step < 2) GLOBAL_ACTION_BACK else GLOBAL_ACTION_HOME
        performGlobalAction(action)
        handler.postDelayed({
            if (step < 2 && stillInShortForm()) {
                attempt(step + 1)
            } else {
                if (step >= 2 && stillInShortForm()) performGlobalAction(GLOBAL_ACTION_HOME)
                enforcing = false
                surface = Surface.NONE
                stopTicking()
                process()
            }
        }, 700)
    }

    private fun stillInShortForm(): Boolean {
        val root = rootInActiveWindow ?: return false
        val pkg = root.packageName?.toString() ?: return false
        return pkg in Detectors.PACKAGES && Detectors.detect(root) != Surface.NONE
    }

    companion object {
        private const val TAG = "ReelsLimit"
        private const val THROTTLE_MS = 300L
    }
}
