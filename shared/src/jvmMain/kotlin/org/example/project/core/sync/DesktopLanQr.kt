package org.example.project.core.sync

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.awt.image.BufferedImage

@Composable
actual fun LanPairingQrCode(ip: String, secret: String) {
    if (!isPrivateLanAddress(ip) || !isLanSecret(secret)) return
    val payload = createLanPairingCode(ip, secret)
    val image = remember(payload) {
        val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 240, 240)
        val bitmap = BufferedImage(matrix.width, matrix.height, BufferedImage.TYPE_INT_ARGB)
        for (y in 0 until matrix.height) for (x in 0 until matrix.width) {
            bitmap.setRGB(x, y, if (matrix[x, y]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt())
        }
        bitmap.toComposeImageBitmap()
    }
    Image(bitmap = image, contentDescription = "Kod QR do sparowania telefonu",
        modifier = Modifier.size(198.dp))
}

@Composable
actual fun rememberLanQrScanner(
    onScanned: (String) -> Unit,
    onError: (String) -> Unit,
): (() -> Unit)? = null
