package de.kleinski.greek4geeks.domain.usecase

data class WordMatch(
    val expectedWord: String,
    val matched: Boolean
)

data class SpeechEvaluation(
    val targetText: String,
    val recognizedText: String,
    val wordMatches: List<WordMatch>,
    val score: Float,
    val passed: Boolean
)

/**
 * Pure-Kotlin evaluator for Greek pronunciation/repetition checks using Android STT output.
 * Normalizes monotonic Tonos accents, punctuation, and final sigma (ς -> σ) for fair matching.
 */
object SpeechMatchEvaluator {

    fun evaluate(targetEl: String, recognizedEl: String, passThreshold: Float = 0.72f): SpeechEvaluation {
        val rawTargetWords = targetEl
            .split(Regex("\\s+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() && normalizeGreek(it).isNotEmpty() }

        val recognizedNormSet = recognizedEl
            .split(Regex("\\s+"))
            .map { normalizeGreek(it) }
            .filter { it.isNotEmpty() }
            .toMutableList()

        val matches = rawTargetWords.map { rawWord ->
            val normTarget = normalizeGreek(rawWord)
            val idx = recognizedNormSet.indexOfFirst { rec ->
                rec == normTarget || levenshtein(rec, normTarget) <= allowedDistance(normTarget)
            }
            if (idx >= 0) {
                recognizedNormSet.removeAt(idx)
                WordMatch(rawWord, matched = true)
            } else {
                WordMatch(rawWord, matched = false)
            }
        }

        val score = if (matches.isEmpty()) 0f else matches.count { it.matched }.toFloat() / matches.size
        return SpeechEvaluation(
            targetText = targetEl,
            recognizedText = recognizedEl,
            wordMatches = matches,
            score = score,
            passed = score >= passThreshold
        )
    }

    fun normalizeGreek(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input.lowercase()) {
            val mapped = when (ch) {
                'ά' -> 'α'
                'έ' -> 'ε'
                'ή' -> 'η'
                'ί', 'ϊ', 'ΐ' -> 'ι'
                'ό' -> 'ο'
                'ύ', 'ϋ', 'ΰ' -> 'υ'
                'ώ' -> 'ω'
                'ς' -> 'σ'
                else -> ch
            }
            if (mapped.isLetterOrDigit()) sb.append(mapped)
        }
        return sb.toString()
    }

    private fun allowedDistance(word: String): Int = when {
        word.length <= 3 -> 0
        word.length <= 6 -> 1
        else -> 2
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = minOf(prev[j] + 1, curr[j - 1] + 1, prev[j - 1] + cost)
            }
            curr.copyInto(prev)
        }
        return prev[b.length]
    }
}
