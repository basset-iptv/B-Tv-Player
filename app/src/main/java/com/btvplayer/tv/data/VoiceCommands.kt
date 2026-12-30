package com.btvplayer.tv.data

/**
 * What a spoken phrase asks the app to do. Everything is matched locally, with no network call:
 * the assistant only acts on words it recognises and otherwise falls back to a normal search.
 */
sealed class VoiceCommand {
    /** One of: home, live, movies, series, sports, radio, settings. */
    data class OpenTab(val tab: String) : VoiceCommand()
    data class PlayChannel(val query: String) : VoiceCommand()
    data class Search(val query: String) : VoiceCommand()
    object Resume : VoiceCommand()
    object Stop : VoiceCommand()
    object Unknown : VoiceCommand()
}

object VoiceCommandParser {

    /** Arabic is written with and without hamza and with ة/ه mixed, so both sides are normalised. */
    private fun normalise(raw: String): String = raw
        .trim()
        .lowercase()
        .replace('\u064B', ' ').replace('\u064C', ' ').replace('\u064D', ' ')
        .replace('\u064E', ' ').replace('\u064F', ' ').replace('\u0650', ' ')
        .replace('\u0651', ' ').replace('\u0652', ' ')
        .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا')
        .replace('ة', 'ه').replace('ى', 'ي')
        .replace(Regex("\\s+"), " ")
        .trim()

    private val stopWords = listOf("وقف", "قفل", "اقفل", "بطل", "اطفي", "stop", "close", "exit")
    private val resumeWords = listOf("كمل", "استكمل", "اخر حاجه", "اخر حاجة", "continue", "resume", "last")
    private val playWords = listOf("شغل", "شغلي", "افتح قناه", "افتح قناة", "play", "open channel")
    private val searchWords = listOf("ابحث", "دور", "دورلي", "search", "find", "look for")

    private val tabs = listOf(
        listOf("الرئيسيه", "الرئيسية", "home") to "home",
        listOf("القنوات", "قنوات", "البث المباشر", "بث مباشر", "live") to "live",
        listOf("الافلام", "الأفلام", "افلام", "movies", "films") to "movies",
        listOf("المسلسلات", "مسلسلات", "series") to "series",
        listOf("الرياضه", "الرياضة", "ماتش", "مباريات", "sports", "matches") to "sports",
        listOf("الراديو", "راديو", "radio") to "radio",
        listOf("الاعدادات", "الإعدادات", "اعدادات", "settings") to "settings"
    )

    private fun stripPrefix(text: String, words: List<String>): String? {
        for (w in words) {
            val nw = normalise(w)
            if (text == nw) return ""
            if (text.startsWith("$nw ")) return text.removePrefix(nw).trim()
        }
        return null
    }

    fun parse(raw: String): VoiceCommand {
        val text = normalise(raw)
        if (text.isBlank()) return VoiceCommand.Unknown

        // "وقف" and "كمل" are short and unambiguous, so they win over everything else.
        if (stopWords.any { text == normalise(it) || text.startsWith(normalise(it) + " ") }) return VoiceCommand.Stop
        if (resumeWords.any { text == normalise(it) || text.startsWith(normalise(it) + " ") }) return VoiceCommand.Resume

        // A channel asked for by name: "شغل قناة MBC 1" or "افتح قناة دبي".
        val afterPlay = stripPrefix(text, playWords)
        if (afterPlay != null) {
            val cleaned = afterPlay
                .removePrefix("قناه ").removePrefix("قناة ").removePrefix("channel ")
                .trim()
            if (cleaned.isNotBlank()) return VoiceCommand.PlayChannel(cleaned)
        }

        val afterSearch = stripPrefix(text, searchWords)
        if (afterSearch != null && afterSearch.isNotBlank()) return VoiceCommand.Search(afterSearch)

        // A tab, with or without "روح/افتح" in front.
        val tabText = text
            .removePrefix("روح ").removePrefix("افتح ").removePrefix("open ").removePrefix("go to ")
            .removePrefix("وديني ").trim()
        for ((words, tab) in tabs) {
            if (words.any { normalise(it) == tabText || tabText.startsWith(normalise(it) + " ") }) {
                return VoiceCommand.OpenTab(tab)
            }
        }

        return VoiceCommand.Search(text)
    }
}
