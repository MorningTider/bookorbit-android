package com.bookorbit.feature.requests

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import com.bookorbit.R
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

internal fun scannedBookIsbn(value: String?): String? {
    val normalized = value?.trim()?.replace("-", "")?.replace(" ", "") ?: return null
    return normalized.takeIf {
        it.length == 13 && (it.startsWith("978") || it.startsWith("979")) && validRequestIsbn(it)
    }
}

@Composable
internal fun RequestBarcodeButton(
    enabled: Boolean,
    compact: Boolean = false,
    onIsbn: (String) -> Unit,
) {
    val context = LocalContext.current
    val latestResult by rememberUpdatedState(onIsbn)
    var error by remember { mutableStateOf<Int?>(null) }
    val prompt = stringResource(R.string.requests_scan_prompt)
    val scanner =
        rememberLauncherForActivityResult(ScanContract()) { result ->
            if (result.contents != null) {
                val isbn = scannedBookIsbn(result.contents)
                if (isbn == null) error = R.string.requests_scan_invalid else latestResult(isbn)
            }
        }
    fun scan() {
        scanner.launch(
            ScanOptions()
                .setDesiredBarcodeFormats(ScanOptions.EAN_13)
                .setPrompt(prompt)
                .setBeepEnabled(false)
                .setBarcodeImageEnabled(false)
                .setOrientationLocked(false)
        )
    }
    val permission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) scan() else error = R.string.requests_scan_permission
        }
    val launch = {
        error = null
        if (
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
            scan()
        else permission.launch(Manifest.permission.CAMERA)
    }
    if (compact)
        IconButton(onClick = launch, enabled = enabled) {
            Icon(
                Icons.Outlined.QrCodeScanner,
                contentDescription = stringResource(R.string.requests_scan_isbn),
            )
        }
    else
        TextButton(onClick = launch, enabled = enabled) {
            Text(stringResource(R.string.requests_scan_isbn))
        }
    error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
}
