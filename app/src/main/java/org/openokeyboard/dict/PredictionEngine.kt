package org.openokeyboard.dict

import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

data class KeyPoint(val x: Float, val y: Float)

data class Suggestion(
    val word: String,
    val score: Int,
    val isCorrection: Boolean = false,
    val isUserWord: Boolean = false,
)

class PredictionEngine {

    private val dictFreq = LinkedHashMap<String, Int>()
    private val userWords = LinkedHashMap<String, Int>()
    private val bigrams = LinkedHashMap<String, MutableMap<String, Int>>()

    private val defaultBigrams: Map<String, List<String>> = mapOf(
        "i" to listOf("am", "will", "have", "think", "want", "need", "know", "like", "love", "just"),
        "you" to listOf("are", "can", "will", "have", "know", "want", "need", "should"),
        "thank" to listOf("you", "god"),
        "thanks" to listOf("for", "a", "so", "again"),
        "good" to listOf("morning", "night", "evening", "afternoon", "job", "idea", "luck"),
        "how" to listOf("are", "is", "do", "to", "much", "many", "about"),
        "what" to listOf("is", "are", "do", "time", "about", "you"),
        "where" to listOf("is", "are", "do", "can", "to"),
        "when" to listOf("is", "are", "will", "you", "we"),
        "please" to listOf("send", "let", "check", "help", "call", "share", "wait"),
        "let" to listOf("me", "us"),
        "on" to listOf("the", "my", "your", "time"),
        "in" to listOf("the", "a", "my", "India"),
        "to" to listOf("the", "be", "do", "get", "see", "go", "make", "you", "me"),
        "of" to listOf("the", "course", "all", "this", "my"),
        "have" to listOf("a", "to", "been", "not", "you"),
        "do" to listOf("you", "not", "it", "this"),
        "it" to listOf("is", "was", "will", "would"),
        "see" to listOf("you", "the", "if", "it"),
        "at" to listOf("the", "home", "work", "least"),
        "for" to listOf("the", "you", "me", "a", "your"),
        "is" to listOf("a", "the", "not", "it", "this"),
        "are" to listOf("you", "we", "the", "they"),
        "can" to listOf("you", "I", "we", "be", "not"),
        "will" to listOf("be", "do", "send", "call", "let", "you"),
        "my" to listOf("name", "phone", "home", "work", "friend", "app"),
        "happy" to listOf("birthday", "new", "to", "for"),
        "sorry" to listOf("for", "about", "I", "to"),
        "no" to listOf("problem", "worries", "way", "more"),
        "yes" to listOf("please", "I", "it", "sure"),
        "go" to listOf("to", "home", "ahead", "back"),
    )

    fun loadWordList(lines: Sequence<String>) {
        dictFreq.clear()
        var rank = 0
        for (raw in lines) {
            val w = raw.trim()
            if (w.isEmpty() || w.startsWith("#")) continue
            val parts = w.split('\t', ' ', limit = 2)
            val word = parts[0].trim()
            if (word.isEmpty()) continue
            val freq = if (parts.size == 2) {
                parts[1].trim().toIntOrNull() ?: (10000 - rank * 3).coerceAtLeast(10)
            } else {
                (10000 - rank * 3).coerceAtLeast(10)
            }
            if (!dictFreq.containsKey(word.lowercase())) {
                dictFreq[word.lowercase()] = freq
            }
            rank++
        }
    }

    fun isKnownWord(word: String): Boolean {
        val lower = word.lowercase()
        return userWords.containsKey(lower) || dictFreq.containsKey(lower)
    }

    fun learnWord(word: String, prevWord: String? = null, saveNew: Boolean = true) {
        val clean = word.trim()
        if (clean.length < 2 || !clean.all { it.isLetter() || it == '\'' }) return
        val lower = clean.lowercase()
        if (saveNew || dictFreq.containsKey(lower) || userWords.containsKey(lower)) {
            userWords[lower] = (userWords[lower] ?: 0) + 1
        }
        if (!prevWord.isNullOrBlank()) {
            val pLower = prevWord.trim().lowercase()
            if (pLower.isNotEmpty() && pLower.all { it.isLetter() || it == '\'' }) {
                val map = bigrams.getOrPut(pLower) { LinkedHashMap() }
                map[lower] = (map[lower] ?: 0) + 1
                // Bound memory per predecessor
                if (map.size > 32) {
                    val minKey = map.entries.minByOrNull { it.value }?.key
                    if (minKey != null) map.remove(minKey)
                }
            }
        }
    }

    fun removeUserWord(word: String) {
        userWords.remove(word.trim().lowercase())
    }

    fun predictNext(prevWord: String, limit: Int = 8): List<Suggestion> {
        val key = prevWord.trim().lowercase()
        val results = mutableListOf<Suggestion>()
        val seen = HashSet<String>()

        bigrams[key]?.entries
            ?.sortedByDescending { it.value }
            ?.forEach { (w, count) ->
                if (seen.add(w)) results += Suggestion(w, 5000 + count * 100, isUserWord = true)
            }
        defaultBigrams[key]?.forEach { w ->
            if (seen.add(w.lowercase())) results += Suggestion(w, 3000)
        }
        return results.take(limit)
    }

