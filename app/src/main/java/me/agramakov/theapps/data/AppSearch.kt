package me.agramakov.theapps.data

import java.text.Normalizer

/** Search index over app names. Build it off the main thread; [find] is cheap enough to run per keystroke. */
class AppSearch(apps: List<AppEntry>) {
    private class Entry(val app: AppEntry, val words: List<String>) {
        /** The name without spaces, starting from each word: "Google Play" -> "googleplay", "play". */
        val tails = words.indices.map { words.drop(it).joinToString("") }
        val initials = words.joinToString("") { it.take(1) }
    }

    private val toWords = Words()
    private val entries = apps.map { Entry(it, toWords(it.label)) }

    /** Best match first. [recent] (app ids, newest first) breaks ties between equally good matches. */
    fun find(query: String, recent: List<String>, idOf: (AppEntry) -> String): List<AppEntry> {
        val words = toWords(query)
        val q = words.joinToString("")
        if (q.isEmpty()) return emptyList()
        val recency = recent.withIndex().associate { it.value to it.index }
        return entries
            .mapNotNull { e -> score(e, q, words)?.let { it to e.app } }
            .sortedWith(compareBy({ it.first }, { recency[idOf(it.second)] ?: Int.MAX_VALUE }, { it.second.label.lowercase() }))
            .map { it.second }
    }

    private fun score(e: Entry, q: String, words: List<String>): Int? = when {
        e.tails.firstOrNull()?.startsWith(q) == true -> 0
        e.tails.any { it.startsWith(q) } -> 1
        q.length >= 2 && e.initials.startsWith(q) -> 2
        words.size > 1 && words.all { w -> e.words.any { it.startsWith(w) } } -> 2
        e.tails.firstOrNull()?.contains(q) == true -> 3
        else -> null
    }

    /** Lower-case plain-Latin words, so "kosik" finds "Košík" and, on Android 10+, Latin letters find Cyrillic names. */
    private class Words : (String) -> List<String> {
        private val latin: Any? = if (android.os.Build.VERSION.SDK_INT >= 29)
            runCatching { android.icu.text.Transliterator.getInstance("Any-Latin; Latin-ASCII") }.getOrNull() else null

        override fun invoke(text: String): List<String> {
            val ascii = if (android.os.Build.VERSION.SDK_INT >= 29 && latin is android.icu.text.Transliterator)
                synchronized(latin) { latin.transliterate(text) } else text
            return Normalizer.normalize(ascii, Normalizer.Form.NFD)
                .replace(Marks, "")
                .lowercase()
                .split(Separators)
                .filter { it.isNotEmpty() }
        }
    }

    private companion object {
        // apostrophes are dropped too: transliteration writes the Russian soft sign as one
        val Marks = Regex("[\\p{Mn}'’ʹʺ\"]")
        val Separators = Regex("[^\\p{L}\\p{N}]+")
    }
}
