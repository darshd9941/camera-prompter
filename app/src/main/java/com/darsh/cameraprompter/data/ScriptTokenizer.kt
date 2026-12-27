package com.darsh.cameraprompter.data

import kotlin.math.abs
import kotlin.math.min

data class ScriptToken(
    val index: Int,
    val raw: String,
    val normalized: String,
    val startChar: Int,
    val endChar: Int
)

class ScriptMatcher(scriptText: String) {
    val tokens: List<ScriptToken> = tokenize(scriptText)
    val wordCount: Int get() = tokens.size

    /**
     * Matches the latest spoken transcript (usually partial hypothesis from SpeechRecognizer)
     * against a forward-looking window around [currentIndex] and returns the best new word index.
     */
    fun matchSpokenText(spokenText: String, currentIndex: Int): Int {
        if (tokens.isEmpty()) return 0
        val spokenWords = spokenText
            .split(Regex("\\s+"))
            .map { normalizeWord(it) }
            .filter { it.isNotEmpty() }
        if (spokenWords.isEmpty()) return currentIndex

        // Inspect the tail of the spoken hypothesis (most recently uttered words)
        val tail = if (spokenWords.size > 8) spokenWords.takeLast(8) else spokenWords
        val start = currentIndex.coerceAtLeast(0)
        // Wide forward window so fast readers or batched ASR results never leave the prompter behind
        val end = (currentIndex + 30).coerceAtMost(tokens.lastIndex)

        var bestIndex = currentIndex
        var bestScore = 0.0

        for (i in start..end) {
            val target = tokens[i].normalized
            if (target.isEmpty()) continue

            // Try matching against any of the last 2 spoken words (handles trailing noise/filler)
            var singleScore = wordSimilarity(tail.last(), target)
            var matchedTailOffset = 0
            if (tail.size >= 2 && singleScore < 0.72) {
                val prevScore = wordSimilarity(tail[tail.size - 2], target)
                if (prevScore > singleScore) {
                    singleScore = prevScore
                    matchedTailOffset = 1
                }
            }

            // Bonus for matching preceding spoken words immediately before position i
            var contextScore = 0.0
            var matchedContext = 0
            val lastIdx = tail.size - 1 - matchedTailOffset
            val maxLookback = min(lastIdx, 3)
            for (k in 1..maxLookback) {
                val ti = i - k
                val si = lastIdx - k
                if (ti >= 0 && si >= 0) {
                    val sim = wordSimilarity(tail[si], tokens[ti].normalized)
                    if (sim >= 0.70) {
                        contextScore += sim
                        matchedContext++
                    }
                }
            }

            // Gentle jump penalty so common words don't leap way ahead, while fast reading stays locked on
            val distance = abs(i - currentIndex)
            val jumpPenalty = distance * 0.018

            val total = singleScore + contextScore * 0.70 - jumpPenalty
            val threshold = if (matchedContext > 0) 0.50 else 0.74
            if (singleScore >= 0.66 && total > bestScore && total >= threshold) {
                bestScore = total
                bestIndex = i
            }
        }

        return if (bestIndex >= currentIndex) bestIndex else currentIndex
    }

    companion object {
        private val WORD_REGEX = Regex("\\S+")
        private val NON_ALNUM = Regex("[^a-z0-9']")

        fun normalizeWord(word: String): String =
            word.lowercase().replace(NON_ALNUM, "").trim('\'')

        fun tokenize(text: String): List<ScriptToken> {
            val result = mutableListOf<ScriptToken>()
            var idx = 0
            for (match in WORD_REGEX.findAll(text)) {
                val raw = match.value
                val norm = normalizeWord(raw)
                result.add(
                    ScriptToken(
                        index = idx++,
                        raw = raw,
                        normalized = norm,
                        startChar = match.range.first,
                        endChar = match.range.last + 1
                    )
                )
            }
            return result
        }

        private fun wordSimilarity(a: String, b: String): Double {
            if (a == b) return 1.0
            if (a.isEmpty() || b.isEmpty()) return 0.0
            if (a.length >= 3 && b.length >= 3 && (a.startsWith(b) || b.startsWith(a))) {
                return 0.85
            }
            val maxLen = maxOf(a.length, b.length)
            if (abs(a.length - b.length) > 3 && maxLen > 4) return 0.0
            val dist = levenshtein(a, b)
            return (1.0 - dist.toDouble() / maxLen.toDouble()).coerceAtLeast(0.0)
        }

        private fun levenshtein(a: String, b: String): Int {
            val dp = IntArray(b.length + 1) { it }
            for (i in 1..a.length) {
                var prev = dp[0]
                dp[0] = i
                for (j in 1..b.length) {
                    val temp = dp[j]
                    val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                    dp[j] = minOf(dp[j] + 1, dp[j - 1] + 1, prev + cost)
                    prev = temp
                }
            }
            return dp[b.length]
        }
    }
}
