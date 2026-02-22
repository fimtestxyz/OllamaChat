package com.ollamachat

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.hilt.navigation.compose.hiltViewModel
import com.ollamachat.data.local.PreferencesManager
import com.ollamachat.ui.theme.AppTheme
import com.ollamachat.ui.theme.OllamaChatTheme
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class OllamaChatApp : Application()
