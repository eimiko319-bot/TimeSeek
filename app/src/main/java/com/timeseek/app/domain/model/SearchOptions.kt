package com.timeseek.app.domain.model

enum class SortOption {
    CLOSEST_MATCH,
    DURATION_ASC,
    DURATION_DESC,
    NEWEST_FIRST,
    OLDEST_FIRST;

    companion object {
        fun fromNameOrDefault(name: String?, default: SortOption = CLOSEST_MATCH): SortOption {
            if (name.isNullOrBlank()) return default
            return entries.firstOrNull { it.name == name } ?: default
        }

        val RANGE_OPTIONS: List<SortOption> = listOf(
            DURATION_ASC,
            DURATION_DESC,
            NEWEST_FIRST,
            OLDEST_FIRST
        )
    }
}

enum class SearchMode {
    SINGLE,
    RANGE
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK;

    companion object {
        fun fromNameOrDefault(name: String?): ThemeMode {
            if (name.isNullOrBlank()) return SYSTEM
            return entries.firstOrNull { it.name == name } ?: SYSTEM
        }
    }
}

enum class AppLanguage(val tag: String) {
    SYSTEM(""),
    ZH_CN("zh-CN"),
    EN("en");

    companion object {
        fun fromNameOrDefault(name: String?): AppLanguage {
            if (name.isNullOrBlank()) return SYSTEM
            return entries.firstOrNull { it.name == name } ?: SYSTEM
        }
    }
}