    fun suggest(
        typed: String,
        limit: Int = 8,
        vowelOptional: Boolean = false,
        guessMissingLetters: Boolean = true,
        autoCorrect: Boolean = true,
    ): List<Suggestion> {
        if (typed.isEmpty()) return emptyList()
        val lower = typed.lowercase()
        val hasDigits = typed.any { it.isDigit() }
        if (hasDigits) return emptyList()

        val candidates = LinkedHashMap<String, Suggestion>()

        fun offer(word: String, score: Int, isCorrection: Boolean, isUser: Boolean) {
            val existing = candidates[word]
            if (existing == null || score > existing.score) {
                candidates[word] = Suggestion(
                    word = applyCase(word, typed),
                    score = score,
                    isCorrection = isCorrection,
                    isUserWord = isUser,
                )
            }
        }

        val sources = buildList {
            userWords.forEach { (w, count) -> add(Triple(w, 12000 + count * 300, true)) }
            dictFreq.forEach { (w, freq) -> add(Triple(w, freq, false)) }
        }

        val exactKnown = isKnownWord(typed)
        if (lower == "i") {
            offer("I", 25000, isCorrection = autoCorrect, isUser = false)
        }

        val typedNoVowels = if (vowelOptional) stripVowels(lower) else ""

        for ((word, baseFreq, isUser) in sources) {
            if (word == lower) {
                offer(word, baseFreq + 15000, isCorrection = false, isUser = isUser)
                continue
            }
            if (word.startsWith(lower)) {
                val lenPenalty = (word.length - lower.length) * 350
                offer(word, baseFreq + 9000 - lenPenalty, isCorrection = false, isUser = isUser)
                continue
            }
            if (lower.length >= 2 && abs(word.length - lower.length) <= 2) {
                val maxDist = if (lower.length <= 4) 1 else 2
                val dist = damerauLevenshtein(lower, word, maxDist)
                if (dist <= maxDist) {
                    val penalty = dist * 4200
                    offer(
                        word,
                        baseFreq + 7000 - penalty,
                        isCorrection = autoCorrect && !exactKnown && dist == 1,
                        isUser = isUser,
                    )
                    continue
                }
            }
            if (vowelOptional && lower.length >= 3 && word.first() == lower.first() && word.length >= lower.length) {
                if (stripVowels(word) == typedNoVowels || (typedNoVowels.length >= 3 && isSubsequence(typedNoVowels, stripVowels(word)))) {
                    val diff = (word.length - lower.length) * 400
                    offer(word, baseFreq + 3000 - diff, isCorrection = false, isUser = isUser)
                    continue
                }
            }
            if (guessMissingLetters && lower.length >= 3 && word.first() == lower.first() && word.length > lower.length && word.length - lower.length <= 5) {
                if (isSubsequence(lower, word)) {
                    val diff = (word.length - lower.length) * 700
                    offer(word, baseFreq + 2200 - diff, isCorrection = false, isUser = isUser)
                }
            }
        }

        return candidates.values
            .sortedByDescending { it.score }
            .take(limit)
    }

    /**
     * Spatial glide/swipe typing matcher: compares the touch trajectory against
     * each dictionary word's ideal key path on the current keyboard layout.
     */
    fun predictSwipe(
        path: List<KeyPoint>,
        keyCenters: Map<Char, KeyPoint>,
        limit: Int = 6,
    ): List<Suggestion> {
        if (path.size < 2 || keyCenters.isEmpty()) return emptyList()
        val startPt = path.first()
        val endPt = path.last()
        val sampled = resamplePath(path, 24)
        val keyXs = keyCenters.values.map { it.x }
        val keyWidth = if (keyXs.size >= 2) {
            ((keyXs.max() - keyXs.min()) / 9f).coerceAtLeast(18f)
        } else {
            40f
        }
        val endTolerance = keyWidth * 1.9f

        val startChars = keyCenters.entries
            .filter { hypot(it.value.x - startPt.x, it.value.y - startPt.y) <= endTolerance }
            .map { it.key }
            .toSet()
        val endChars = keyCenters.entries
            .filter { hypot(it.value.x - endPt.x, it.value.y - endPt.y) <= endTolerance }
            .map { it.key }
            .toSet()

        if (startChars.isEmpty() || endChars.isEmpty()) return emptyList()

        val scored = mutableListOf<Suggestion>()
        val allWords = LinkedHashMap<String, Int>()
        userWords.forEach { (w, c) -> allWords[w] = 11000 + c * 300 }
        dictFreq.forEach { (w, f) -> if (!allWords.containsKey(w)) allWords[w] = f }

        for ((word, freq) in allWords) {
            if (word.length < 2) continue
            if (word.first() !in startChars || word.last() !in endChars) continue
            val wordPts = word.mapNotNull { keyCenters[it] }
            if (wordPts.size != word.length) continue

            // Forward greedy alignment cost from word letters onto sampled gesture path
            var pathIdx = 0
            var totalDist = 0f
            var matched = true
            for (k in wordPts.indices) {
                val target = wordPts[k]
                var bestIdx = pathIdx
                var bestD = Float.MAX_VALUE
                val lookAhead = min(sampled.size - 1, pathIdx + 10)
                for (j in pathIdx..lookAhead) {
                    val d = hypot(sampled[j].x - target.x, sampled[j].y - target.y)
                    if (d < bestD) {
                        bestD = d
                        bestIdx = j
                    }
                }
                if (bestD > keyWidth * 2.3f) {
                    matched = false
                    break
                }
                totalDist += bestD
                pathIdx = bestIdx
            }
            if (!matched) continue

            // Also ensure end point matches tightly
            val endD = hypot(endPt.x - wordPts.last().x, endPt.y - wordPts.last().y)
            val startD = hypot(startPt.x - wordPts.first().x, startPt.y - wordPts.first().y)
            val avgDist = totalDist / word.length
            val normalizedErr = (avgDist + (startD + endD) * 0.6f) / keyWidth
            val score = (20000 - (normalizedErr * 6500f).toInt() + freq / 2)
            scored += Suggestion(word, score, isCorrection = false)
        }

        return scored.sortedByDescending { it.score }.take(limit)
    }

