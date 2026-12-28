package com.timeseek.app.domain.model

enum class ToleranceUnit {
    SECONDS,
    MINUTES
}

sealed class Tolerance {
    abstract val toleranceMillis: Long
    abstract val toleranceSeconds: Long

    data object Exact : Tolerance() {
        override val toleranceSeconds: Long = 0L
        override val toleranceMillis: Long = 0L
    }

    data object PlusMinus1s : Tolerance() {
        override val toleranceSeconds: Long = 1L
        override val toleranceMillis: Long = 1_000L
    }

    data object PlusMinus3s : Tolerance() {
        override val toleranceSeconds: Long = 3L
        override val toleranceMillis: Long = 3_000L
    }

    data object PlusMinus5s : Tolerance() {
        override val toleranceSeconds: Long = 5L
        override val toleranceMillis: Long = 5_000L
    }

    data object PlusMinus10s : Tolerance() {
        override val toleranceSeconds: Long = 10L
        override val toleranceMillis: Long = 10_000L
    }

    data object PlusMinus20s : Tolerance() {
        override val toleranceSeconds: Long = 20L
        override val toleranceMillis: Long = 20_000L
    }

    data object PlusMinus30s : Tolerance() {
        override val toleranceSeconds: Long = 30L
        override val toleranceMillis: Long = 30_000L
    }

    data object PlusMinus1m : Tolerance() {
        override val toleranceSeconds: Long = 60L
        override val toleranceMillis: Long = 60_000L
    }

    data class Custom(
        val amount: Long,
        val unit: ToleranceUnit
    ) : Tolerance() {
        init {
            require(amount > 0L) { "Custom tolerance amount must be positive, was $amount" }
        }

        override val toleranceSeconds: Long
            get() = when (unit) {
                ToleranceUnit.SECONDS -> amount
                ToleranceUnit.MINUTES -> amount * 60L
            }

        override val toleranceMillis: Long
            get() = toleranceSeconds * 1000L
    }

    fun nextWiderPreset(): Tolerance? {
        val currentSeconds = toleranceSeconds
        return ORDERED_PRESETS.firstOrNull { preset ->
            when {
                this is Exact -> preset is PlusMinus1s
                else -> preset.toleranceSeconds > currentSeconds
            }
        }
    }

    fun serialize(): String = when (this) {
        Exact -> "EXACT"
        PlusMinus1s -> "1S"
        PlusMinus3s -> "3S"
        PlusMinus5s -> "5S"
        PlusMinus10s -> "10S"
        PlusMinus20s -> "20S"
        PlusMinus30s -> "30S"
        PlusMinus1m -> "1M"
        is Custom -> "CUSTOM:${unit.name}:$amount"
    }

    companion object {
        val DEFAULT: Tolerance = PlusMinus1s

        val ORDERED_PRESETS: List<Tolerance> = listOf(
            Exact,
            PlusMinus1s,
            PlusMinus3s,
            PlusMinus5s,
            PlusMinus10s,
            PlusMinus20s,
            PlusMinus30s,
            PlusMinus1m
        )

        const val MAX_CUSTOM_SECONDS: Long = 86_400L
        const val MAX_CUSTOM_MINUTES: Long = 1_440L

        fun deserialize(raw: String?): Tolerance {
            if (raw.isNullOrBlank()) return DEFAULT
            return when (raw) {
                "EXACT" -> Exact
                "1S" -> PlusMinus1s
                "3S" -> PlusMinus3s
                "5S" -> PlusMinus5s
                "10S" -> PlusMinus10s
                "20S" -> PlusMinus20s
                "30S" -> PlusMinus30s
                "1M" -> PlusMinus1m
                else -> {
                    if (raw.startsWith("CUSTOM:")) {
                        val parts = raw.split(":")
                        if (parts.size == 3) {
                            val unit = runCatching { ToleranceUnit.valueOf(parts[1]) }.getOrNull()
                            val amount = parts[2].toLongOrNull()
                            if (unit != null && amount != null && amount > 0L) {
                                return Custom(amount, unit)
                            }
                        }
                    }
                    DEFAULT
                }
            }
        }
    }
}
