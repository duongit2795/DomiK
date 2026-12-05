# DomiK Karaoke – App karaoke cho Android TV

App karaoke chạy trên Android TV / Android Box. Tìm và phát video karaoke từ YouTube, điều khiển hoàn toàn bằng remote.

## Tính năng (bản 0.2)

| Tính năng | Mô tả |
|---|---|
| Tìm bài | Ô tìm kiếm dùng bàn phím ảo của TV, có **tìm bằng giọng nói** (tiếng Việt) |
| **Gợi ý khi gõ** | Gợi ý từ YouTube + từ khóa đã tìm + bài đã hát (gõ không dấu vẫn ra). Mở ô tìm kiếm là thấy các từ tìm gần đây |
| Thể loại nhanh | Nhạc trẻ, Bolero, Trữ tình, Song ca, Tone nam/nữ, Remix… |
| Hàng chờ | Thêm bài, **ưu tiên** (hát kế tiếp), đưa lên đầu, xóa, trộn bài, xóa hết |
| Hát | Toàn màn hình, thanh điều khiển tự ẩn: hát lại, tua ±10s, tạm dừng, **bài tiếp** |
| Bài tiếp theo | Luôn hiện ở góc trên khi đang hát |
| Video mini | Bấm Back khi đang hát: video thu nhỏ ở góc dưới phải, phía trên là danh sách bài tiếp theo |
| Thư viện | Yêu thích, Đã hát và **playlist tự tạo** (tạo, đổi tên, xóa, thêm/bớt bài, "Hát tất cả" để đưa cả playlist vào hàng chờ) |
| **Chấm điểm** | Thu giọng qua micro của TV/box, hết bài hiện bảng điểm rồi tự chuyển bài. Bật trong Cài đặt → Chấm điểm |
| Tự chuyển bài | Hết bài tự chuyển bài tiếp; video bị chặn nhúng thì tự bỏ qua |
| Lưu hàng chờ | Tắt app mở lại vẫn còn hàng chờ |
| Tiết kiệm quota | Kết quả tìm được lưu đệm 12 giờ |
| **Chọn bài bằng điện thoại** | Quét mã QR trên TV, không cần cài app. Nhiều người kết nối cùng lúc, TV hiện tên người chọn bài. Trên điện thoại cũng có gợi ý khi gõ, thư viện và playlist |
| Điện thoại: Đang hát | Xem video đang phát trên TV (chạy đồng bộ, mặc định tắt tiếng để không vọng tiếng), kéo thanh tiến độ để tua bài trên TV |
| Điện thoại: Cài đặt | Đổi tên, bật/tắt chấm điểm, sửa tên/mật khẩu WiFi, **dán YouTube API key từ điện thoại**, xóa bộ nhớ đệm |

## Phím remote

| Ở đâu | Phím | Tác dụng |
|---|---|---|
| Chọn bài | OK trên một bài | Mở menu: Hát ngay / Thêm vào hàng chờ / Ưu tiên / Thêm vào playlist / Yêu thích |
| Chọn bài | Back | Quay về màn hình hát (nếu đang có bài) |
| Đang hát | Phím bất kỳ | Hiện thanh điều khiển |
| Đang hát | Back | Ra ngoài chọn bài (nhạc vẫn phát) |
| Đang hát | Play/Pause, Next, FF/REW, CH+ | Dùng được mọi lúc |
| Bảng điểm | OK / Next | Hát bài tiếp (tự chuyển sau 8 giây) |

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

## Xuất file APK

**Cách nhanh (để cài thử):** Android Studio → **Build → Build App Bundle(s) / APK(s) → Build APK(s)**.
File ra ở `app/build/outputs/apk/debug/app-debug.apk`.

**Bản chính thức (nhẹ hơn, chạy nhanh hơn):**
1. **Build → Generate Signed App Bundle or APK… → APK → Next**.
2. Lần đầu: **Create new…** để tạo khóa ký (file `.jks`), đặt mật khẩu, Alias `domik`. **Giữ kỹ file này và mật khẩu**: mất khóa thì bản sau không cài đè lên bản cũ được (phải gỡ app, mất playlist/yêu thích).
3. Chọn **release → Create**. File ra ở `app/release/app-release.apk`.

Hoặc dùng dòng lệnh: copy `keystore.properties.example` thành `keystore.properties`, điền thông tin khóa, rồi chạy `gradlew assembleRelease` → `app/build/outputs/apk/release/app-release.apk`.

Cài lên TV: chép APK vào USB rồi mở bằng trình quản lý file trên TV (cần cho phép "Cài ứng dụng không rõ nguồn gốc"), hoặc `adb connect <IP-TV>` rồi `adb install -r app-release.apk`.

> API key trong `local.properties` được đóng vào APK. Nếu gửi APK cho người khác, hãy xóa key khỏi `local.properties` trước khi build, rồi nhập key sau trong Cài đặt (dán từ điện thoại cho nhanh).

## Kết nối điện thoại

