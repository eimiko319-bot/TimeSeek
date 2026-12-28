package com.timeseek.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.timeseek.app.R
import com.timeseek.app.domain.model.Tolerance
import com.timeseek.app.domain.model.ToleranceUnit

@Composable
fun ToleranceSelectorRow(
    selectedTolerance: Tolerance,
    onSelectTolerance: (Tolerance) -> Unit,
    onOpenCustomDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(Tolerance.ORDERED_PRESETS) { preset ->
            val selected = selectedTolerance == preset
            FilterChip(
                selected = selected,
                onClick = { onSelectTolerance(preset) },
                label = {
                    Text(
                        text = toleranceLabel(preset),
                        style = MaterialTheme.typography.labelLarge
                    )
                },
                shape = RoundedCornerShape(12.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }

        item {
            val isCustomSelected = selectedTolerance is Tolerance.Custom
            val labelText = if (isCustomSelected) {
                "${stringResource(R.string.tolerance_custom)} (${toleranceLabel(selectedTolerance)})"
            } else {
                stringResource(R.string.tolerance_custom)
            }
            FilterChip(
                selected = isCustomSelected,
                onClick = onOpenCustomDialog,
                label = {
                    Text(
                        text = labelText,
                        style = MaterialTheme.typography.labelLarge
                    )
                },
                shape = RoundedCornerShape(12.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    }
}

@Composable
fun CustomToleranceDialog(
    initialTolerance: Tolerance,
    onDismiss: () -> Unit,
    onConfirm: (Tolerance.Custom) -> Unit
) {
    val initialCustom = initialTolerance as? Tolerance.Custom
    var unit by remember { mutableStateOf(initialCustom?.unit ?: ToleranceUnit.SECONDS) }
    var text by remember {
        mutableStateOf(
            initialCustom?.amount?.toString()
                ?: initialTolerance.toleranceSeconds.takeIf { it > 0L }?.toString()
                ?: "15"
        )
    }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.custom_tolerance_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = unit == ToleranceUnit.SECONDS,
                        onClick = {
                            unit = ToleranceUnit.SECONDS
                            showError = false
                        },
                        label = { Text(stringResource(R.string.custom_tolerance_unit_seconds)) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = unit == ToleranceUnit.MINUTES,
                        onClick = {
                            unit = ToleranceUnit.MINUTES
                            showError = false
                        },
                        label = { Text(stringResource(R.string.custom_tolerance_unit_minutes)) },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = text,
                    onValueChange = { input ->
                        text = input.filter { it in '0'..'9' }.take(5)
                        showError = false
                    },
                    label = { Text(stringResource(R.string.custom_tolerance_value_label)) },
                    singleLine = true,
                    isError = showError,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    supportingText = if (showError) {
                        { Text(stringResource(R.string.custom_tolerance_error)) }
                    } else {
                        null
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val value = text.toLongOrNull()
                    val maxAllowed = when (unit) {
                        ToleranceUnit.SECONDS -> Tolerance.MAX_CUSTOM_SECONDS
                        ToleranceUnit.MINUTES -> Tolerance.MAX_CUSTOM_MINUTES
                    }
                    if (value != null && value in 1L..maxAllowed) {
                        onConfirm(Tolerance.Custom(value, unit))
                    } else {
                        showError = true
                    }
                }
            ) {
                Text(stringResource(R.string.action_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
