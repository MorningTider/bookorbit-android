package com.bookorbit.feature.requests

import android.Manifest
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.bookorbit.R
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class RequestBarcodeIntegrationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun launchesCameraScannerAndCancellationDoesNotChangeQuery() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        instrumentation.uiAutomation.grantRuntimePermission(
            context.packageName,
            Manifest.permission.CAMERA,
        )
        var selected: String? = null
        try {
            compose.setContent { MaterialTheme { RequestBarcodeButton(true) { selected = it } } }
            compose.onNodeWithText(context.getString(R.string.requests_scan_isbn)).performClick()
            compose.waitUntil(10000) {
                var scanning = false
                instrumentation.runOnMainSync {
                    scanning =
                        ActivityLifecycleMonitorRegistry.getInstance()
                            .getActivitiesInStage(Stage.RESUMED)
                            .any {
                                it.javaClass.name ==
                                    "com.journeyapps.barcodescanner.CaptureActivity"
                            }
                }
                scanning
            }
            Espresso.pressBackUnconditionally()
            compose.onNodeWithText(context.getString(R.string.requests_scan_isbn)).assertExists()
            assertNull(selected)
        } finally {
            // The runner restores permission through ADB after instrumentation exits;
            // revocation here would terminate the instrumented process.
        }
    }
}
