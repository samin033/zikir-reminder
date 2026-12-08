package app.zikirreminder

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.Toast

class ItemRef(val view: View, val name: EditText, val target: EditText)
class ZRef(
    val view: View, val name: EditText, val target: EditText, val window: Spinner, val pinned: CheckBox,
    val fri: EditText, val part: EditText, val items: MutableList<ItemRef>
)

class ZikirEditorActivity : Activity() {
    private val refs = mutableListOf<ZRef>()
    private lateinit var list: LinearLayout
    private val windows = listOf("any", "morning", "evening")
    private val windowNames = listOf("Any time", "Morning (5 AM to noon)", "Evening (after 4 PM)")

    private fun num(e: EditText, d: Int, min: Int): Int = e.text.toString().trim().toIntOrNull()?.coerceAtLeast(min) ?: d

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val cfg = Store.load(this)
        val bar = LinearLayout(this)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.setPadding(dp(12), dp(8), dp(12), dp(12))
        val lp = { LinearLayout.LayoutParams(0, dp(50), 1f).also { it.setMargins(dp(4), 0, dp(4), 0) } }
        bar.addView(button("+ Add zikir", GREY, Color.BLACK, 15f) { addCard(Z("", 33)) }, lp())
        bar.addView(button("Save", Color.BLACK, Color.WHITE, 16f) { save(cfg) }, lp())
        page("My Zikir", bar) { body ->
            list = body
            body.addView(tv("Count = how many per day. Tap + Add item to tick items one by one inside a zikir (its own count is then ignored).", 13f, false, MUTED))
            for (z in cfg.zikir) addCard(z)
        }
    }

    private fun save(cfg: Cfg) {
        val out = mutableListOf<Z>()
        for (r in refs) {
            val n = r.name.text.toString().trim()
            if (n.isEmpty()) continue
            val items = mutableListOf<Item>()
            for (ir in r.items) {
                val iname = ir.name.text.toString().trim()
                if (iname.isNotEmpty()) items.add(Item(iname, num(ir.target, 1, 1)))
            }
            out.add(Z(n, num(r.target, 1, 1), windows[r.window.selectedItemPosition], r.pinned.isChecked,
                num(r.fri, 0, 0), num(r.part, 0, 0), items))
        }
        cfg.zikir = out
        Store.save(this, cfg)
        Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun addCard(z: Z) {
        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.background = box(Color.WHITE, dp(14).toFloat(), dp(2))
        card.setPadding(dp(12), dp(10), dp(12), dp(12))
        val name = edit(z.name, "Zikir name")
        name.textSize = 18f
        card.addView(name)

        val row1 = LinearLayout(this)
        row1.orientation = LinearLayout.HORIZONTAL
        val target = edit(z.target.toString(), "Count", true)
        row1.addView(tv("Count per day:", 14f, false, MUTED))
        row1.addView(target, LinearLayout.LayoutParams(dp(80), WRAP))
        card.addView(row1)

        val sp = Spinner(this)
        sp.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, windowNames)
        sp.setSelection(maxOf(0, windows.indexOf(z.window)))
        card.addView(sp)

        val pinned = CheckBox(this)
        pinned.text = "Always show in every popup"
        pinned.isChecked = z.pinned
        card.addView(pinned)

        val row2 = LinearLayout(this)
        row2.orientation = LinearLayout.HORIZONTAL
        val fri = edit(if (z.fri > 0) z.fri.toString() else "", "none", true)
        val part = edit(if (z.part > 0) z.part.toString() else "", "none", true)
        row2.addView(tv("Friday count:", 14f, false, MUTED))
        row2.addView(fri, LinearLayout.LayoutParams(dp(70), WRAP))
        row2.addView(tv("  Parts of:", 14f, false, MUTED))
        row2.addView(part, LinearLayout.LayoutParams(dp(70), WRAP))
        card.addView(row2)
        card.addView(tv("Parts of = show that many at each popup until the day's total is done (replaces Always).", 12f, false, MUTED))

        val itemsBox = LinearLayout(this)
        itemsBox.orientation = LinearLayout.VERTICAL
        card.addView(itemsBox)
        val ref = ZRef(card, name, target, sp, pinned, fri, part, mutableListOf())

        fun addItem(i: Item) {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.addView(tv("  ↳", 16f))
            val iname = edit(i.name, "Item name")
            val itarget = edit(i.target.toString(), "x", true)
            val ir = ItemRef(row, iname, itarget)
            row.addView(iname, LinearLayout.LayoutParams(0, WRAP, 1f))
            row.addView(itarget, LinearLayout.LayoutParams(dp(64), WRAP))
            row.addView(button("✕", GREY, Color.BLACK, 14f) {
                itemsBox.removeView(row)
                ref.items.remove(ir)
            }, LinearLayout.LayoutParams(dp(44), dp(44)))
            itemsBox.addView(row)
            ref.items.add(ir)
        }
        for (i in z.items) addItem(i)

        val actions = LinearLayout(this)
        actions.orientation = LinearLayout.HORIZONTAL
        val al = { LinearLayout.LayoutParams(0, dp(44), 1f).also { it.setMargins(dp(3), dp(8), dp(3), 0) } }
        actions.addView(button("+ Add item", GREY, Color.BLACK, 14f) { addItem(Item("", 1)) }, al())
        actions.addView(button("Remove zikir", GREY, Color.BLACK, 14f) {
            list.removeView(card)
            refs.remove(ref)
        }, al())
        card.addView(actions)

        val lp = LinearLayout.LayoutParams(MATCH, WRAP)
        lp.topMargin = dp(10)
        list.addView(card, lp)
        refs.add(ref)
    }
}
