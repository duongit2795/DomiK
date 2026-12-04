package com.domik.karaoke.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.domik.karaoke.KaraokeViewModel
import com.domik.karaoke.ui.components.QrCode
import com.domik.karaoke.ui.components.TvButton
import com.domik.karaoke.ui.theme.Palette

@Composable
fun ConnectScreen(vm: KaraokeViewModel) {
    val url = vm.phoneUrl

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
    ) {
        Text("Chọn bài bằng điện thoại", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(
            "Không cần cài app. Nhiều người có thể kết nối cùng lúc.",
            color = Palette.textSecondary,
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.height(24.dp))

        Row(verticalAlignment = Alignment.Top) {
            Box(
                Modifier
                    .size(260.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.White)
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    url != null -> QrCode(url, Modifier.fillMaxSize())
                    vm.serverError != null -> Text(
                        vm.serverError.orEmpty(),
                        color = Color.Black,
                        textAlign = TextAlign.Center,
                    )
                    else -> CircularProgressIndicator(color = Palette.primary)
                }
            }

            Spacer(Modifier.width(32.dp))

            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Step("1", "Kết nối điện thoại vào cùng mạng Wi-Fi với TV.")
                Step("2", "Mở Camera (hoặc Zalo) quét mã QR bên cạnh.")
                Step("3", "Tìm bài, bấm ＋ để thêm vào hàng chờ trên TV.")

                Spacer(Modifier.height(4.dp))
                if (url != null) {
                    Text("Hoặc mở trình duyệt và gõ:", color = Palette.textSecondary)
                    Text(
                        vm.serverUrl.orEmpty().removePrefix("http://"),
                        color = Palette.accent,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Mã PIN: ", color = Palette.textSecondary, fontSize = 22.sp)
                        Text(vm.pin, color = Palette.textPrimary, fontSize = 30.sp, fontWeight = FontWeight.Black)
                    }
                }
                Text(
                    if (vm.connectedPhones > 0) "📱 Đang kết nối: ${vm.connectedPhones} điện thoại"
                    else "Chưa có điện thoại nào kết nối",
                    color = if (vm.connectedPhones > 0) Palette.primary else Palette.textSecondary,
                    style = MaterialTheme.typography.titleMedium,
                )
                TvButton("Đổi mã PIN (ngắt tất cả)", vm::regeneratePin, icon = Icons.Filled.Refresh)
            }
        }
    }
}

@Composable
private fun Step(number: String, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Palette.primary),
            contentAlignment = Alignment.Center,
        ) {
            Text(number, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(14.dp))
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}
