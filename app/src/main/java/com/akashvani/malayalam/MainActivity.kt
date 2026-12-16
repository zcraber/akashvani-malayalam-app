package com.akashvani.malayalam

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.akashvani.malayalam.data.ThemePreference
import com.akashvani.malayalam.ui.RadioScreen
import com.akashvani.malayalam.ui.RadioViewModel
import com.akashvani.malayalam.ui.theme.AkashvaniMalayalamTheme

class MainActivity : ComponentActivity() {
    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Media playback works even if notifications are declined */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestNotificationPermissionIfNeeded()

        setContent {
            val radioViewModel: RadioViewModel = viewModel()
            val uiState by radioViewModel.uiState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val isDark = when (uiState.themePreference) {
                ThemePreference.DARK -> true
                ThemePreference.LIGHT -> false
                ThemePreference.SYSTEM -> systemDark
            }

            AkashvaniMalayalamTheme(darkTheme = isDark) {
                RadioScreen(
                    uiState = uiState,
                    isDarkTheme = isDark,
                    onStationClick = radioViewModel::onStationSelected,
                    onPlayPauseClick = radioViewModel::togglePlayPause,
                    onStopClick = radioViewModel::stop,
                    onVolumeChange = radioViewModel::setVolume,
                    onMuteToggle = radioViewModel::toggleMute,
                    onThemeToggle = { radioViewModel.toggleDarkMode(isDark) },
                    onRefreshStreams = radioViewModel::refreshStreams,
                    onSnackbarDismissed = radioViewModel::clearSnackbar
                )
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
