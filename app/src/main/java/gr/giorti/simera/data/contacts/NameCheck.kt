package gr.giorti.simera.data.contacts

import gr.giorti.simera.data.nameday.GreekText
import gr.giorti.simera.data.nameday.NamedayRepository

/**
 * Decides whether a phone contact's name looks like a real person's name.
 * "Μαμά", "Μπαμπάς", "Γιαγιά", "Αγάπη μου ❤️", "Δουλειά" or "Ταξί" don't, so they get flagged
 * for the user to write the real name (otherwise their nameday can't be found).
 */
class NameCheck(private val namedays: NamedayRepository) {

    fun needsReview(name: String): Boolean {
        if (isOnlyNicknames(name)) return true
        return namedays.matchesFor(name).isEmpty() && !namedays.hasNoNameday(name)
    }

    companion object {
        /** Family/relationship words and generic labels (accent-free, lower-case, Greek and Greeklish). */
        private val GENERIC = setOf(
            // family
            "μαμα", "μανα", "μανουλα", "μαμακα", "μητερα", "μπαμπας", "μπαμπα", "μπαμπακασ", "πατερασ",
            "γιαγια", "παππουσ", "παπουσ", "θεια", "θειοσ", "θειο", "νονοσ", "νονα", "νουνοσ", "νουνα",
            "αδερφοσ", "αδελφοσ", "αδερφη", "αδελφη", "αδερφουλα", "αδερφουλη", "ξαδερφοσ", "ξαδελφοσ",
            "ξαδερφη", "ξαδελφη", "ανιψιοσ", "ανιψια", "εγγονοσ", "εγγονη", "κουμπαροσ", "κουμπαρα",
            "πεθερα", "πεθεροσ", "γαμπροσ", "νυφη", "συζυγοσ", "γυναικα", "αντρασ", "αντρουλησ",
            "γιοσ", "παιδι",
            // affection (not Αγάπη / Ζωή / Κόρη: those are real names, caught by POSSESSIVES instead)
            "αγαπουλα", "αγαπημενοσ", "αγαπημενη", "μωρο", "μωρακι", "καρδια", "καρδουλα",
            "ψυχη", "κουκλα", "κουκλοσ", "φιλοσ", "φιλη", "κολλητοσ", "κολλητη",
            // places / services
            "σπιτι", "δουλεια", "γραφειο", "ταξι", "γιατροσ", "οδοντιατροσ", "υδραυλικοσ", "ηλεκτρολογοσ",
            "κομμωτηριο", "πιτσα", "τραπεζα", "σχολειο",
            // possessives and fillers
            "μου", "μασ", "του", "τησ", "ο", "η", "το", "my", "the",
            // Greeklish / English
            "mom", "mum", "mother", "mommy", "mama", "mamma", "mana", "dad", "daddy", "father", "papa",
            "babas", "mpampas", "baba", "mpampa", "giagia", "yiayia", "pappous", "papous", "theia",
            "thia", "theios", "thios", "nonos", "nona", "brother", "sister", "bro", "sis", "aderfos",
            "aderfi", "wife", "husband", "love", "babe", "baby", "honey", "home", "work", "office",
            "taxi", "doctor", "me",
        )

        /** "Αγάπη μου", "Ζωή μου", "my love": a possessive means a nickname, even if a word is a real name. */
        private val POSSESSIVES = setOf("μου", "my")

        /** True when the name has no real name in it: only generic words, emoji, digits or symbols. */
        fun isOnlyNicknames(name: String): Boolean {
            val words = name.split(Regex("[^\\p{L}]+")).filter { it.isNotEmpty() }.map { GreekText.plain(it) }
            if (words.isEmpty()) return true
            return words.any { it in POSSESSIVES } || words.all { it in GENERIC }
        }
    }
}
