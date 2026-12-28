package com.timeseek.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.timeseek.app.R
import com.timeseek.app.domain.model.AppLanguage
import com.timeseek.app.domain.model.SortOption
import com.timeseek.app.domain.model.ThemeMode
import com.timeseek.app.domain.model.Tolerance
import com.timeseek.app.domain.model.ToleranceUnit
import com.timeseek.app.domain.parser.DurationParseResult
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun toleranceLabel(tolerance: Tolerance): String = when (tolerance) {
    Tolerance.Exact -> stringResource(R.string.tolerance_exact)
    Tolerance.PlusMinus1s -> stringResource(R.string.tolerance_1s)
    Tolerance.PlusMinus3s -> stringResource(R.string.tolerance_3s)
    Tolerance.PlusMinus5s -> stringResource(R.string.tolerance_5s)
    Tolerance.PlusMinus10s -> stringResource(R.string.tolerance_10s)
    Tolerance.PlusMinus20s -> stringResource(R.string.tolerance_20s)
    Tolerance.PlusMinus30s -> stringResource(R.string.tolerance_30s)
    Tolerance.PlusMinus1m -> stringResource(R.string.tolerance_1m)
    is Tolerance.Custom -> when (tolerance.unit) {
        ToleranceUnit.SECONDS -> stringResource(R.string.tolerance_custom_seconds, tolerance.amount)
        ToleranceUnit.MINUTES -> stringResource(R.string.tolerance_custom_minutes, tolerance.amount)
    }
}

@Composable
fun sortOptionLabel(option: SortOption): String = when (option) {
    SortOption.CLOSEST_MATCH -> stringResource(R.string.sort_closest)
    SortOption.DURATION_ASC -> stringResource(R.string.sort_duration_asc)
    SortOption.DURATION_DESC -> stringResource(R.string.sort_duration_desc)
    SortOption.NEWEST_FIRST -> stringResource(R.string.sort_newest)
    SortOption.OLDEST_FIRST -> stringResource(R.string.sort_oldest)
}

@Composable
fun themeModeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.SYSTEM -> stringResource(R.string.theme_system)
    ThemeMode.LIGHT -> stringResource(R.string.theme_light)
    ThemeMode.DARK -> stringResource(R.string.theme_dark)
}

@Composable
fun appLanguageLabel(language: AppLanguage): String = when (language) {
    AppLanguage.SYSTEM -> stringResource(R.string.language_system)
    AppLanguage.ZH_CN -> stringResource(R.string.language_zh_cn)
    AppLanguage.EN -> stringResource(R.string.language_en)
}

@Composable
fun parseErrorMessage(result: DurationParseResult): String? = when (result) {
    DurationParseResult.Empty, is DurationParseResult.Valid -> null
    is DurationParseResult.InvalidSeconds ->
        stringResource(R.string.error_invalid_seconds, result.seconds)
    is DurationParseResult.InvalidMinutes ->
        stringResource(R.string.error_invalid_minutes, result.minutes)
    is DurationParseResult.InvalidMinutesAndSeconds ->
        stringResource(R.string.error_invalid_minutes_and_seconds, result.minutes, result.seconds)
    is DurationParseResult.TooLong ->
        stringResource(R.string.error_too_long)
    DurationParseResult.InvalidCharacters ->
        stringResource(R.string.error_invalid_characters)
}

fun formatVideoDate(dateEffectiveMs: Long): String {
    if (dateEffectiveMs <= 0L) return "—"
    val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    return formatter.format(Date(dateEffectiveMs))
}
