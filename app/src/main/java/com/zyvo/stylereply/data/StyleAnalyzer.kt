package com.zyvo.stylereply.data

import com.zyvo.stylereply.data.db.MessagePair
import com.zyvo.stylereply.data.db.StyleProfile
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

data class FewShotPair(val her: String, val my: String)

object StyleAnalyzer {

    fun analyze(pairs: List<MessagePair>, namesToMask: Set<String> = emptySet()): StyleProfile {
        val my = pairs.map { it.myReply }
        val her = pairs.map { it.herMessage }
        val avgMy = if (my.isEmpty()) 0.0 else my.map { it.length }.average()
        val avgHer = if (her.isEmpty()) 0.0 else her.map { it.length }.average()

        val emojiCounts = my.flatMap { extractEmojis(it) }
            .groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }
            .take(6).map { it.key }

        val myQ = if (my.isEmpty()) 0.0 else my.count { it.contains("?") }.toDouble() / my.size
        val herQ = if (her.isEmpty()) 0.0 else her.count { it.contains("?") }.toDouble() / her.size

        val ranked = pairs.map { pair ->
            val s = pairScore(pair)
            s to pair
        }.sortedByDescending { it.first }.map { it.second }

        val takeCount = ranked.size.coerceIn(0, 10).let { if (ranked.size >= 5) 10.coerceAtMost(ranked.size) else ranked.size }
        val best = ranked.take(takeCount).map { p ->
            FewShotPair(anonymize(p.herMessage, namesToMask), anonymize(p.myReply, namesToMask))
        }

        val arr = JSONArray()
        best.forEach { b -> arr.put(JSONObject().put("her", b.her).put("my", b.my)) }
        val emojiArr = JSONArray()
        emojiCounts.forEach { emojiArr.put(it) }

        return StyleProfile(
            pairCount = pairs.size,
            avgMyLength = avgMy.roundToInt().toDouble(),
            avgHerLength = avgHer.roundToInt().toDouble(),
            topEmojis = emojiArr.toString(),
            myQuestionRatio = myQ,
            herQuestionRatio = herQ,
            bestPairsJson = arr.toString()
        )
    }

    fun parseBestPairs(profile: StyleProfile): List<FewShotPair> = runCatching {
        val arr = JSONArray(profile.bestPairsJson)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            FewShotPair(o.optString("her"), o.optString("my"))
        }
    }.getOrDefault(emptyList())

    fun parseEmojis(profile: StyleProfile): List<String> = runCatching {
        val arr = JSONArray(profile.topEmojis)
        (0 until arr.length()).map { arr.getString(it) }
    }.getOrDefault(emptyList())

    /** Strips identifying data before anything is sent to the cloud. */
    fun anonymize(text: String, names: Set<String> = emptySet()): String {
        var s = text.trim()
        s = URL_REGEX.replace(s, "[ссылка]")
        s = EMAIL_REGEX.replace(s, "[почта]")
        s = PHONE_REGEX.replace(s, "[номер]")
        s = HANDLE_REGEX.replace(s, "[профиль]")
        for (name in names) {
            if (name.length >= 3) {
                s = s.replace(Regex(Regex.escape(name), RegexOption.IGNORE_CASE), "[имя]")
            }
        }
        s = NUMBER_REGEX.replace(s, "[число]")
        return s.replace(Regex("\\s{2,}"), " ").trim()
    }

    private fun pairScore(p: MessagePair): Double {
        val m = p.myReply
        val h = p.herMessage
        var score = 0.0
        if (m.length in 12..180) score += 3
        if (h.length in 5..220) score += 1
        if (extractEmojis(m).isNotEmpty()) score += 1
        if (h.contains("?")) score += 1
        if (m.contains("?")) score += 0.5
        if (URL_REGEX.containsMatchIn(m) || NUMBER_REGEX.containsMatchIn(m)) score -= 4
        if (m.length < 6) score -= 3
        if (m.length > 260) score -= 2
        return score
    }

    fun extractEmojis(text: String): List<String> {
        val out = mutableListOf<String>()
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            val ch = String(Character.toChars(cp))
            i += Character.charCount(cp)
            if (cp in 0x1F300..0x1FAFF || cp in 0x2600..0x27BF || cp in 0x1F1E6..0x1F1FF || cp == 0x2764) {
                out.add(ch)
            }
        }
        return out
    }

    private val URL_REGEX = Regex("https?://\\S+|www\\.\\S+", RegexOption.IGNORE_CASE)
    private val EMAIL_REGEX = Regex("[\\w.+-]+@[\\w-]+\\.[\\w.-]+")
    private val PHONE_REGEX = Regex("(?:\\+?\\d[\\d\\s()\\-]{7,}\\d)")
    private val HANDLE_REGEX = Regex("@[\\w.]{2,}")
    private val NUMBER_REGEX = Regex("\\b\\d{2,}\\b")
}
