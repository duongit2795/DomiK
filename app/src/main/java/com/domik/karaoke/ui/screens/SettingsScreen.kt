package com.domik.karaoke.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ToggleOff
import androidx.compose.material.icons.filled.ToggleOn
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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

private enum class EditField { API_KEY, WIFI_NAME, WIFI_PASSWORD }

@Composable
fun SettingsScreen(vm: KaraokeViewModel) {
    var editing by remember { mutableStateOf<EditField?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Cài đặt", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)

        SectionTitle("Kết nối điện thoại")
        SettingCard(
            title = "WiFi cho khách",
            description = "Hiện bên dưới mã QR để khách vào mạng rồi quét mã chọn bài.\n" +
                "Tên: ${vm.wifiName.ifBlank { "chưa đặt" }}   ·   Mật khẩu: ${vm.wifiPassword.ifBlank { "chưa đặt" }}",
        ) {
            TvButton("Tên WiFi", { editing = EditField.WIFI_NAME }, icon = Icons.Filled.Wifi)
            TvButton("Mật khẩu WiFi", { editing = EditField.WIFI_PASSWORD }, icon = Icons.Filled.Edit)
        }
        SettingCard(
            title = "Mã kết nối: ${vm.pin}",
            description = buildString {
                append(
                    if (vm.connectedPhones > 0) "Đang có ${vm.connectedPhones} điện thoại kết nối."
                    else "Chưa có điện thoại nào kết nối.",
                )
                vm.serverUrl?.let { append("\nĐịa chỉ gõ tay: ${it.removePrefix("http://")}") }
                vm.serverError?.let { append("\n$it") }
                append("\nĐổi mã sẽ ngắt mọi điện thoại đang kết nối.")
            },
        ) {
            TvButton("Đổi mã kết nối", vm::regeneratePin, icon = Icons.Filled.Refresh)
        }

        SectionTitle("Tìm kiếm")
        SettingCard(
            title = "YouTube API key",
            description = if (vm.apiKey.isBlank()) "Chưa có key, nên chưa tìm bài được." else "Đang dùng: ${maskKey(vm.apiKey)}",
        ) {
            TvButton("Nhập / sửa key", { editing = EditField.API_KEY }, icon = Icons.Filled.VpnKey, primary = vm.apiKey.isBlank())
        }
        SettingCard(
            title = "Tự thêm chữ \"karaoke\" khi tìm",
            description = "Gõ \"Nắng ấm xa dần\" sẽ tìm \"Nắng ấm xa dần karaoke\".",
        ) {
            TvButton(
                if (vm.appendKaraoke) "Đang bật" else "Đang tắt",
                { vm.updateAppendKaraoke(!vm.appendKaraoke) },
                icon = if (vm.appendKaraoke) Icons.Filled.ToggleOn else Icons.Filled.ToggleOff,
            )
        }
        SettingCard(
            title = "Bộ nhớ đệm tìm kiếm",
            description = "Kết quả được lưu 12 giờ để tiết kiệm lượt tìm (quota).",
        ) {
            TvButton("Xóa bộ nhớ đệm", vm::clearSearchCache, icon = Icons.Filled.CleaningServices)
        }

        SettingCard(
            title = "Cách lấy YouTube API key (miễn phí)",
            description = "1. Vào console.cloud.google.com, tạo Project.\n" +
                "2. APIs & Services → Library: bật \"YouTube Data API v3\".\n" +
                "3. Credentials → Create credentials → API key.\n" +
                "4. Giới hạn key chỉ dùng cho YouTube Data API v3.\n" +
                "5. Mỗi ngày được khoảng 100 lần tìm miễn phí.",
        )

        Text(
            "DomiK Karaoke ${BuildConfig.VERSION_NAME}",
            color = Palette.textSecondary,
            style = MaterialTheme.typography.labelMedium,
        )
    }

    when (editing) {
        EditField.API_KEY -> TextInputDialog(
            title = "YouTube API key",
            initial = vm.apiKey,
            placeholder = "AIza…",
            confirmLabel = "Lưu",
            imeAction = ImeAction.Done,
            onConfirm = { editing = null; vm.updateApiKey(it) },
            onDismiss = { editing = null },
        )
        EditField.WIFI_NAME -> TextInputDialog(
            title = "Tên WiFi",
            initial = vm.wifiName,
            placeholder = "Ví dụ: Karaoke_Tang2",
            confirmLabel = "Lưu",
            imeAction = ImeAction.Done,
            onConfirm = { editing = null; vm.updateWifi(it, vm.wifiPassword) },
            onDismiss = { editing = null },
        )
        EditField.WIFI_PASSWORD -> TextInputDialog(
            title = "Mật khẩu WiFi",
            initial = vm.wifiPassword,
            placeholder = "Ví dụ: 66668888",
            confirmLabel = "Lưu",
            imeAction = ImeAction.Done,
            onConfirm = { editing = null; vm.updateWifi(vm.wifiName, it) },
            onDismiss = { editing = null },
        )
        null -> Unit
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = Palette.textSecondary,
        modifier = Modifier.padding(top = 8.dp),
    )
}

/** Thẻ cài đặt: tiêu đề, mô tả, các nút bên dưới (xếp dọc để vừa cả khi màn hình hẹp). */
@Composable
private fun SettingCard(
    title: String,
    description: String,
    actions: (@Composable () -> Unit)? = null,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Palette.surface)
            .padding(16.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(2.dp))
        Text(description, color = Palette.textSecondary, style = MaterialTheme.typography.bodySmall)
        if (actions != null) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { actions() }
        }
    }
}

private fun maskKey(key: String) =
    if (key.length <= 8) "••••" else key.take(4) + "••••••••" + key.takeLast(4)

