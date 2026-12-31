package com.nxplayer.app

import com.nxplayer.app.domain.util.FormatUtils
import org.junit.Assert.assertEquals
import org.junit.Test

class FormatUtilsTest {
    @Test
    fun formatsDurationsAndSizes() {
        assertEquals("00:05", FormatUtils.formatDuration(5_000L))
        assertEquals("1:02:03", FormatUtils.formatDuration(3_723_000L))
        assertEquals("1080p", FormatUtils.resolutionBadge(1920, 1080))
        assertEquals("4K", FormatUtils.resolutionBadge(3840, 2160))
        assertEquals("1.0 MB", FormatUtils.formatSize(1024L * 1024L))
    }
}
