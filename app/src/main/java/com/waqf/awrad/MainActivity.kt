package com.waqf.awrad

import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.waqf.awrad.data.WindowTint
import com.waqf.awrad.notify.Reminders
import com.waqf.awrad.ui.AwradApp

class MainActivity : ComponentActivity() {

    /** The session a reminder asked for, consumed once by the navigation. */
    private val openSession = mutableStateOf<String?>(null)

    /** يُرفع حين تُرسم أولُ شاشةٍ باللوحة الصحيحة، فتنصرف شاشةُ الإقلاع. */
    private val ready = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()

        // قبل أيّ رسم: تُصبغ النافذةُ بلون اللوحة المحفوظ، فلا يومض لونٌ غيرُه.
        // انظر data/WindowTint.kt.
        window.setBackgroundDrawable(
            ColorDrawable(WindowTint.read(this, getColor(R.color.window_bg)))
        )
        // وتبقى شاشةُ الإقلاع حتى تُرسم أولُ شاشةٍ فعلًا، فلا تظهر نافذةٌ فارغة.
        splash.setKeepOnScreenCondition { !ready.value }

        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        openSession.value = intent?.getStringExtra(Reminders.EXTRA_SESSION)
        setContent {
            AwradApp(
                openSession = openSession.value,
                onSessionOpened = { openSession.value = null },
                onFirstFrame = { ready.value = true },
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
