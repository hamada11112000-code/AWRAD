package com.waqf.awrad

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.waqf.awrad.notify.Reminders
import com.waqf.awrad.ui.AwradApp

class MainActivity : ComponentActivity() {

    /** The session a reminder asked for, consumed once by the navigation. */
    private val openSession = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        openSession.value = intent?.getStringExtra(Reminders.EXTRA_SESSION)
        setContent {
            AwradApp(
                openSession = openSession.value,
                onSessionOpened = { openSession.value = null },
            )
        }
    }

    /** A reminder tapped while the app is already open comes through here, not onCreate. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openSession.value = intent.getStringExtra(Reminders.EXTRA_SESSION)
    }
}
