package com.domik.karaoke.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.domik.karaoke.KaraokeViewModel
import com.domik.karaoke.ui.theme.Palette

/**
 * Thẻ kết nối điện thoại:
 *   [QR code]
 *   WiFi        Tên WiFi
 *   Mật khẩu    66668888
 *   Mã kết nối  4821
 */
@Composable
fun ConnectCard(
    vm: KaraokeViewModel,
    modifier: Modifier = Modifier,
    qrSize: Dp = 120.dp,
    background: Color = Palette.surface,
) {
    val url = vm.phoneUrl
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(qrSize)
                .clip(RoundedCornerShape(6.dp))
                .background(Color.White)
                .padding(6.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (url != null) {
                QrCode(url, Modifier.fillMaxSize())
            } else {
                Text(
                    vm.serverError ?: "Đang chờ mạng…",
                    color = Color.Black,
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        InfoLine("WiFi", vm.wifiName)
        InfoLine("Mật khẩu", vm.wifiPassword)
        InfoLine("Mã kết nối", vm.pin, highlight = true)
    }
}

@Composable
private fun InfoLine(label: String, value: String, highlight: Boolean = false) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Palette.textSecondary)
        Spacer(Modifier.weight(1f))
        Text(
            value.ifBlank { "Chưa đặt" },
            style = if (highlight) MaterialTheme.typography.titleSmall else MaterialTheme.typography.labelMedium,
            fontWeight = if (highlight) FontWeight.Bold else FontWeight.Medium,
            color = when {
                value.isBlank() -> Palette.textSecondary
                highlight -> Palette.accent
                else -> Palette.textPrimary
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
