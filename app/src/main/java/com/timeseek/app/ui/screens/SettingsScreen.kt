package com.timeseek.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.timeseek.app.BuildConfig
import com.timeseek.app.R
import com.timeseek.app.data.preferences.UserPreferences
import com.timeseek.app.domain.model.AppLanguage
import com.timeseek.app.domain.model.SortOption
import com.timeseek.app.domain.model.ThemeMode
import com.timeseek.app.domain.model.Tolerance
import com.timeseek.app.ui.components.CustomToleranceDialog
import com.timeseek.app.ui.components.appLanguageLabel
import com.timeseek.app.ui.components.sortOptionLabel
import com.timeseek.app.ui.components.themeModeLabel
import com.timeseek.app.ui.components.toleranceLabel

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    onBack: () -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectAppLanguage: (AppLanguage) -> Unit,
    onSelectDefaultTolerance: (Tolerance) -> Unit,
    onSelectDefaultSortOption: (SortOption) -> Unit,
    onToggleAutoPlaySingle: (Boolean) -> Unit
) {
    var showThemeDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showToleranceDialog by remember { mutableStateOf(false) }
    var showCustomToleranceDialog by remember { mutableStateOf(false) }
    var showSortDialog by remember { mutableStateOf(false) }
    var showLicensesDialog by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.action_back)
                )
            }
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            // Section 1: Appearance & Language
            SectionLabel(stringResource(R.string.settings_section_appearance))
            SettingsCard {
                SettingsRow(
                    title = stringResource(R.string.settings_theme),
                    subtitle = themeModeLabel(preferences.themeMode),
                    onClick = { showThemeDialog = true }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingsRow(
                    title = stringResource(R.string.settings_language),
                    subtitle = appLanguageLabel(preferences.appLanguage),
                    onClick = { showLanguageDialog = true }
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Section 2: Search & Playback
            SectionLabel(stringResource(R.string.settings_section_search))
            SettingsCard {
                SettingsRow(
                    title = stringResource(R.string.settings_default_tolerance),
                    subtitle = toleranceLabel(preferences.defaultTolerance),
                    onClick = { showToleranceDialog = true }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingsRow(
                    title = stringResource(R.string.settings_default_sort),
                    subtitle = sortOptionLabel(preferences.defaultSortOption),
                    onClick = { showSortDialog = true }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleAutoPlaySingle(!preferences.autoPlaySingleResult) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = stringResource(R.string.settings_autoplay_single),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.settings_autoplay_single_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.autoPlaySingleResult,
                        onCheckedChange = onToggleAutoPlaySingle
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Section 3: About
            SectionLabel(stringResource(R.string.settings_section_about))
            SettingsCard {
                SettingsRow(
                    title = stringResource(R.string.settings_version),
                    subtitle = "v${BuildConfig.VERSION_NAME}",
                    onClick = null
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SettingsRow(
                    title = stringResource(R.string.settings_licenses),
                    subtitle = "Apache License 2.0",
                    onClick = { showLicensesDialog = true }
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showThemeDialog) {
        SingleChoiceDialog(
            title = stringResource(R.string.settings_theme),
            options = ThemeMode.entries,
            selected = preferences.themeMode,
            labelFor = { themeModeLabel(it) },
            onSelect = {
                showThemeDialog = false
                onSelectThemeMode(it)
            },
            onDismiss = { showThemeDialog = false }
        )
    }

    if (showLanguageDialog) {
        SingleChoiceDialog(
            title = stringResource(R.string.settings_language),
            options = AppLanguage.entries,
            selected = preferences.appLanguage,
            labelFor = { appLanguageLabel(it) },
            onSelect = {
                showLanguageDialog = false
                onSelectAppLanguage(it)
            },
            onDismiss = { showLanguageDialog = false }
        )
    }

    if (showToleranceDialog) {
        AlertDialog(
            onDismissRequest = { showToleranceDialog = false },
            title = { Text(stringResource(R.string.settings_default_tolerance)) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Tolerance.ORDERED_PRESETS.forEach { preset ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showToleranceDialog = false
                                    onSelectDefaultTolerance(preset)
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = preferences.defaultTolerance == preset,
                                onClick = {
                                    showToleranceDialog = false
                                    onSelectDefaultTolerance(preset)
                                }
                            )
                            Text(
                                text = toleranceLabel(preset),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showToleranceDialog = false
                                showCustomToleranceDialog = true
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = preferences.defaultTolerance is Tolerance.Custom,
                            onClick = {
                                showToleranceDialog = false
                                showCustomToleranceDialog = true
                            }
                        )
                        val customLabel = if (preferences.defaultTolerance is Tolerance.Custom) {
                            "${stringResource(R.string.tolerance_custom)} (${toleranceLabel(preferences.defaultTolerance)})"
                        } else {
                            stringResource(R.string.tolerance_custom)
                        }
                        Text(
                            text = customLabel,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showToleranceDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }

    if (showCustomToleranceDialog) {
        CustomToleranceDialog(
            initialTolerance = preferences.defaultTolerance,
            onDismiss = { showCustomToleranceDialog = false },
            onConfirm = { custom ->
                showCustomToleranceDialog = false
                onSelectDefaultTolerance(custom)
            }
        )
    }

    if (showSortDialog) {
        SingleChoiceDialog(
            title = stringResource(R.string.settings_default_sort),
            options = SortOption.entries,
            selected = preferences.defaultSortOption,
            labelFor = { sortOptionLabel(it) },
            onSelect = {
                showSortDialog = false
                onSelectDefaultSortOption(it)
            },
            onDismiss = { showSortDialog = false }
        )
    }

    if (showLicensesDialog) {
        AlertDialog(
            onDismissRequest = { showLicensesDialog = false },
            title = { Text(stringResource(R.string.settings_licenses)) },
            text = {
                Text(
                    text = stringResource(R.string.licenses_content),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = { showLicensesDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

@Composable
private fun SettingsRow(
    title: String,
    subtitle: String,
    onClick: (() -> Unit)?
) {
    val modifier = if (onClick != null) {
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    } else {
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp)
    }
    Column(modifier = modifier) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun <T> SingleChoiceDialog(
    title: String,
    options: List<T>,
    selected: T,
    labelFor: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(option) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = option == selected,
                            onClick = { onSelect(option) }
                        )
                        Text(
                            text = labelFor(option),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}
