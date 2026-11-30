package com.vgleadsheets.model

/**
 * User-selectable app theme. [SYSTEM] follows the OS light/dark setting and is the default;
 * [LIGHT] / [DARK] pin the respective color scheme regardless of the system setting.
 */
enum class ThemeMode {
    LIGHT,
    DARK,
    SYSTEM,
    ;

    /**
     * The tri-state dark-theme flag the UI layers take: true pins dark, false pins light, and null
     * follows the system setting.
     */
    fun darkThemeOverride(): Boolean? = when (this) {
        LIGHT -> false
        DARK -> true
        SYSTEM -> null
    }

    companion object {
        val DEFAULT: ThemeMode = SYSTEM

        /** Parses a persisted [value] back into a [ThemeMode], falling back to [DEFAULT]. */
        fun fromStorageValue(value: String?): ThemeMode = entries.firstOrNull { it.name == value } ?: DEFAULT
    }
}
