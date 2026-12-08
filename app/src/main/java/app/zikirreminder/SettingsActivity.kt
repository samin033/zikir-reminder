package app.zikirreminder

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast

class SettingsActivity : Activity() {
    private fun field(body: LinearLayout, label: String, v: Int): EditText {
        body.addView(tv(label, 15f, false, MUTED))
        val e = edit(v.toString(), number = true)
        body.addView(e)
        return e
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val cfg = Store.load(this)
        lateinit var popup: EditText
        lateinit var morning: EditText
        lateinit var evening: EditText
        lateinit var repeat: EditText
        lateinit var snooze: EditText
        lateinit var show: EditText
        lateinit var sound: CheckBox
        lateinit var again: CheckBox

        val bar = LinearLayout(this)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.setPadding(dp(12), dp(8), dp(12), dp(12))
        fun n(e: EditText, d: Int, min: Int): Int = e.text.toString().trim().toIntOrNull()?.coerceAtLeast(min) ?: d
        val lp = { LinearLayout.LayoutParams(0, dp(50), 1f).also { it.setMargins(dp(4), 0, dp(4), 0) } }
        bar.addView(button("Cancel", GREY, Color.BLACK, 16f) { finish() }, lp())
        bar.addView(button("Save", Color.BLACK, Color.WHITE, 16f) {
            cfg.popup = n(popup, cfg.popup, 1)
            cfg.morning = n(morning, cfg.morning, 1)
            cfg.evening = n(evening, cfg.evening, 1)
            cfg.repeat = n(repeat, cfg.repeat, 1)
            cfg.snooze = n(snooze, cfg.snooze, 1)
            cfg.show = n(show, cfg.show, 1)
            cfg.sound = sound.isChecked
            cfg.repeatWhenDone = again.isChecked
            Store.save(this, cfg)
            Alarms.schedule(this, cfg.repeat)
            Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show()
            finish()
        }, lp())

        page("Settings", bar) { body ->
            body.addView(section("Popup time"))
            popup = field(body, "Normal popup stays for (minutes)", cfg.popup)
            morning = field(body, "Popup with morning zikir stays for (minutes)", cfg.morning)
            evening = field(body, "Popup with evening zikir stays for (minutes)", cfg.evening)
            body.addView(section("Reminders"))
            repeat = field(body, "Remind again after (minutes)", cfg.repeat)
            snooze = field(body, "Snooze for (minutes)", cfg.snooze)
            show = field(body, "How many zikir to show each time", cfg.show)
            again = CheckBox(this)
            again.text = "When all are done, start a new round and keep reminding"
            again.isChecked = cfg.repeatWhenDone
            body.addView(again)
            sound = CheckBox(this)
            sound.text = "Play a soft sound when a zikir is completed"
            sound.isChecked = cfg.sound
            body.addView(sound)

            body.addView(section("Phone setup"))
            body.addView(tv("The popup on unlock needs \"Display over other apps\". For reliable reminders also set Battery to Unrestricted.", 14f, false, MUTED))
            val gap = { LinearLayout.LayoutParams(MATCH, dp(50)).also { it.topMargin = dp(8) } }
            body.addView(button("Allow popup on unlock", GREY, Color.BLACK, 15f) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            }, gap())
            body.addView(button("Open app settings (battery)", GREY, Color.BLACK, 15f) {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            }, gap())
        }
    }
}
