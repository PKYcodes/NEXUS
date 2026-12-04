package com.nexus.attendance

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.attendance.domain.model.AppPreferences
import com.nexus.attendance.domain.model.ThemeMode
import com.nexus.attendance.navigation.NexusAppRoot
import com.nexus.attendance.ui.components.AppLockOverlay
import com.nexus.attendance.ui.components.launchDeviceUnlock
import com.nexus.attendance.ui.theme.NexusAppTheme

class MainActivity : ComponentActivity() {

    private var isAppUnlocked by mutableStateOf(false)
    private var lockErrorMessage by mutableStateOf<String?>(null)
    private var backgroundedAtMillis: Long = 0L

    private val legacyCredentialLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            isAppUnlocked = true
            lockErrorMessage = null
        } else {
            lockErrorMessage = "Device verification canceled. Tap Unlock to retry."
        }
    }

    override fun onStop() {
        super.onStop()
        backgroundedAtMillis = System.currentTimeMillis()
    }

    override fun onStart() {
        super.onStart()
        if (backgroundedAtMillis > 0L && System.currentTimeMillis() - backgroundedAtMillis > 30_000L) {
            isAppUnlocked = false
        }
    }

    private fun triggerUnlockPrompt() {
        lockErrorMessage = null
        launchDeviceUnlock(
            activity = this,
            onLaunchLegacyIntent = { intent -> legacyCredentialLauncher.launch(intent) },
            onUnlocked = {
                isAppUnlocked = true
                lockErrorMessage = null
            },
            onError = { err ->
                lockErrorMessage = err
            }
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        val container = (application as NexusApplication).container

        setContent {
            val prefs by container.repository.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = AppPreferences()
            )
            val systemDark = isSystemInDarkTheme()
            val isDark = when (prefs.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> systemDark
            }

            LaunchedEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    }
                )
            }

            val needsUnlock = prefs.biometricLockEnabled && prefs.isLoggedIn && !isAppUnlocked

            LaunchedEffect(needsUnlock) {
                if (needsUnlock) {
                    triggerUnlockPrompt()
                }
            }

            NexusAppTheme(themeMode = prefs.themeMode) {
                if (needsUnlock) {
                    AppLockOverlay(
                        errorMessage = lockErrorMessage,
                        onUnlockClick = { triggerUnlockPrompt() }
                    )
                } else {
                    NexusAppRoot(container = container)
                }
            }
        }
    }
}
