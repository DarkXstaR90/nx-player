package com.nxplayer.app

import com.nxplayer.app.domain.model.OrientationMode
import com.nxplayer.app.domain.util.OrientationResolver
import com.nxplayer.app.domain.util.ResolvedOrientation
import org.junit.Assert.assertEquals
import org.junit.Test

class OrientationResolverTest {
    @Test
    fun autoLandscapeVideoOpensLandscape() {
        assertEquals(
            ResolvedOrientation.SENSOR_LANDSCAPE,
            OrientationResolver.resolve(OrientationMode.AUTO, 1920, 1080, 0)
        )
    }

    @Test
    fun autoVerticalVideoOpensPortrait() {
        assertEquals(
            ResolvedOrientation.PORTRAIT,
            OrientationResolver.resolve(OrientationMode.AUTO, 1080, 1920, 0)
        )
    }

    @Test
    fun autoRotatedPhoneVideoSwapsDimensions() {
        assertEquals(
            ResolvedOrientation.PORTRAIT,
            OrientationResolver.resolve(OrientationMode.AUTO, 1920, 1080, 90)
        )
        assertEquals(
            ResolvedOrientation.SENSOR_LANDSCAPE,
            OrientationResolver.resolve(OrientationMode.AUTO, 1080, 1920, 270)
        )
    }

    @Test
    fun manualModesOverrideDimensions() {
        assertEquals(
            ResolvedOrientation.SENSOR_LANDSCAPE,
            OrientationResolver.resolve(OrientationMode.ALWAYS_LANDSCAPE, 1080, 1920, 0)
        )
        assertEquals(
            ResolvedOrientation.FOLLOW_DEVICE,
            OrientationResolver.resolve(OrientationMode.FOLLOW_DEVICE, 1920, 1080, 0)
        )
    }
}
