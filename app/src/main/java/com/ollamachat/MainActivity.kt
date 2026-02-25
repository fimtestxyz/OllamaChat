package com.ollamachat

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.ollamachat.ui.navigation.OllamaChatNavigation
import com.ollamachat.ui.theme.AppTheme
import com.ollamachat.ui.theme.OllamaChatTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var preferencesManager: com.ollamachat.data.local.PreferencesManager

    private var sharedUrl by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        sharedUrl = extractSharedUrl(intent)

        setContent {
            val theme by preferencesManager.theme.collectAsState(initial = AppTheme.LIGHT)

            OllamaChatTheme(theme = theme) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    OllamaChatNavigation(sharedUrl = sharedUrl) {
                        sharedUrl = null
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        sharedUrl = extractSharedUrl(intent)
    }

    private fun extractSharedUrl(intent: Intent?): String? {
        if (intent == null) return null
        return when (intent.action) {
            Intent.ACTION_SEND -> {
                if (intent.type?.startsWith("text") == true) {
                    intent.getStringExtra(Intent.EXTRA_TEXT)
                        ?.lines()
                        ?.firstOrNull { it.trim().startsWith("http") }
                        ?.trim()
                } else null
            }
            Intent.ACTION_VIEW -> intent.dataString
            else -> null
        }
    }
}
