package com.nxplayer.app

import com.nxplayer.app.domain.util.NaturalSortComparator
import org.junit.Assert.assertEquals
import org.junit.Test

class NaturalSortComparatorTest {
    @Test
    fun ordersEpisodesNaturally() {
        val input = listOf("Ep 10.mp4", "Ep 2.mp4", "Ep 1.mp4", "Ep 20.mp4", "Ep 3.mp4")
        val sorted = input.sortedWith(NaturalSortComparator)
        assertEquals(
            listOf("Ep 1.mp4", "Ep 2.mp4", "Ep 3.mp4", "Ep 10.mp4", "Ep 20.mp4"),
            sorted
        )
    }

    @Test
    fun ignoresCaseAndHandlesLeadingZeros() {
        val input = listOf("lecture_02.mkv", "Lecture_1.mkv", "lecture_10.mkv")
        val sorted = input.sortedWith(NaturalSortComparator)
        assertEquals(
            listOf("Lecture_1.mkv", "lecture_02.mkv", "lecture_10.mkv"),
            sorted
        )
    }
}
