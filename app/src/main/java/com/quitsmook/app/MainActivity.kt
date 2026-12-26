package com.quitsmook.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.QuitSmokeRoot

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleRoute(intent)
        setContent {
            QuitSmokeRoot(viewModel)
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleRoute(intent)
    }

    private fun handleRoute(intent: Intent?) {
        val route = intent?.getStringExtra("route") ?: return
        viewModel.pendingRoute = route
        intent.removeExtra("route")
    }
}
