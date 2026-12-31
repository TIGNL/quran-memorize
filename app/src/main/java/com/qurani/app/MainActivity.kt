package com.qurani.app

import android.app.Application
import android.content.Intent
import android.os.Bundle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent

// Holds the player for the whole process, not for one activity.
class QuraniApplication : Application(), ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()
}

class MainActivity : ComponentActivity() {
    private val vm by lazy {
        ViewModelProvider(
            application as QuraniApplication,
            ViewModelProvider.AndroidViewModelFactory.getInstance(application),
        )[PlayerViewModel::class.java]
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            QuraniApp(vm)
        }
        openFromNotification(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openFromNotification(intent)
    }

    private fun openFromNotification(intent: Intent) {
        if (intent.getBooleanExtra(PlaybackService.SHOW_PLAYER, false)) vm.showPlayer()
    }
}
