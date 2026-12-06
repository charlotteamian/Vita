package com.vita.healthtracker.ui.components

private val CJK_CHAR_REGEX = Regex("[\\u4E00-\\u9FFF]")
private const val WORD_JOINER = '\u2060'
private const val NON_BREAKING_SPACE = '\u00A0'

/**
 * Prevents 1–2 orphan characters on the final line of a single-line CJK heading or subtitle by
 * gluing the final [minTailChars] visible characters together with Unicode Word Joiner (`\u2060`)
 * and converting any ASCII spaces in that tail segment into non-breaking spaces (`\u00A0`).
 *
 * Pure non-CJK strings, multi-line strings containing `\n`, and short strings (`length < 8`) are
 * returned unchanged.
 */
fun String.preventCjkWidow(minTailChars: Int = 4): String {
    if (minTailChars <= 1 || length < 8 || contains('\n')) return this
    if (!CJK_CHAR_REGEX.containsMatchIn(this)) return this

    val trimmedEndLength = indexOfLast { !it.isWhitespace() } + 1
    if (trimmedEndLength < 8) return this

    var visibleCount = 0
    var splitIndex = trimmedEndLength
    while (splitIndex > 0 && visibleCount < minTailChars) {
        splitIndex--
        if (!this[splitIndex].isWhitespace()) {
            visibleCount++
        }
    }
    if (splitIndex <= 0) return this

    val prefix = substring(0, splitIndex)
    val tail = substring(splitIndex, trimmedEndLength)
    val suffix = substring(trimmedEndLength)

    val gluedTail = buildString(tail.length * 2) {
        tail.forEachIndexed { index, ch ->
            if (index > 0) append(WORD_JOINER)
            append(if (ch == ' ') NON_BREAKING_SPACE else ch)
        }
    }
    return prefix + gluedTail + suffix
}
