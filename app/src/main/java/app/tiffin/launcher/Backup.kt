package app.tiffin.launcher

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Everything Tiffin remembers, as one file the user keeps. Widgets are left out: Android ties them to one install. */
object Backup {
    private val skip = setOf("weather", "rates", "ratesTs", "drawerSpot", "counts", "feed", "feedTs", "recentPrompts", ApiKey.PREF)

    fun write(ctx: Context): String {
        val out = JSONObject()
        for ((k, v) in Store.get(ctx).sp.all) {
            if (k in skip || v == null) continue
            if (k == "items") { out.put(k, JSONArray().put("t").put(noWidgets(v.toString()))); continue }
            val (t, x) = when (v) {
                is Boolean -> "b" to v
                is Int -> "i" to v
                is Long -> "l" to v
                is Float -> "f" to v.toDouble()
                is Set<*> -> "s" to JSONArray(v.toList())
                else -> "t" to v.toString()
            }
            out.put(k, JSONArray().put(t).put(x))
        }
        return JSONObject().put("tiffin", 1).put("settings", out).toString(2)
    }

    private fun noWidgets(s: String): String = JSONArray(s).let { a ->
        JSONArray((0 until a.length()).map { a.getJSONObject(it) }.filter { it.optString("type") != "widget" }).toString()
    }

    /** Returns false, and changes nothing, when the text is not a Tiffin backup. */
    fun read(ctx: Context, text: String): Boolean {
        val store = Store.get(ctx)
        val e = store.sp.edit()
        try {
            val o = JSONObject(text)
            if (o.optInt("tiffin") != 1) return false
            val s = o.getJSONObject("settings")
            for (k in s.keys()) {
                if (k in skip) continue
                val a = s.getJSONArray(k)
                when (a.getString(0)) {
                    "b" -> e.putBoolean(k, a.getBoolean(1))
                    "i" -> e.putInt(k, a.getInt(1))
                    "l" -> e.putLong(k, a.getLong(1))
                    "f" -> e.putFloat(k, a.getDouble(1).toFloat())
                    "s" -> e.putStringSet(k, a.getJSONArray(1).let { j -> List(j.length()) { j.getString(it) }.toHashSet() })
                    "t" -> e.putString(k, a.getString(1))
                    else -> return false
                }
            }
        } catch (_: Exception) { return false }
        e.commit()
        store.reload()
        return true
    }
}

class BackupActivity : PageActivity() {
    override fun title() = "Backup"

    override fun fill(col: android.widget.LinearLayout) {
        card(col, null) {
            link("Save a backup", "Your layout, shelves, prompts and settings, as a file") {
                startActivityForResult(android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT).setType("application/json")
                    .addCategory(android.content.Intent.CATEGORY_OPENABLE).putExtra(android.content.Intent.EXTRA_TITLE, "tiffin-backup.json"), SAVE)
            }
            link("Restore a backup", "Replaces what is here now") {
                startActivityForResult(android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(android.content.Intent.CATEGORY_OPENABLE), OPEN)
            }
        }
        note(col, "Widgets have to be added again after a restore. Android ties them to one install.")
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(code: Int, result: Int, data: android.content.Intent?) {
        super.onActivityResult(code, result, data)
        val uri = data?.data ?: return
        if (result != RESULT_OK) return
        val said = try {
            if (code == SAVE) {
                contentResolver.openOutputStream(uri, "wt")!!.use { it.write(Backup.write(this).toByteArray()) }
                "Backup saved"
            } else {
                val s = contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
                if (Backup.read(this, s)) "Restored" else "That isn't a Tiffin backup"
            }
        } catch (_: Exception) { "That didn't work" }
        android.widget.Toast.makeText(this, said, android.widget.Toast.LENGTH_LONG).show()
    }

    private companion object { const val SAVE = 1; const val OPEN = 2 }
}
