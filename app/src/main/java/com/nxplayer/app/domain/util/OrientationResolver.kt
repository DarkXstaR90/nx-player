package com.nxplayer.app.domain.util

import com.nxplayer.app.domain.model.OrientationMode

enum class ResolvedOrientation {
    SENSOR_LANDSCAPE,
    PORTRAIT,
    FOLLOW_DEVICE
}

object OrientationResolver {
    /**
     * Resolves the desired screen orientation BEFORE the first video frame is rendered,
     * taking container rotation metadata (90/270 deg) into account so there is no visible flip.
     */
    fun resolve(
        mode: OrientationMode,
        width: Int,
        height: Int,
        rotationDegrees: Int
    ): ResolvedOrientation {
        return when (mode) {
            OrientationMode.ALWAYS_LANDSCAPE -> ResolvedOrientation.SENSOR_LANDSCAPE
            OrientationMode.FOLLOW_DEVICE -> ResolvedOrientation.FOLLOW_DEVICE
            OrientationMode.AUTO -> {
                if (width <= 0 || height <= 0) {
                    ResolvedOrientation.FOLLOW_DEVICE
                } else {
                    val normalizedRotation = ((rotationDegrees % 360) + 360) % 360
                    val isSwapped = normalizedRotation == 90 || normalizedRotation == 270
                    val displayWidth = if (isSwapped) height else width
                    val displayHeight = if (isSwapped) width else height
                    if (displayWidth >= displayHeight) {
                        ResolvedOrientation.SENSOR_LANDSCAPE
                    } else {
                        ResolvedOrientation.PORTRAIT
                    }
                }
            }
        }
    }
}
