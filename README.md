# DomiK Karaoke – App karaoke cho Android TV

App karaoke chạy trên Android TV / Android Box. Tìm và phát video karaoke từ YouTube, điều khiển hoàn toàn bằng remote.

## Tính năng (bản 0.1)

| Tính năng | Mô tả |
|---|---|
| Tìm bài | Ô tìm kiếm dùng bàn phím ảo của TV, có **tìm bằng giọng nói** (tiếng Việt) |
| Thể loại nhanh | Nhạc trẻ, Bolero, Trữ tình, Song ca, Tone nam/nữ, Remix… |
| Hàng chờ | Thêm bài, **ưu tiên** (hát kế tiếp), đưa lên đầu, xóa, trộn bài, xóa hết |
| Hát | Toàn màn hình, thanh điều khiển tự ẩn: hát lại, tua ±10s, tạm dừng, **bài tiếp** |
| Bài tiếp theo | Luôn hiện ở góc trên khi đang hát |
| Video mini | Bấm Back khi đang hát: nhạc vẫn chạy ở góc trái, vừa hát vừa chọn bài |
| Yêu thích / Đã hát | Lưu lại trên TV |
| Tự chuyển bài | Hết bài tự chuyển bài tiếp; video bị chặn nhúng thì tự bỏ qua |
| Lưu hàng chờ | Tắt app mở lại vẫn còn hàng chờ |
| Tiết kiệm quota | Kết quả tìm được lưu đệm 12 giờ |

## Phím remote

| Ở đâu | Phím | Tác dụng |
|---|---|---|
| Chọn bài | OK trên một bài | Mở menu: Hát ngay / Thêm vào hàng chờ / Ưu tiên / Yêu thích |
| Chọn bài | Back | Quay về màn hình hát (nếu đang có bài) |
| Đang hát | Phím bất kỳ | Hiện thanh điều khiển |
| Đang hát | Back | Ra ngoài chọn bài (nhạc vẫn phát) |
| Đang hát | Play/Pause, Next, FF/REW, CH+ | Dùng được mọi lúc |

## Cách chạy

1. Cài **Android Studio** (bản mới nhất).
2. Lấy **YouTube API key** miễn phí:
   - Vào https://console.cloud.google.com, tạo Project.
   - *APIs & Services → Library*, bật **YouTube Data API v3**.
   - *Credentials → Create credentials → API key*. Phần giới hạn chỉ chọn "YouTube Data API v3".
3. Copy `local.properties.example` thành `local.properties` rồi điền:
   ```
   YOUTUBE_API_KEY=AIza...
   ```
   (Cũng có thể nhập key trong mục **Cài đặt** của app.)
4. Mở thư mục này bằng Android Studio, chờ Gradle sync xong.
5. Chạy thử:
   - **Máy ảo**: *Device Manager → Create device → TV → 1080p*.
   - **TV/Box thật**: bật *Developer options → USB/ADB debugging*, rồi chạy
     `adb connect <IP-của-TV>:5555` và bấm Run.
6. Tạo file APK để cài: `./gradlew assembleRelease` → `app/build/outputs/apk/release/`.

## Cấu trúc code

```
app/src/main/java/com/domik/karaoke/
├── MainActivity.kt
├── KaraokeViewModel.kt          # Toàn bộ logic: tìm kiếm, hàng chờ, phát nhạc
├── data/
│   ├── Models.kt                # Song, QueueItem, Screen
│   ├── YouTubeApi.kt            # Gọi YouTube Data API v3
│   └── Storage.kt               # Lưu yêu thích, lịch sử, hàng chờ, cache
└── ui/
    ├── KaraokeApp.kt            # Bố cục chính + menu trái + video mini
    ├── components/              # Nút/thẻ điều khiển bằng remote, hộp thoại
    ├── player/                  # Trình phát YouTube + lớp điều khiển toàn màn hình
    └── screens/                 # Tìm bài, Hàng chờ, Yêu thích, Đã hát, Cài đặt
```

Công nghệ: Kotlin, Jetpack Compose, [android-youtube-player](https://github.com/PierfrancescoSoffritti/android-youtube-player) (IFrame Player chính thức của YouTube), Coil, kotlinx.serialization.

## Giới hạn khi dùng YouTube

- Video phát qua trình phát nhúng chính thức của YouTube (đúng điều khoản). Vì vậy app **không** đổi tông (key) hay tắt lời ca sĩ được, do không truy cập được luồng âm thanh. Muốn đổi tông thì tìm sẵn bản "tone nam" / "tone nữ".
- Một số video bị chủ kênh chặn nhúng. App tự bỏ qua các video này.
- Video có thể có quảng cáo của YouTube.
- Quota miễn phí khoảng **100 lần tìm/ngày** cho mỗi API key.

## Lộ trình tiếp theo

- [ ] **Kết nối điện thoại**: TV chạy server nhỏ (Ktor + WebSocket) và hiện mã QR. Điện thoại quét mã để tìm bài, thêm vào hàng chờ, điều khiển.
- [ ] Gợi ý từ khóa khi gõ
- [ ] Danh sách phát (playlist) tự tạo
- [ ] Chấm điểm (thu âm qua micro)
