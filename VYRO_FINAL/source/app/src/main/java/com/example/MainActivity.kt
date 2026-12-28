package com.example

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.LocalAppPrefs
import com.example.core.PreferencesManager
import com.example.core.VyroNotificationHelper
import com.example.domain.model.ThemeMode
import com.example.ui.navigation.PendingDeepLink
import com.example.ui.navigation.VyroRootApp
import com.example.ui.theme.VyroTheme
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : ComponentActivity() {
    private var deepLinkState = mutableStateOf<PendingDeepLink?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        deepLinkState.value = extractDeepLink(intent)

        val prefsManager = PreferencesManager(applicationContext)

        setContent {
            val prefs by prefsManager.prefs.collectAsStateWithLifecycle(initialValue = LocalAppPrefs())
            val deepLink by deepLinkState
            val scope = rememberCoroutineScope()
            val isArabic = prefs.language == "ar"
            val darkTheme = when (prefs.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            val localizedContext = remember(prefs.language, this) {
                createLocalizedActivityWrapper(this, prefs.language)
            }

            CompositionLocalProvider(LocalContext provides localizedContext) {
                VyroTheme(darkTheme = darkTheme, isArabic = isArabic) {
                    VyroRootApp(
                        isArabic = isArabic,
                        themeMode = prefs.themeMode,
                        notifyFriendRequests = prefs.notifyFriendRequests,
                        notifyFriendAccepted = prefs.notifyFriendAccepted,
                        notifyFriendRejected = prefs.notifyFriendRejected,
                        notifyNewMessages = prefs.notifyNewMessages,
                        notifyIncomingCalls = prefs.notifyIncomingCalls,
                        notifyMissedCalls = prefs.notifyMissedCalls,
                        notifyCallUpdates = prefs.notifyCallUpdates,
                        pendingDeepLink = deepLink,
                        onConsumeDeepLink = { deepLinkState.value = null },
                        onSetLanguage = { lang -> scope.launch { prefsManager.setLanguage(lang) } },
                        onSetThemeMode = { mode -> scope.launch { prefsManager.setThemeMode(mode) } },
                        onSetNotifyRequests = { on -> scope.launch { prefsManager.setNotifyFriendRequests(on) } },
                        onSetNotifyAccepted = { on -> scope.launch { prefsManager.setNotifyFriendAccepted(on) } },
                        onSetNotifyRejected = { on -> scope.launch { prefsManager.setNotifyFriendRejected(on) } },
                        onSetNotifyMessages = { on -> scope.launch { prefsManager.setNotifyNewMessages(on) } },
                        onSetNotifyIncomingCalls = { on -> scope.launch { prefsManager.setNotifyIncomingCalls(on) } },
                        onSetNotifyMissedCalls = { on -> scope.launch { prefsManager.setNotifyMissedCalls(on) } },
                        onSetNotifyCallUpdates = { on -> scope.launch { prefsManager.setNotifyCallUpdates(on) } }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractDeepLink(intent)?.let { deepLinkState.value = it }
    }

    private fun extractDeepLink(intent: Intent?): PendingDeepLink? {
        val type = intent?.getStringExtra(VyroNotificationHelper.EXTRA_OPEN_TYPE) ?: return null
        return PendingDeepLink(
            type = type,
            targetId = intent.getStringExtra(VyroNotificationHelper.EXTRA_TARGET_ID).orEmpty(),
            actorUid = intent.getStringExtra(VyroNotificationHelper.EXTRA_ACTOR_UID).orEmpty(),
            actorName = intent.getStringExtra(VyroNotificationHelper.EXTRA_ACTOR_NAME).orEmpty(),
            actorUsername = intent.getStringExtra(VyroNotificationHelper.EXTRA_ACTOR_USERNAME).orEmpty(),
            actorColor = intent.getStringExtra(VyroNotificationHelper.EXTRA_ACTOR_COLOR).orEmpty().ifBlank { "#009E66" }
        )
    }

    private fun createLocalizedActivityWrapper(base: Context, language: String): Context {
        val locale = Locale.forLanguageTag(if (language == "en") "en" else "ar")
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
        val configContext = base.createConfigurationContext(config)
        return object : ContextWrapper(base) {
            override fun getResources(): Resources = configContext.resources
        }
    }
}
