package nickrout.lenslauncher.data.apps

import java.text.Normalizer

/** Finds apps by name, as search on home does. */
object AppSearch {

    /**
     * The [items] whose [label] matches [query], best first: names that start with it, then names with a word that
     * does, then names that contain it anywhere. Each group keeps the order of [items]. Case and accents are ignored,
     * so "cafe" finds "Café". A blank query matches everything, in order.
     */
    fun <T> rank(items: List<T>, query: String, label: (T) -> String): List<T> {
        val q = fold(query.trim())
        if (q.isEmpty()) return items
        val starts = mutableListOf<T>()
        val wordStarts = mutableListOf<T>()
        val contains = mutableListOf<T>()
        for (item in items) {
            val name = fold(label(item))
            when {
                name.startsWith(q) -> starts += item
                WORD_BREAK.split(name).any { it.startsWith(q) } -> wordStarts += item
                q in name -> contains += item
            }
        }
        return starts + wordStarts + contains
    }

    /** [text] in lowercase without accents. */
    private fun fold(text: String): String =
        MARKS.replace(Normalizer.normalize(text, Normalizer.Form.NFD), "").lowercase()

    private val MARKS = Regex("\\p{Mn}+")
    private val WORD_BREAK = Regex("[^\\p{L}\\p{N}]+")
}
