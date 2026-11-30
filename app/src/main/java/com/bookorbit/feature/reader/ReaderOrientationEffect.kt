package com.bookorbit.feature.reader

import android.content.pm.ActivityInfo
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import com.bookorbit.core.settings.ReadingOrientation

@Composable
internal fun ReaderOrientationEffect(orientation: ReadingOrientation) {
    val activity = LocalContext.current.findActivity() ?: return
    val original = rememberSaveable { activity.requestedOrientation }
    DisposableEffect(activity) {
        onDispose {
            if (!activity.isChangingConfigurations && !activity.isFinishing)
                activity.requestedOrientation = original
        }
    }
    LaunchedEffect(activity, orientation) {
        activity.requestedOrientation =
            when (orientation) {
                ReadingOrientation.SYSTEM -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                ReadingOrientation.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                ReadingOrientation.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
    }
}
