package com.renu.waexporter

import android.content.Context

/** number -> name (name may be blank). Kept in insertion order, stored locally only. */
class ContactStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("contacts", Context.MODE_PRIVATE)

    fun all(): LinkedHashMap<String, String> {
        val map = LinkedHashMap<String, String>()
        prefs.getString(KEY, "").orEmpty().lineSequence().filter { it.isNotBlank() }.forEach { line ->
            val parts = line.split('\t', limit = 2)
            map[parts[0]] = parts.getOrElse(1) { "" }
        }
        return map
    }

    private fun save(map: Map<String, String>) {
        val text = map.entries.joinToString("\n") { (n, name) ->
            n + "\t" + name.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ')
        }
        prefs.edit().putString(KEY, text).apply()
    }

    /** Adds numbers (with optional names). Returns how many numbers were new. */
    fun addAll(entries: List<Pair<String, String?>>): Int {
        if (entries.isEmpty()) return 0
        val map = all()
        var added = 0
        for ((number, name) in entries) {
            val existing = map[number]
            if (existing == null) { map[number] = name.orEmpty(); added++ }
            else if (existing.isBlank() && !name.isNullOrBlank()) map[number] = name
        }
        save(map)
        return added
    }

    fun setName(number: String, name: String) {
        val map = all()
        map[number] = name
        save(map)
    }

    /** The WhatsApp package the numbers were scanned from; "Get names" opens chats in the same app. */
    var sourcePackage: String?
        get() = prefs.getString(PKG_KEY, null)
        set(v) = prefs.edit().putString(PKG_KEY, v).apply()

    /** Numbers "Get names" has already opened, whether or not a name was found (so runs don't reopen them). */
    fun markTried(number: String) {
        val tried = triedNumbers().toMutableSet()
        if (tried.add(number)) prefs.edit().putStringSet(TRIED_KEY, tried).apply()
    }

    fun triedNumbers(): Set<String> = prefs.getStringSet(TRIED_KEY, emptySet()).orEmpty()

    /** Numbers still waiting for a name that "Get names" has not tried yet. */
    fun pendingNumbers(): List<String> {
        val tried = triedNumbers()
        return all().filter { it.value.isBlank() && it.key !in tried }.keys.toList()
    }

    fun count() = all().size
    fun pendingNames() = pendingNumbers().size
    fun clear() = prefs.edit().remove(KEY).remove(PKG_KEY).remove(TRIED_KEY).apply()

    companion object {
        private const val KEY = "entries"
        private const val PKG_KEY = "source_pkg"
        private const val TRIED_KEY = "tried"
    }
}