    private fun resamplePath(points: List<KeyPoint>, count: Int): List<KeyPoint> {
        if (points.size <= 2) return points
        val dists = FloatArray(points.size)
        for (i in 1 until points.size) {
            dists[i] = dists[i - 1] + hypot(points[i].x - points[i - 1].x, points[i].y - points[i - 1].y)
        }
        val total = dists.last()
        if (total <= 1e-3f) return listOf(points.first())
        val out = ArrayList<KeyPoint>(count)
        var seg = 0
        for (i in 0 until count) {
            val target = total * i / (count - 1).coerceAtLeast(1)
            while (seg < points.size - 2 && dists[seg + 1] < target) seg++
            val segLen = (dists[seg + 1] - dists[seg]).coerceAtLeast(1e-4f)
            val t = ((target - dists[seg]) / segLen).coerceIn(0f, 1f)
            out += KeyPoint(
                points[seg].x + (points[seg + 1].x - points[seg].x) * t,
                points[seg].y + (points[seg + 1].y - points[seg].y) * t,
            )
        }
        return out
    }

    private fun stripVowels(s: String): String = buildString {
        s.forEachIndexed { idx, ch ->
            if (idx == 0 || ch !in "aeiou") append(ch)
        }
    }

    private fun isSubsequence(needle: String, haystack: String): Boolean {
        var i = 0
        for (ch in haystack) {
            if (i < needle.length && ch == needle[i]) i++
            if (i == needle.length) return true
        }
        return i == needle.length
    }

    private fun damerauLevenshtein(a: String, b: String, limit: Int): Int {
        val m = a.length
        val n = b.length
        if (abs(m - n) > limit) return limit + 1
        val dp = Array(m + 1) { IntArray(n + 1) }
        for (i in 0..m) dp[i][0] = i
        for (j in 0..n) dp[0][j] = j
        for (i in 1..m) {
            var rowMin = Int.MAX_VALUE
            for (j in 1..n) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                var v = min(min(dp[i - 1][j] + 1, dp[i][j - 1] + 1), dp[i - 1][j - 1] + cost)
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                    v = min(v, dp[i - 2][j - 2] + 1)
                }
                dp[i][j] = v
                if (v < rowMin) rowMin = v
            }
            if (rowMin > limit) return limit + 1
        }
        return dp[m][n]
    }

    private fun applyCase(candidate: String, typed: String): String = when {
        typed.length > 1 && typed.all { it.isUpperCase() } -> candidate.uppercase()
        typed.firstOrNull()?.isUpperCase() == true ->
            candidate.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        else -> candidate
    }

    fun exportUserDataJson(): String {
        val uw = JSONObject()
        userWords.forEach { (k, v) -> uw.put(k, v) }
        val bg = JSONObject()
        bigrams.forEach { (k, map) ->
            val inner = JSONObject()
            map.forEach { (w, c) -> inner.put(w, c) }
            bg.put(k, inner)
        }
        return JSONObject().put("userWords", uw).put("bigrams", bg).toString()
    }

    fun importUserDataJson(json: String?) {
        userWords.clear()
        bigrams.clear()
        if (json.isNullOrBlank()) return
        runCatching {
            val root = JSONObject(json)
            val uw = root.optJSONObject("userWords")
            uw?.keys()?.forEach { k -> userWords[k] = uw.optInt(k, 1) }
            val bg = root.optJSONObject("bigrams")
            bg?.keys()?.forEach { k ->
                val inner = bg.optJSONObject(k) ?: return@forEach
                val map = LinkedHashMap<String, Int>()
                inner.keys().forEach { w -> map[w] = inner.optInt(w, 1) }
                bigrams[k] = map
            }
        }
    }
}
