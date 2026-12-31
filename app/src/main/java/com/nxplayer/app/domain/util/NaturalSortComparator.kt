package com.nxplayer.app.domain.util

/**
 * Compares strings naturally so "Episode 2" precedes "Episode 10".
 */
object NaturalSortComparator : Comparator<String> {
    private val chunkRegex = Regex("(\\d+|\\D+)")

    override fun compare(a: String, b: String): Int {
        val chunksA = chunkRegex.findAll(a).map { it.value }.toList()
        val chunksB = chunkRegex.findAll(b).map { it.value }.toList()
        val count = minOf(chunksA.size, chunksB.size)

        for (i in 0 until count) {
            val partA = chunksA[i]
            val partB = chunksB[i]
            val isDigitA = partA[0].isDigit()
            val isDigitB = partB[0].isDigit()

            val result = if (isDigitA && isDigitB) {
                val strippedA = partA.trimStart('0').ifEmpty { "0" }
                val strippedB = partB.trimStart('0').ifEmpty { "0" }
                val lenCmp = strippedA.length.compareTo(strippedB.length)
                if (lenCmp != 0) lenCmp else strippedA.compareTo(strippedB)
            } else {
                partA.compareTo(partB, ignoreCase = true)
            }

            if (result != 0) return result
        }
        return chunksA.size.compareTo(chunksB.size)
    }
}
