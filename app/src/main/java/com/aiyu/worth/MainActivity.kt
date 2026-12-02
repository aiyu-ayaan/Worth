package com.aiyu.worth

import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import com.aiyu.worth.ui.WorthApp
import dagger.hilt.android.AndroidEntryPoint

/** A [FragmentActivity] because BiometricPrompt needs one (D28). */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        // Money never appears in screenshots, screen recordings or the Recents preview (D28).
        // Debug builds skip it so the emulator can be screenshotted; release always has it.
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        setContent { WorthApp() }
    }
}
