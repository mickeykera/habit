package com.habittracker.app.ui.components

import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.ComponentDialog
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCompositionContext
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat

/**
 * A dialog that covers the whole screen, system bars included; the content adds its own insets.
 * Compose's own Dialog sizes its window from the screen's dp height, which counts the system
 * bars on Android 15 but not before, so its bottom edge ends up behind the navigation bar.
 */
@Composable
fun FullScreenDialog(onBack: () -> Unit, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val parentComposition = rememberCompositionContext()
    val currentOnBack by rememberUpdatedState(onBack)
    val currentContent by rememberUpdatedState(content)

    val dialog = remember(context) {
        ComponentDialog(context, android.R.style.Theme_Material_Light_NoActionBar).apply {
            setCanceledOnTouchOutside(false)
            onBackPressedDispatcher.addCallback { currentOnBack() }
            setContentView(
                ComposeView(context).apply {
                    setParentCompositionContext(parentComposition)
                    setContent { currentContent() }
                }
            )
            window?.apply {
                setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                @Suppress("DEPRECATION")
                setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
                WindowCompat.setDecorFitsSystemWindows(this, false)
                @Suppress("DEPRECATION")
                statusBarColor = android.graphics.Color.TRANSPARENT
                // The content is light, so the clock and icons need to be dark
                WindowCompat.getInsetsController(this, decorView).apply {
                    isAppearanceLightStatusBars = true
                    isAppearanceLightNavigationBars = true
                }
            }
        }
    }

    DisposableEffect(dialog) {
        dialog.show()
        onDispose { dialog.dismiss() }
    }
}
