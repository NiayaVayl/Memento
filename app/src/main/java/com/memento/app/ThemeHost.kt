package com.memento.app

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import android.view.PixelCopy
import android.view.View
import android.view.Window
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.content.edit
import androidx.core.view.WindowCompat
import com.memento.core.designsystem.theme.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

private class Reveal(val image: ImageBitmap, val origin: Offset) {
    val radius = revealRadius(image.width.toFloat(), image.height.toFloat(), origin)
    val progress = Animatable(0f)
    val mask = Path()
}

@Composable
internal fun ThemeHost(content: @Composable () -> Unit) {
    val context = LocalContext.current.applicationContext
    val prefs = remember(context) { context.getSharedPreferences("appearance", Context.MODE_PRIVATE) }
    var mode by remember {
        val saved = prefs.getString("theme", null)
        mutableStateOf(ThemeMode.entries.find { it.name == saved } ?: ThemeMode.System)
    }
    val systemDark = isSystemInDarkTheme()
    val dark = mode.isDark(systemDark)
    val window = LocalActivity.current?.window
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var reveal by remember { mutableStateOf<Reveal?>(null) }
    var capturing by remember { mutableStateOf(false) }

    val change: (ThemeMode, Offset?) -> Unit = { next, origin ->
        if (mode != next && !capturing && reveal == null) {
            capturing = true
            scope.launch {
                try {
                    if (origin != null && window != null && next.isDark(systemDark) != dark &&
                        ValueAnimator.areAnimatorsEnabled()
                    ) {
                        capture(window, view)?.let { reveal = Reveal(it, origin) }
                    }
                    mode = next
                    prefs.edit { putString("theme", next.name) }
                } finally {
                    capturing = false
                }
            }
        }
    }

    LaunchedEffect(reveal) {
        reveal?.let {
            it.progress.animateTo(1f, tween(520, easing = MementoMotion.Standard))
            reveal = null
        }
    }
    LaunchedEffect(window, dark, reveal) {
        val bars = WindowCompat.getInsetsController(window ?: return@LaunchedEffect, view)
        val transition = reveal
        // System icons are outside PixelCopy. Change each bar when the circle reaches it.
        snapshotFlow {
            fun lightBackground(y: Float): Boolean {
                if (transition == null) return !dark
                val distance = (Offset(transition.image.width / 2f, y) - transition.origin).getDistance()
                return if (transition.radius * transition.progress.value >= distance) !dark else dark
            }
            lightBackground(0f) to lightBackground(view.height.toFloat())
        }.collect { (top, bottom) ->
            bars.isAppearanceLightStatusBars = top
            bars.isAppearanceLightNavigationBars = bottom
        }
    }

    CompositionLocalProvider(LocalThemeMode provides mode, LocalChangeTheme provides change) {
        MementoTheme(dark) {
            // One live NavHost. The previous frame stays at 1:1 underneath the clipped new theme.
            Box(Modifier.fillMaxSize().drawWithContent {
                val old = reveal
                if (old == null || old.image.width.toFloat() != size.width || old.image.height.toFloat() != size.height) {
                    drawContent()
                } else {
                    drawImage(old.image)
                    old.mask.reset()
                    old.mask.addOval(androidx.compose.ui.geometry.Rect(old.origin, old.radius * old.progress.value))
                    clipPath(old.mask) { this@drawWithContent.drawContent() }
                }
            }) { content() }
        }
    }
}

/** Copy only the app surface. Skip the effect on unavailable surfaces or unusually large windows. */
private suspend fun capture(window: Window, view: View): ImageBitmap? {
    val w = view.width
    val h = view.height
    if (!view.isAttachedToWindow || w <= 0 || h <= 0 || w.toLong() * h > 5_000_000) return null
    val location = IntArray(2)
    view.getLocationInWindow(location)
    val bounds = Rect(location[0], location[1], location[0] + w, location[1] + h)
    val bitmap = try {
        Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    } catch (_: OutOfMemoryError) {
        return null
    }
    return suspendCancellableCoroutine { continuation ->
        try {
            PixelCopy.request(window, bounds, bitmap, { result ->
                continuation.resume(if (result == PixelCopy.SUCCESS) bitmap.asImageBitmap() else null)
            }, view.handler)
        } catch (_: IllegalArgumentException) {
            continuation.resume(null)
        }
    }
}