1. Điện thoại và TV dùng **chung một mạng Wi-Fi** (TV cắm dây mạng cùng modem cũng được).
2. Quét mã QR ở góc dưới menu bên trái TV bằng Camera hoặc Zalo. Mã QR cũng hiện khi bấm phím lúc đang hát. Dưới mã QR có tên WiFi, mật khẩu WiFi (đặt trong **Cài đặt**) và mã kết nối.
3. Điện thoại mở trang chọn bài: tìm bài, bấm **＋** để thêm vào hàng chờ, xem và sắp xếp hàng chờ, điều khiển phát/dừng/bài tiếp.

Cách hoạt động: app TV chạy một web server nhỏ (Ktor) ở cổng 8080. Điện thoại mở trang web từ TV và nói chuyện qua WebSocket. Có **mã PIN 4 số** để hàng xóm dùng chung Wi-Fi không vào được. Đổi mã trong **Cài đặt** thì mọi điện thoại đang kết nối bị ngắt.

Thử trên máy ảo: chạy `adb forward tcp:8080 tcp:8080`, rồi mở `http://localhost:8080/?k=<PIN>` trên trình duyệt máy tính.

Giao thức (JSON) được mô tả ở `remote/Messages.kt`. Trang điện thoại nằm ở `app/src/main/assets/web/index.html`.

## Cấu trúc code

```
app/src/main/java/com/domik/karaoke/
├── MainActivity.kt
├── KaraokeViewModel.kt          # Toàn bộ logic: tìm kiếm, hàng chờ, phát nhạc
├── scoring/
│   └── ScoreEngine.kt           # Thu âm micro, nhận giọng hát, tính điểm
├── remote/
│   ├── RemoteServer.kt          # Web server + WebSocket cho điện thoại
│   ├── Messages.kt              # Giao thức TV <-> điện thoại
│   └── NetworkUtils.kt          # Lấy IP mạng LAN của TV
├── data/
│   ├── Models.kt                # Song, QueueItem, Playlist, Screen
│   ├── YouTubeApi.kt            # Gọi YouTube Data API v3
│   ├── TextUtil.kt              # Bỏ dấu tiếng Việt (so khớp gợi ý)
│   └── Storage.kt               # Lưu yêu thích, lịch sử, playlist, hàng chờ, cache
└── ui/
    ├── KaraokeApp.kt            # Bố cục chính + menu trái + video mini
    ├── components/              # Nút/thẻ điều khiển bằng remote, hộp thoại
    ├── player/                  # Trình phát YouTube + lớp điều khiển toàn màn hình
    └── screens/                 # Tìm bài, Hàng chờ, Thư viện, Cài đặt
app/src/main/assets/web/index.html  # Trang chọn bài trên điện thoại
```

Công nghệ: Kotlin, Jetpack Compose, [android-youtube-player](https://github.com/PierfrancescoSoffritti/android-youtube-player) (IFrame Player chính thức của YouTube), Coil, kotlinx.serialization.

## Giới hạn khi dùng YouTube

- Video phát qua trình phát nhúng chính thức của YouTube (đúng điều khoản). Vì vậy app **không** đổi tông (key) hay tắt lời ca sĩ được, do không truy cập được luồng âm thanh. Muốn đổi tông thì tìm sẵn bản "tone nam" / "tone nữ".
- Một số video bị chủ kênh chặn nhúng. App tự bỏ qua các video này.
- Video có thể có quảng cáo của YouTube.
- Quota miễn phí khoảng **100 lần tìm/ngày** cho mỗi API key.

## Chấm điểm

- Cần micro gắn vào TV/box: micro USB, micro trên điều khiển, hoặc micro karaoke có cổng USB. Máy ảo trên PC dùng micro của máy tính (bật trong Extended controls → Microphone → "Virtual microphone uses host audio input").
- Lần đầu bật, Android hỏi quyền dùng micro: chọn **Cho phép**. Thanh "Micro" trong Cài đặt nhảy theo giọng là micro đã nghe được.
- Cách tính: app đo tỷ lệ thời gian có giọng hát (nhận cao độ giọng người, lọc tiếng ồn nền) và độ ổn định cao độ. Hát đủ và đều thì điểm cao. Điểm **mang tính vui**, không so với giai điệu gốc vì YouTube không cung cấp dữ liệu giai điệu.
- Nhạc từ loa lọt vào micro cũng có thể được tính, nên để micro gần miệng và xa loa.
- Chỉ chấm khi đã hát ít nhất 75% bài (bấm "Bài tiếp" sớm hơn thì bỏ qua bảng điểm).
- Micro chỉ bật khi app đang mở. Âm thanh không được lưu hay gửi đi đâu.

## Lộ trình tiếp theo

- [x] Kết nối điện thoại qua mã QR
- [ ] Kết nối khi khác mạng (qua server trung gian, mã phòng)
- [x] Gợi ý từ khóa khi gõ
- [x] Danh sách phát (playlist) tự tạo
- [x] Chấm điểm (thu âm qua micro)
- [ ] Chấm điểm theo cao độ của bài gốc (cần dữ liệu giai điệu từng bài)
