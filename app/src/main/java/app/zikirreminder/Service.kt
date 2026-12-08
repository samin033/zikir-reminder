package app.zikirreminder

import android.app.Activity
import android.app.AlarmManager
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.FrameLayout

object Alarms {
    fun schedule(c: Context, minutes: Int) {
        val am = c.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(
            c, 2, Intent(c, AlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + minutes * 60000L, pi)
    }
}

class OverlayRoot(c: Context, private val onBack: () -> Unit) : FrameLayout(c) {
    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        if (e.keyCode == KeyEvent.KEYCODE_BACK) {
            if (e.action == KeyEvent.ACTION_UP) onBack()
            return true
        }
        return super.dispatchKeyEvent(e)
    }
}

/** Shows the popup on top of everything when the phone is unlocked (needs "Display over other apps"). */
object Host {
    const val CH = "zikir_alert"
    const val CH_QUIET = "zikir_quiet"
    private var root: OverlayRoot? = null
    private var panel: PopupPanel? = null

    fun ensureChannels(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH, "Zikir reminders", NotificationManager.IMPORTANCE_HIGH))
        nm.createNotificationChannel(NotificationChannel(CH_QUIET, "Background service", NotificationManager.IMPORTANCE_MIN))
    }

    fun trigger(c: Context) {
        val ctx = c.applicationContext
        val locked = ctx.getSystemService(KeyguardManager::class.java).isKeyguardLocked
        if (!locked && Settings.canDrawOverlays(ctx)) {
            if (!showOverlay(ctx)) notifyUser(ctx)
        } else {
            notifyUser(ctx)
        }
    }

    fun onUnlock(c: Context) {
        if (System.currentTimeMillis() - Store.lastShown(c) < 3 * 60000L) return   // at most once per 3 minutes
        trigger(c)
    }

    private fun remove(ctx: Context) {
        try {
            val r = root
            if (r != null) ctx.getSystemService(WindowManager::class.java).removeView(r)
        } catch (e: Exception) {
        }
        root = null
        panel = null
    }

    /** Returns false only if the overlay could not be added. */
    private fun showOverlay(ctx: Context): Boolean {
        if (root != null) {
            if (panel?.expired == true) remove(ctx) else return true
        }
        val cfg = Store.load(ctx)
        val model = Store.buildPopup(ctx, cfg)
        Alarms.schedule(ctx, cfg.repeat)
        if (model == null) return true
        Store.markShown(ctx)
        val hooks = object : Hooks {
            override fun onClose() { remove(ctx); Alarms.schedule(ctx, cfg.repeat) }
            override fun onSnooze() { remove(ctx); Alarms.schedule(ctx, cfg.snooze) }
            override fun onSettings() {
                remove(ctx)
                ctx.startActivity(Intent(ctx, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            override fun onExpire() { Alarms.schedule(ctx, cfg.repeat) }
        }
        val r = OverlayRoot(ctx) { hooks.onClose() }
        r.setBackgroundColor(Color.parseColor("#99000000"))
        r.isFocusable = true
        r.isFocusableInTouchMode = true
        val p = PopupPanel(ctx, cfg, model, hooks)
        val lp = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER)
        lp.setMargins(ctx.dp(14), ctx.dp(24), ctx.dp(14), ctx.dp(24))
        r.addView(p, lp)
        val wlp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT
        )
        return try {
            ctx.getSystemService(WindowManager::class.java).addView(r, wlp)
            r.requestFocus()
            root = r
            panel = p
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Fallback when the overlay permission is missing or the phone is locked: a heads-up notification. */
    fun notifyUser(ctx: Context) {
        val cfg = Store.load(ctx)
        Alarms.schedule(ctx, cfg.repeat)
        if (!Store.hasWork(ctx, cfg)) return
        ensureChannels(ctx)
        Store.markShown(ctx)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, PopupActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP), flags
        )
        val snooze = PendingIntent.getBroadcast(ctx, 1, Intent(ctx, AlarmReceiver::class.java).setAction("snooze"), flags)
        val names = Store.pendingNames(ctx, cfg).joinToString(", ")
        val n = Notification.Builder(ctx, CH)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Time for zikir")
            .setContentText(if (names.isEmpty()) "Tap to open" else names)
            .setContentIntent(open)
            .setFullScreenIntent(open, true)
            .setAutoCancel(true)
            .addAction(android.R.drawable.ic_media_pause, "Snooze", snooze)
            .build()
        ctx.getSystemService(NotificationManager::class.java).notify(2, n)
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action == "snooze") {
            c.getSystemService(NotificationManager::class.java).cancel(2)
            Alarms.schedule(c, Store.load(c).snooze)
        } else {
            Host.trigger(c)
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        c.startForegroundService(Intent(c, WatchService::class.java))
        Host.trigger(c)
    }
}

class WatchService : Service() {
    private val unlock = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = Host.onUnlock(c)
    }

    override fun onCreate() {
        super.onCreate()
        Host.ensureChannels(this)
        val n = Notification.Builder(this, Host.CH_QUIET)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Zikir Reminder is on")
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(1, n)
        val f = IntentFilter(Intent.ACTION_USER_PRESENT)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(unlock, f, Context.RECEIVER_NOT_EXPORTED)
        else registerReceiver(unlock, f)
    }

    override fun onStartCommand(i: Intent?, flags: Int, id: Int) = START_STICKY
    override fun onDestroy() {
        unregisterReceiver(unlock)
        super.onDestroy()
    }

    override fun onBind(i: Intent?): IBinder? = null
}

/** Full-screen version of the popup, used when "Display over other apps" is not allowed. */
class PopupActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val cfg = Store.load(this)
        val model = Store.buildPopup(this, cfg)
        if (model == null) {
            finish()
            return
        }
        Store.markShown(this)
        val app = applicationContext
        val hooks = object : Hooks {
            override fun onClose() { Alarms.schedule(app, cfg.repeat); finish() }
            override fun onSnooze() { Alarms.schedule(app, cfg.snooze); finish() }
            override fun onSettings() { startActivity(Intent(app, SettingsActivity::class.java)); finish() }
            override fun onExpire() { Alarms.schedule(app, cfg.repeat) }
        }
        val root = FrameLayout(this)
        root.setBackgroundColor(Color.parseColor("#99000000"))
        val lp = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER)
        lp.setMargins(dp(14), dp(24), dp(14), dp(24))
        root.addView(PopupPanel(this, cfg, model, hooks), lp)
        setContentView(root)
    }
}
