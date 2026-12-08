package app.zikirreminder

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.LinearLayout

class MainActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        startForegroundService(Intent(this, WatchService::class.java))
        Alarms.schedule(this, Store.load(this).repeat)
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun render() {
        val cfg = Store.load(this)
        page("Zikir Reminder", null) { body ->
            val s = Store.stats(this, cfg)
            val panel = LinearLayout(this)
            panel.orientation = LinearLayout.VERTICAL
            panel.background = box(Color.parseColor("#F2F2F2"), dp(14).toFloat(), dp(2))
            panel.setPadding(dp(16), dp(14), dp(16), dp(14))
            panel.addView(tv(s.message, 20f, true))
            val bar = BarView(this, Color.parseColor("#DDDDDD"), Color.BLACK)
            bar.setFraction(s.percent / 100f, true)
            val bl = LinearLayout.LayoutParams(MATCH, dp(10))
            bl.topMargin = dp(10)
            bl.bottomMargin = dp(8)
            panel.addView(bar, bl)
            panel.addView(tv("Current round: ${s.percent}%", 15f, false, MUTED))
            panel.addView(tv("Zikir done today: ${s.ticks}", 15f, false, MUTED))
            panel.addView(tv("Rounds today: ${s.roundsToday}   |   All-time rounds: ${s.roundsTotal}", 15f, false, MUTED))
            panel.addView(tv("Streak: ${s.streak} day(s)", 15f, false, MUTED))
            body.addView(panel)

            if (!Settings.canDrawOverlays(this)) {
                body.addView(section("One more step"))
                body.addView(tv("To show the popup when you unlock your phone, allow \"Display over other apps\" for this app.", 15f))
                body.addView(button("Allow popup on unlock", Color.BLACK, Color.WHITE, 16f) {
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                }, LinearLayout.LayoutParams(MATCH, dp(52)).also { it.topMargin = dp(8) })
            }

            body.addView(section("Menu"))
            val gap = { LinearLayout.LayoutParams(MATCH, dp(54)).also { it.topMargin = dp(8) } }
            body.addView(button("Show popup now", Color.BLACK, Color.WHITE, 17f) { Host.trigger(applicationContext) }, gap())
            body.addView(button("My Zikir", GREY, Color.BLACK, 17f) {
                startActivity(Intent(this, ZikirEditorActivity::class.java))
            }, gap())
            body.addView(button("Settings", GREY, Color.BLACK, 17f) {
                startActivity(Intent(this, SettingsActivity::class.java))
            }, gap())
        }
    }
}
