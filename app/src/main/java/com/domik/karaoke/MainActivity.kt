package com.domik.karaoke

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.domik.karaoke.ui.KaraokeApp
import com.domik.karaoke.ui.theme.DomiKTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Không cho TV tự tắt màn hình khi đang hát
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            DomiKTheme {
                KaraokeApp()
            }
        }
    }
}
