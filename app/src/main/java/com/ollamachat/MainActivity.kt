package com.ollamachat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val theme by preferencesManager.theme.collectAsState(initial = AppTheme.LIGHT)

            OllamaChatTheme(theme = theme) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    OllamaChatNavigation()
                }
            }
        }
    }
}
