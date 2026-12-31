package com.nxplayer.app

import com.nxplayer.app.domain.util.SubtitleParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SubtitleParserTest {
    @Test
    fun parsesBengaliAndHindiSrtIntact() {
        val srt = """
            1
            00:00:01,000 --> 00:00:04,000
            আমি বাংলায় গান গাই।

            2
            00:00:05,500 --> 00:00:08,000
            नमस्ते दुनिया
        """.trimIndent()

        val decoded = SubtitleParser.decodeBytes(srt.toByteArray(Charsets.UTF_8), "UTF-8")
        val cues = SubtitleParser.parse(decoded, "srt")

        assertEquals(2, cues.size)
        assertEquals("আমি বাংলায় গান গাই।", cues[0].text)
        assertEquals("नमस्ते दुनिया", cues[1].text)
        assertEquals("আমি বাংলায় গান গাই।", SubtitleParser.findActiveCue(cues, 2_000L, 0L)?.text)
        assertNull(SubtitleParser.findActiveCue(cues, 4_500L, 0L))
        // Delay offset shifts cue later
        assertNotNull(SubtitleParser.findActiveCue(cues, 4_500L, 1_000L))
    }

    @Test
    fun parsesAssDialogueWithoutOverrideTags() {
        val ass = """
            [Script Info]
            Title: Test
            [Events]
            Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
            Dialogue: 0,0:00:02.00,0:00:05.50,Default,,0,0,0,,{\i1}Hello\NWorld{\i0}
        """.trimIndent()

        val cues = SubtitleParser.parse(ass, "ass")
        assertEquals(1, cues.size)
        assertEquals("Hello\nWorld", cues[0].text)
        assertEquals(2_000L, cues[0].startMs)
        assertEquals(5_500L, cues[0].endMs)
    }
}
