package edu.bu.cs501.habitable

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import edu.bu.cs501.habitable.di.AppContainer
import edu.bu.cs501.habitable.service.ViolationAlert
import edu.bu.cs501.habitable.ui.navigation.DeepLink
import edu.bu.cs501.habitable.ui.navigation.HabitableNavHost
import edu.bu.cs501.habitable.ui.theme.HabitableTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * Single activity. Compose owns the whole UI; configuration changes are handled
 * by Compose + ViewModel, and the manifest keeps the activity alive on rotation
 * so the sensor flow and chart state are not rebuilt.
 *
 * Notification buttons ("Open issue", "Add photo") arrive as intent extras, either
 * when the app starts or, if it is already open, through onNewIntent.
 */
class MainActivity : ComponentActivity() {

    private val deepLink = MutableStateFlow<DeepLink?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Only on a fresh start: after rotation the link was already handled.
        if (savedInstanceState == null) deepLink.value = deepLinkFrom(intent)
        val container = HabitableApp.container(this)
        setContent {
            HabitableTheme {
                Surface(Modifier.fillMaxSize()) {
                    val link by deepLink.collectAsStateWithLifecycle()
                    HabitableRoot(container, link, onDeepLinkHandled = { deepLink.value = null })
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deepLinkFrom(intent)?.let { deepLink.value = it }
    }

    private fun deepLinkFrom(intent: Intent?): DeepLink? {
        val id = intent?.getLongExtra(ViolationAlert.EXTRA_ISSUE_ID, -1L) ?: -1L
        if (id <= 0L) return null
        return DeepLink(issueId = id, addPhoto = intent?.getBooleanExtra(ViolationAlert.EXTRA_ADD_PHOTO, false) == true)
    }
}

@Composable
private fun HabitableRoot(container: AppContainer, deepLink: DeepLink?, onDeepLinkHandled: () -> Unit) {
    // Decide the start destination once: setup until an apartment exists.
    val onboarded by container.settings.settings.map { it.onboarded }.collectAsStateWithLifecycle(initialValue = null)
    when (onboarded) {
        null -> Unit // one frame while DataStore loads; avoids flashing the wrong screen
        else -> HabitableNavHost(
            container = container,
            startAtSetup = onboarded == false,
            deepLink = deepLink,
            onDeepLinkHandled = onDeepLinkHandled,
        )
    }
}
