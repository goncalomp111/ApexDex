package com.apexdex.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apexdex.app.core.datastore.SessionState
import com.apexdex.app.core.device.LocalImageTargetSizePx
import com.apexdex.app.navigation.AppNavGraph
import com.apexdex.app.ui.theme.ApexDexTheme

class MainActivity : ComponentActivity() {

    private val pendingDeepLinkUri = mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingDeepLinkUri.value = intent?.data

        val container = (application as ApexDexApplication).container

        setContent {
            val sessionState by container.sessionManager.sessionFlow.collectAsStateWithLifecycle(
                initialValue = SessionState()
            )
            val adaptationProfile by container.deviceAdaptationMonitor.profile.collectAsStateWithLifecycle()
            CompositionLocalProvider(
                LocalImageTargetSizePx provides adaptationProfile.coilTargetSizePx
            ) {
                ApexDexTheme(themeMode = sessionState.themeMode) {
                    AppNavGraph(
                        container = container,
                        sessionState = sessionState,
                        deepLinkUri = pendingDeepLinkUri.value,
                        onDeepLinkConsumed = { pendingDeepLinkUri.value = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingDeepLinkUri.value = intent.data
    }
}
