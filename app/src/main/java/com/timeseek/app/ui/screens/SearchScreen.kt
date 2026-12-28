package com.timeseek.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timeseek.app.R
import com.timeseek.app.data.media.VideoThumbnailLoader
import com.timeseek.app.domain.model.SearchMode
import com.timeseek.app.domain.model.SortOption
import com.timeseek.app.domain.model.Tolerance
import com.timeseek.app.domain.model.VideoItem
import com.timeseek.app.domain.parser.DurationFormatter
import com.timeseek.app.domain.parser.DurationParseResult
import com.timeseek.app.ui.components.CustomToleranceDialog
import com.timeseek.app.ui.components.PartialAccessBanner
import com.timeseek.app.ui.components.PermissionDeniedCard
import com.timeseek.app.ui.components.ToleranceSelectorRow
import com.timeseek.app.ui.components.VideoResultRow
import com.timeseek.app.ui.components.parseErrorMessage
import com.timeseek.app.ui.components.sortOptionLabel
import com.timeseek.app.ui.components.toleranceLabel
import com.timeseek.app.ui.state.MainUiState
import com.timeseek.app.ui.state.MediaAccessLevel

@Composable
fun SearchScreen(
    uiState: MainUiState,
    listState: LazyListState,
    thumbnailLoader: VideoThumbnailLoader,
    onSingleInputChanged: (String) -> Unit,
    onClearSingleInput: () -> Unit,
    onRangeMinChanged: (String) -> Unit,
    onRangeMaxChanged: (String) -> Unit,
    onClearRangeInputs: () -> Unit,
    onSubmitSearch: () -> Unit,
    onSelectSearchMode: (SearchMode) -> Unit,
    onSelectTolerance: (Tolerance) -> Unit,
    onWidenTolerance: () -> Unit,
    onSelectSortOption: (SortOption) -> Unit,
    onRefreshLibrary: () -> Unit,
    onOpenSettings: () -> Unit,
    onVideoClick: (VideoItem) -> Unit,
    onShareVideo: (VideoItem) -> Unit,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showCustomToleranceDialog by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // 1. Top bar: App name + Refresh + Settings
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )
            }

            if (uiState.accessLevel != MediaAccessLevel.DENIED) {
                IconButton(
                    onClick = onRefreshLibrary,
                    enabled = !uiState.isLoadingLibrary
                ) {
                    if (uiState.isLoadingLibrary) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.action_refresh),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            IconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = stringResource(R.string.action_settings),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (uiState.isLoadingLibrary) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = MaterialTheme.colorScheme.primary
            )
        }

        // Permission denied state
        if (uiState.accessLevel == MediaAccessLevel.DENIED) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                PermissionDeniedCard(
                    onRequestPermission = onRequestPermission,
                    onOpenSettings = onOpenAppSettings
                )
            }
            return@Column
        }

        // Partial access banner (Android 14+)
        if (uiState.accessLevel == MediaAccessLevel.PARTIAL) {
            PartialAccessBanner(onManageAccess = onRequestPermission)
        }

        // 2 & 3. Search input + Live formatted target duration
        if (uiState.searchMode == SearchMode.SINGLE) {
            SingleDurationInputSection(
                rawInput = uiState.singleInput,
                parseResult = uiState.singleParseResult,
                onInputChanged = onSingleInputChanged,
                onClear = onClearSingleInput,
                onSubmit = {
                    focusManager.clearFocus()
                    onSubmitSearch()
                }
            )
        } else {
            RangeDurationInputSection(
                minInput = uiState.rangeMinInput,
                minParseResult = uiState.rangeMinParseResult,
                maxInput = uiState.rangeMaxInput,
                maxParseResult = uiState.rangeMaxParseResult,
                reverseError = uiState.rangeReverseError,
                onMinChanged = onRangeMinChanged,
                onMaxChanged = onRangeMaxChanged,
                onClear = onClearRangeInputs,
                onSubmit = {
                    focusManager.clearFocus()
                    onSubmitSearch()
                }
            )
        }

        // 4. Exact & Fuzzy tolerance shortcuts (Single mode)
        AnimatedVisibility(
            visible = uiState.searchMode == SearchMode.SINGLE,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Column {
                Spacer(modifier = Modifier.height(8.dp))
                ToleranceSelectorRow(
                    selectedTolerance = uiState.tolerance,
                    onSelectTolerance = onSelectTolerance,
                    onOpenCustomDialog = { showCustomToleranceDialog = true }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 5. Mode switcher: Single Duration <-> Range Search
        ModeSwitcherRow(
            currentMode = uiState.searchMode,
            onSelectMode = onSelectSearchMode
        )

        Spacer(modifier = Modifier.height(10.dp))

        // 6. Current actual search range indicator
        ActualSearchRangeBar(uiState = uiState)

        // 7. Results count + Sort dropdown
        if (uiState.hasActiveQuery) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val countText = when (uiState.results.size) {
                    0 -> stringResource(R.string.results_count_zero)
                    1 -> stringResource(R.string.results_count_one)
                    else -> stringResource(R.string.results_count_many, uiState.results.size)
                }
                Text(
                    text = countText,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Box {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showSortMenu = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Sort,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = sortOptionLabel(uiState.activeSortOption),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Icon(
                                imageVector = Icons.Rounded.ArrowDropDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    val availableSorts = if (uiState.searchMode == SearchMode.SINGLE) {
                        SortOption.entries
                    } else {
                        SortOption.RANGE_OPTIONS
                    }
                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false }
                    ) {
                        availableSorts.forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = sortOptionLabel(option),
                                        fontWeight = if (option == uiState.activeSortOption) {
                                            FontWeight.SemiBold
                                        } else {
                                            FontWeight.Normal
                                        },
                                        color = if (option == uiState.activeSortOption) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                },
                                onClick = {
                                    showSortMenu = false
                                    onSelectSortOption(option)
                                }
                            )
                        }
                    }
                }
            }
        }

        // 8. Video results list / Empty states
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                uiState.totalIndexedVideos == 0 && !uiState.isLoadingLibrary -> {
                    EmptyStateView(
                        title = stringResource(R.string.empty_library_title),
                        subtitle = stringResource(R.string.empty_library_subtitle),
                        actionLabel = stringResource(R.string.action_refresh),
                        onAction = onRefreshLibrary
                    )
                }

                !uiState.hasActiveQuery -> {
                    EmptyStateView(
                        title = stringResource(R.string.empty_prompt_title),
                        subtitle = stringResource(R.string.empty_prompt_subtitle),
                        actionLabel = null,
                        onAction = null
                    )
                }

                uiState.results.isEmpty() -> {
                    val rangeSummary = buildRangeSummaryText(uiState)
                    val nextWider = if (uiState.searchMode == SearchMode.SINGLE) {
                        uiState.tolerance.nextWiderPreset()
                    } else {
                        null
                    }
                    EmptyStateView(
                        title = stringResource(R.string.no_results_title),
                        subtitle = stringResource(R.string.no_results_subtitle, rangeSummary),
                        actionLabel = nextWider?.let {
                            stringResource(R.string.action_widen_tolerance, toleranceLabel(it))
                        },
                        onAction = nextWider?.let { { onWidenTolerance() } }
                    )
                }

                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 2.dp, bottom = 24.dp)
                    ) {
                        items(
                            items = uiState.results,
                            key = { it.video.id }
                        ) { resultItem ->
                            VideoResultRow(
                                item = resultItem,
                                thumbnailLoader = thumbnailLoader,
                                onClick = { onVideoClick(resultItem.video) },
                                onShare = { onShareVideo(resultItem.video) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCustomToleranceDialog) {
        CustomToleranceDialog(
            initialTolerance = uiState.tolerance,
            onDismiss = { showCustomToleranceDialog = false },
            onConfirm = { custom ->
                showCustomToleranceDialog = false
                onSelectTolerance(custom)
            }
        )
    }
}

@Composable
private fun SingleDurationInputSection(
    rawInput: String,
    parseResult: DurationParseResult,
    onInputChanged: (String) -> Unit,
    onClear: () -> Unit,
    onSubmit: () -> Unit
) {
    val errorMsg = parseErrorMessage(parseResult)
    val isError = errorMsg != null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        OutlinedTextField(
            value = rawInput,
            onValueChange = onInputChanged,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            isError = isError,
            textStyle = MaterialTheme.typography.displaySmall.copy(
                fontSize = 30.sp,
                letterSpacing = 1.5.sp
            ),
            placeholder = {
                Text(
                    text = stringResource(R.string.input_placeholder_digits),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = if (isError) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
            },
            trailingIcon = {
                if (rawInput.isNotEmpty()) {
                    IconButton(onClick = onClear) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_clear)
                        )
                    }
                }
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Search
            ),
            keyboardActions = KeyboardActions(
                onSearch = { onSubmit() }
            ),
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
            )
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Live formatted target duration (independent from raw digits) or explicit validation error
        when {
            parseResult is DurationParseResult.Valid -> {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.target_duration_label),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Text(
                            text = parseResult.duration.formatted(),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            errorMsg != null -> {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMsg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }

            else -> {
                Text(
                    text = stringResource(R.string.input_hint_rule),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun RangeDurationInputSection(
    minInput: String,
    minParseResult: DurationParseResult,
    maxInput: String,
    maxParseResult: DurationParseResult,
    reverseError: Pair<com.timeseek.app.domain.model.DurationValue, com.timeseek.app.domain.model.DurationValue>?,
    onMinChanged: (String) -> Unit,
    onMaxChanged: (String) -> Unit,
    onClear: () -> Unit,
    onSubmit: () -> Unit
) {
    val minErr = parseErrorMessage(minParseResult)
    val maxErr = parseErrorMessage(maxParseResult)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                OutlinedTextField(
                    value = minInput,
                    onValueChange = onMinChanged,
                    singleLine = true,
                    isError = minErr != null || reverseError != null,
                    label = { Text(stringResource(R.string.range_min_label)) },
                    placeholder = { Text(stringResource(R.string.range_min_placeholder)) },
                    textStyle = MaterialTheme.typography.titleLarge.copy(letterSpacing = 1.sp),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    ),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (minParseResult is DurationParseResult.Valid) {
                    Text(
                        text = minParseResult.duration.formatted(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 6.dp, top = 4.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                OutlinedTextField(
                    value = maxInput,
                    onValueChange = onMaxChanged,
                    singleLine = true,
                    isError = maxErr != null || reverseError != null,
                    label = { Text(stringResource(R.string.range_max_label)) },
                    placeholder = { Text(stringResource(R.string.range_max_placeholder)) },
                    textStyle = MaterialTheme.typography.titleLarge.copy(letterSpacing = 1.sp),
                    trailingIcon = if (minInput.isNotEmpty() || maxInput.isNotEmpty()) {
                        {
                            IconButton(onClick = onClear) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.action_clear)
                                )
                            }
                        }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Search
                    ),
                    keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (maxParseResult is DurationParseResult.Valid) {
                    Text(
                        text = maxParseResult.duration.formatted(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 6.dp, top = 4.dp)
                    )
                }
            }
        }

        val combinedError = minErr
            ?: maxErr
            ?: reverseError?.let { (minD, maxD) ->
                stringResource(R.string.error_reverse_range, minD.formatted(), maxD.formatted())
            }

        Spacer(modifier = Modifier.height(6.dp))
        if (combinedError != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = combinedError,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        } else if (minParseResult !is DurationParseResult.Valid || maxParseResult !is DurationParseResult.Valid) {
            Text(
                text = stringResource(R.string.hint_range_incomplete),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}

@Composable
private fun ModeSwitcherRow(
    currentMode: SearchMode,
    onSelectMode: (SearchMode) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ModeTabButton(
                label = stringResource(R.string.search_mode_single),
                icon = Icons.Rounded.Schedule,
                selected = currentMode == SearchMode.SINGLE,
                onClick = { onSelectMode(SearchMode.SINGLE) },
                modifier = Modifier.weight(1f)
            )
            ModeTabButton(
                label = stringResource(R.string.search_mode_range),
                icon = Icons.Rounded.DateRange,
                selected = currentMode == SearchMode.RANGE,
                onClick = { onSelectMode(SearchMode.RANGE) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ModeTabButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent
    ) {
        Row(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

@Composable
private fun ActualSearchRangeBar(uiState: MainUiState) {
    val text = when {
        uiState.searchMode == SearchMode.SINGLE && uiState.activeSingleBounds != null -> {
            val b = uiState.activeSingleBounds
            if (b.isExactDisplayMatch) {
                stringResource(
                    R.string.search_range_exact,
                    DurationFormatter.formatSeconds(b.minDisplaySeconds)
                )
            } else {
                stringResource(
                    R.string.search_range_fuzzy,
                    DurationFormatter.formatSeconds(b.minDisplaySeconds),
                    DurationFormatter.formatSeconds(b.maxDisplaySeconds)
                )
            }
        }

        uiState.searchMode == SearchMode.RANGE && uiState.activeRangeBounds != null -> {
            val (minSec, maxSec) = uiState.activeRangeBounds
            stringResource(
                R.string.search_range_interval,
                DurationFormatter.formatSeconds(minSec),
                DurationFormatter.formatSeconds(maxSec)
            )
        }

        else -> {
            stringResource(R.string.search_range_idle, uiState.totalIndexedVideos)
        }
    }

    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 2.dp)
    )
}

@Composable
private fun buildRangeSummaryText(uiState: MainUiState): String {
    return when {
        uiState.searchMode == SearchMode.SINGLE && uiState.activeSingleBounds != null -> {
            val b = uiState.activeSingleBounds
            if (b.isExactDisplayMatch) {
                DurationFormatter.formatSeconds(b.minDisplaySeconds)
            } else {
                "${DurationFormatter.formatSeconds(b.minDisplaySeconds)}—${DurationFormatter.formatSeconds(b.maxDisplaySeconds)}"
            }
        }
        uiState.searchMode == SearchMode.RANGE && uiState.activeRangeBounds != null -> {
            val (minSec, maxSec) = uiState.activeRangeBounds
            "${DurationFormatter.formatSeconds(minSec)}—${DurationFormatter.formatSeconds(maxSec)}"
        }
        else -> ""
    }
}

@Composable
private fun EmptyStateView(
    title: String,
    subtitle: String,
    actionLabel: String?,
    onAction: (() -> Unit)?
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Rounded.VideoLibrary,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
            modifier = Modifier.size(48.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(16.dp))
            FilledTonalButton(
                onClick = onAction,
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(actionLabel)
            }
        }
    }
}
