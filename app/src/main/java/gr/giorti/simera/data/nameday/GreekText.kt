package gr.giorti.simera.data.nameday

import java.text.Normalizer

/** Text helpers for matching Greek (and Greeklish) first names. */
object GreekText {

    /** Lower-case, accent-free, final sigma folded. "Γιώργος" -> "γιωργοσ". */
    fun plain(s: String): String {
        val decomposed = Normalizer.normalize(s.trim().lowercase(), Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{Mn}+"), "").replace('ς', 'σ')
    }

    private val latinDigraphs = listOf(
        "th" to "θ", "ch" to "χ", "kh" to "χ", "ps" to "ψ", "ks" to "ξ", "ph" to "φ",
        "ou" to "ου", "mp" to "μπ", "nt" to "ντ", "ts" to "τσ", "tz" to "τζ", "gk" to "γκ",
    )
    private val latinSingles = mapOf(
        'a' to "α", 'b' to "μπ", 'c' to "κ", 'd' to "δ", 'e' to "ε", 'f' to "φ", 'g' to "γ",
        'h' to "", 'i' to "ι", 'j' to "τζ", 'k' to "κ", 'l' to "λ", 'm' to "μ", 'n' to "ν",
        'o' to "ο", 'p' to "π", 'q' to "κ", 'r' to "ρ", 's' to "σ", 't' to "τ", 'u' to "ου",
        'v' to "β", 'w' to "ω", 'x' to "χ", 'y' to "ι", 'z' to "ζ",
    )

    /** Greeklish -> Greek letters (best effort). Greek input is returned unchanged. */
    private fun latinToGreek(s: String): String {
        if (s.none { it in 'a'..'z' }) return s
        val out = StringBuilder()
        var i = 0
        while (i < s.length) {
            val pair = if (i + 1 < s.length) s.substring(i, i + 2) else ""
            val digraph = latinDigraphs.firstOrNull { it.first == pair }
            if (digraph != null) {
                out.append(digraph.second)
                i += 2
            } else {
                out.append(latinSingles[s[i]] ?: s[i].toString())
                i++
            }
        }
        return out.toString()
    }

    /**
     * Phonetic key so spelling variants meet: "Ευαγγελία", "Evangelia" and "Εβανγκελια"
     * reduce to the same key. Used for suggestions only; the user confirms the match.
     */
    fun key(s: String): String {
        var k = latinToGreek(plain(s))
        k = k.replace("ει", "ι").replace("οι", "ι").replace("υι", "ι")
            .replace("αι", "ε").replace("αυ", "αβ").replace("ευ", "εβ")
            .replace("γγ", "νγ").replace("γκ", "νγ")
        k = k.map {
            when (it) {
                'η', 'υ' -> 'ι'
                'ω' -> 'ο'
                else -> it
            }
        }.joinToString("")
        // collapse doubled letters (Άννα / Ανα, Ρεβέκκα / Ρεβέκα)
        return k.replace(Regex("(.)\\1+"), "$1").filter { it.isLetter() }
    }

    /** Splits a full name into candidate first-name tokens, most likely first. */
    fun nameTokens(fullName: String): List<String> =
        fullName.split(Regex("[\\s,]+")).map { it.trim('.', '-', '(', ')') }.filter { it.length >= 2 }
}
