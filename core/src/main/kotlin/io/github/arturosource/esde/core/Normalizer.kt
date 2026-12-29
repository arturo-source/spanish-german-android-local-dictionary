package io.github.arturosource.esde.core

import java.text.Normalizer as JavaNormalizer

/**
 * Turns whatever the user types into a search key: lower case, no accents, single spaces.
 *
 * It must behave exactly like `tools/dictionary/normalize.py`, which computed the keys stored in the
 * database. Both are tested against `normalization_vectors.json`.
 */
object Normalizer {
    fun key(text: String): String {
        if (text.isPlainKey()) return text
        val folded = buildString(text.length + 4) {
            for (c in text.lowercase()) when (c) {
                'ß' -> append("ss")
                'æ' -> append("ae")
                'œ' -> append("oe")
                'ø' -> append('o')
                'ł' -> append('l')
                'đ' -> append('d')
                else -> append(c)
            }
        }
        val out = StringBuilder(folded.length)
        var pendingSpace = false
        for (c in JavaNormalizer.normalize(folded, JavaNormalizer.Form.NFD)) {
            when {
                Character.getType(c) == Character.NON_SPACING_MARK.toInt() -> Unit
                c.isLetterOrDigit() -> {
                    if (pendingSpace && out.isNotEmpty()) out.append(' ')
                    pendingSpace = false
                    out.append(c)
                }
                else -> pendingSpace = true
            }
        }
        return out.toString()
    }

    /** Most keystrokes are plain a-z: skip the expensive Unicode work. */
    private fun String.isPlainKey() = all { it in 'a'..'z' }
}
