package com.aiyu.worth

import android.os.Bundle
import android.view.animation.AnimationUtils
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.aiyu.worth.ui.WorthApp
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    // Read on the main thread only, by the splash screen's pre-draw check.
    private var contentReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        // Hold the system splash until the first frame of real content, then leave with an emphasized exit (Findex pattern).
        installSplashScreen().apply {
            setKeepOnScreenCondition { !contentReady }
            setOnExitAnimationListener { provider ->
                val exit = AnimationUtils.loadInterpolator(this@MainActivity, R.interpolator.emphasized_accelerate)
                provider.iconView.animate().alpha(0f).scaleX(0.9f).scaleY(0.9f).setDuration(SPLASH_EXIT_MS).setInterpolator(exit)
                provider.view.animate().alpha(0f).setDuration(SPLASH_EXIT_MS).setInterpolator(exit).withEndAction { provider.remove() }
            }
        }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { WorthApp(onReady = { contentReady = true }) }
    }

    private companion object {
        const val SPLASH_EXIT_MS = 200L // M3 emphasized accelerate exit duration
    }
}
