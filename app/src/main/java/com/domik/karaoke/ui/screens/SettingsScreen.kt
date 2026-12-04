package com.domik.karaoke.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ToggleOff
import androidx.compose.material.icons.filled.ToggleOn
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.domik.karaoke.BuildConfig
import com.domik.karaoke.KaraokeViewModel
import com.domik.karaoke.ui.components.TextInputDialog
import com.domik.karaoke.ui.components.TvButton
import com.domik.karaoke.ui.theme.Palette

@Composable
fun SettingsScreen(vm: KaraokeViewModel) {
    var editKey by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Cài đặt", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)

        SettingCard(
            title = "YouTube API key",
            description = if (vm.apiKey.isBlank()) {
                "Chưa có key, nên chưa tìm bài được."
            } else {
                "Đang dùng: ${maskKey(vm.apiKey)}"
            },
        ) {
            TvButton("Nhập / sửa key", { editKey = true }, icon = Icons.Filled.VpnKey, primary = vm.apiKey.isBlank())
        }

        SettingCard(
            title = "Tự thêm chữ \"karaoke\" khi tìm",
            description = "Gõ \"Nắng ấm xa dần\" sẽ tìm \"Nắng ấm xa dần karaoke\" để ra đúng video karaoke.",
        ) {
            TvButton(
                if (vm.appendKaraoke) "Đang BẬT" else "Đang TẮT",
                { vm.updateAppendKaraoke(!vm.appendKaraoke) },
                icon = if (vm.appendKaraoke) Icons.Filled.ToggleOn else Icons.Filled.ToggleOff,
            )
        }

        SettingCard(
            title = "Bộ nhớ đệm tìm kiếm",
            description = "Kết quả được lưu 12 giờ để tiết kiệm lượt tìm (quota). Xóa đi nếu muốn thấy kết quả mới nhất.",
        ) {
            TvButton("Xóa bộ nhớ đệm", vm::clearSearchCache, icon = Icons.Filled.CleaningServices)
        }

        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Palette.surface)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("Cách lấy YouTube API key (miễn phí)", style = MaterialTheme.typography.titleMedium)
            listOf(
                "1. Vào console.cloud.google.com, tạo một Project mới.",
                "2. Vào \"APIs & Services\" → \"Library\", bật \"YouTube Data API v3\".",
                "3. Vào \"Credentials\" → \"Create credentials\" → \"API key\".",
                "4. Ở phần giới hạn key, chọn chỉ cho \"YouTube Data API v3\".",
                "5. Mỗi ngày được khoảng 100 lần tìm miễn phí.",
            ).forEach {
                Text(it, color = Palette.textSecondary, style = MaterialTheme.typography.bodyMedium)
            }
        }

        Text(
            "DomiK Karaoke ${BuildConfig.VERSION_NAME}",
            color = Palette.textSecondary,
            style = MaterialTheme.typography.labelMedium,
        )
    }

    if (editKey) {
        TextInputDialog(
            title = "Nhập YouTube API key",
            initial = vm.apiKey,
            placeholder = "AIza…",
            confirmLabel = "Lưu",
            imeAction = ImeAction.Done,
            onConfirm = {
                editKey = false
                vm.updateApiKey(it)
            },
            onDismiss = { editKey = false },
        )
    }
}

@Composable
private fun SettingCard(title: String, description: String, action: @Composable () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Palette.surface)
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(description, color = Palette.textSecondary, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.width(16.dp))
        action()
    }
}

private fun maskKey(key: String) =
    if (key.length <= 8) "••••" else key.take(4) + "••••••••" + key.takeLast(4)
