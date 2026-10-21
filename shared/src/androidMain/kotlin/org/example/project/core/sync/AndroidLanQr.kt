package org.example.project.core.sync

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

@Composable
actual fun LanPairingQrCode(ip: String, secret: String) { /* Android is the client. */ }

@Composable
actual fun rememberLanQrScanner(
    onScanned: (String) -> Unit,
    onError: (String) -> Unit,
): (() -> Unit)? {
    val context = LocalContext.current
    val scanner = remember(context) {
        GmsBarcodeScanning.getClient(
            context,
            GmsBarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                .build(),
        )
    }
    return {
        scanner.startScan()
            .addOnSuccessListener { barcode ->
                val raw = barcode.rawValue.orEmpty()
                if (parseLanPairingCode(raw) != null) onScanned(raw)
                else onError("Ten kod QR nie należy do Biblioteki.")
            }
            .addOnFailureListener { onError(it.message ?: "Skaner wymaga usług Google Play.") }
    }
}
