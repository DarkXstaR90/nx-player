package com.nxplayer.app.domain.model

enum class AppThemeMode(val storageKey: String) {
    DARK("dark"),
    AMOLED("amoled"),
    LIGHT("light");

    companion object {
        fun fromKey(key: String?): AppThemeMode =
            entries.firstOrNull { it.storageKey == key } ?: DARK
    }
}
