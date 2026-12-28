package com.timeseek.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.timeseek.app.domain.model.AppLanguage
import com.timeseek.app.domain.model.ThemeMode
import com.timeseek.app.domain.model.VideoItem
import com.timeseek.app.ui.screens.SearchScreen
import com.timeseek.app.ui.screens.SettingsScreen
import com.timeseek.app.ui.screens.VideoPlayerScreen
import com.timeseek.app.ui.state.AppDestination
import com.timeseek.app.ui.state.MainViewModel
import com.timeseek.app.ui.state.MediaAccessLevel
import com.timeseek.app.ui.theme.TimeSeekTheme

class MainActivity : AppCompatActivity() {

    private val appContainer: TimeSeekApp
        get() = application as TimeSeekApp

    private val viewModel: MainViewModel by viewModels {
        MainViewModel.Factory(
            videoRepository = appContainer.videoRepository,
            preferencesRepository = appContainer.preferencesRepository
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel.updateAccessLevel(evaluateMediaAccessLevel())

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val searchListState = rememberLazyListState()

            val isDark = when (uiState.preferences.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            LaunchedEffect(isDark, uiState.destination) {
                val forceDarkBars = isDark || uiState.destination is AppDestination.Player
                enableEdgeToEdge(
                    statusBarStyle = if (forceDarkBars) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (forceDarkBars) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                )
            }

            val permissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) {
                viewModel.updateAccessLevel(evaluateMediaAccessLevel())
            }

            TimeSeekTheme(themeMode = uiState.preferences.themeMode) {
                Crossfade(
                    targetState = uiState.destination,
                    animationSpec = tween(durationMillis = 180),
                    label = "timeseek_destination"
                ) { destination ->
                    when (destination) {
                        AppDestination.Search -> {
                            SearchScreen(
                                uiState = uiState,
                                listState = searchListState,
                                thumbnailLoader = appContainer.thumbnailLoader,
                                onSingleInputChanged = viewModel::onSingleInputChanged,
                                onClearSingleInput = viewModel::clearSingleInput,
                                onRangeMinChanged = viewModel::onRangeMinChanged,
                                onRangeMaxChanged = viewModel::onRangeMaxChanged,
                                onClearRangeInputs = viewModel::clearRangeInputs,
                                onSubmitSearch = viewModel::submitSearch,
                                onSelectSearchMode = viewModel::setSearchMode,
                                onSelectTolerance = viewModel::setTolerance,
                                onWidenTolerance = viewModel::widenTolerance,
                                onSelectSortOption = viewModel::setSortOption,
                                onRefreshLibrary = viewModel::refreshLibrary,
                                onOpenSettings = viewModel::openSettings,
                                onVideoClick = viewModel::openPlayer,
                                onShareVideo = ::shareVideo,
                                onRequestPermission = {
                                    permissionLauncher.launch(requiredMediaPermissions())
                                },
                                onOpenAppSettings = ::openSystemAppSettings
                            )
                        }

                        AppDestination.Settings -> {
                            SettingsScreen(
                                preferences = uiState.preferences,
                                onBack = { viewModel.navigateBackToSearch() },
                                onSelectThemeMode = viewModel::setThemeMode,
                                onSelectAppLanguage = { lang ->
                                    viewModel.setAppLanguage(lang)
                                    applyAppLanguage(lang)
                                },
                                onSelectDefaultTolerance = viewModel::setDefaultTolerance,
                                onSelectDefaultSortOption = viewModel::setDefaultSortOption,
                                onToggleAutoPlaySingle = viewModel::setAutoPlaySingleResult
                            )
                        }

                        is AppDestination.Player -> {
                            VideoPlayerScreen(
                                video = destination.video,
                                onBack = { refreshAfterError ->
                                    viewModel.navigateBackToSearch(refreshAfterError)
                                },
                                onShare = ::shareVideo
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.updateAccessLevel(evaluateMediaAccessLevel())
    }

    private fun requiredMediaPermissions(): Array<String> {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            )

            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
                Manifest.permission.READ_MEDIA_VIDEO
            )

            else -> arrayOf(
                Manifest.permission.READ_EXTERNAL_STORAGE
            )
        }
    }

    private fun evaluateMediaAccessLevel(): MediaAccessLevel {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
                val hasFull = isPermissionGranted(Manifest.permission.READ_MEDIA_VIDEO)
                val hasPartial = isPermissionGranted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
                when {
                    hasFull -> MediaAccessLevel.FULL
                    hasPartial -> MediaAccessLevel.PARTIAL
                    else -> MediaAccessLevel.DENIED
                }
            }

            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                if (isPermissionGranted(Manifest.permission.READ_MEDIA_VIDEO)) {
                    MediaAccessLevel.FULL
                } else {
                    MediaAccessLevel.DENIED
                }
            }

            else -> {
                if (isPermissionGranted(Manifest.permission.READ_EXTERNAL_STORAGE)) {
                    MediaAccessLevel.FULL
                } else {
                    MediaAccessLevel.DENIED
                }
            }
        }
    }

    private fun isPermissionGranted(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
    }

    private fun openSystemAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null)
        )
        runCatching { startActivity(intent) }
    }

    private fun shareVideo(video: VideoItem) {
        val uri = Uri.parse(video.contentUriString)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = video.mimeType.ifBlank { "video/*" }
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, getString(R.string.player_share_chooser))
        runCatching { startActivity(chooser) }
    }

    private fun applyAppLanguage(language: AppLanguage) {
        val locales = if (language == AppLanguage.SYSTEM) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(language.tag)
        }
        AppCompatDelegate.setApplicationLocales(locales)
    }
}
