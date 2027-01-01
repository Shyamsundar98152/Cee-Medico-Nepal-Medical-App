package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.core.common.NotificationsHelper
import com.example.feature.navigation.CeeMedicoApp

class MainActivity : ComponentActivity() {

    private var pendingDeepLinkRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingDeepLinkRoute = intent?.getStringExtra(NotificationsHelper.EXTRA_DEEP_LINK_ROUTE)

        val appContainer = (application as CeeMedicoApplication).container
        setContent {
            CeeMedicoApp(
                container = appContainer,
                pendingDeepLinkRoute = pendingDeepLinkRoute,
                onDeepLinkConsumed = { pendingDeepLinkRoute = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val route = intent.getStringExtra(NotificationsHelper.EXTRA_DEEP_LINK_ROUTE)
        if (!route.isNullOrBlank()) {
            pendingDeepLinkRoute = route
        }
    }
}
