# PawIsland Mobile · 0.1.0-alpha

Ứng dụng Android native riêng, nằm trong nhánh `mobile`. Không cần chạy Tauri hay sửa phần Windows.

## Cài và dùng

- Android 8.0 (API 26) trở lên, bản thử debug.
- Mở PawIsland, cấp quyền **hiển thị trên ứng dụng khác**, rồi bật đảo nổi. Có thể mở rộng/thu gọn trực tiếp, và tắt từ đảo, màn hình chính hoặc thông báo của dịch vụ.
- Cấp **truy cập thông báo** qua cài đặt để đọc các phiên MediaSession của trình phát nhạc. PawIsland không đọc nội dung thông báo cá nhân.
- Mở một ứng dụng phát nhạc và bắt đầu phát. PawIsland ưu tiên phiên đang phát. Chức năng phát/dừng, trước/sau phụ thuộc vào những thao tác mà trình phát hỗ trợ.
- Nạp lời LRC UTF-8 (tối đa 1,5 MB) khi có bài đang phát. Lời được đồng bộ theo mốc thời gian và chỉ lưu cục bộ bản nhập gần nhất gắn với bài được chọn. Khi đổi bài, dừng phát hoặc đến dòng trống, lời nổi sẽ ẩn.
- Chạm pet để tương tác; pet chuyển động khi nhạc đang phát. Chưa có phân tích âm trầm thật.
- Bộ đếm tập trung 15/25/45 phút và đặt lại không phụ thuộc nhạc. Kết quả hiển thị trong app/đảo mở rộng; chưa có thông báo hết giờ.
- Không sử dụng mạng, microphone, đọc file nhạc hoặc Accessibility. Android có thể ẩn overlay trên màn hình bảo mật hoặc khi ứng dụng khác không cho phép. Một số thiết bị cần người dùng tự chỉnh hạn chế pin.

## Build

Android Studio: mở thư mục `mobile` (không mở thư mục gốc), dùng Gradle 8.9, JDK 17 và SDK 35.

Nếu có Gradle 8.9 trong PATH:

```sh
cd mobile
gradle :app:assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`. Workflow **PawIsland Android** trên GitHub Actions cũng build và xuất APK thử nghiệm khi có thay đổi mới trên nhánh mobile (nếu Actions được bật).

Kiểm tra riêng bộ phân tích LRC:

```sh
javac -d /tmp/paw-test app/src/main/java/com/cinnamley/pawisland/Lrc.java tests/LrcTest.java
java -cp /tmp/paw-test com.cinnamley.pawisland.LrcTest
```

## Phạm vi alpha

Chưa kiểm tra trên thiết bị thật. Chưa tích hợp LRCLIB tự động, ghi âm, phổ tần, rig pet Windows, khay tệp, pause/resume bộ đếm, tự ẩn theo game hay quy trình phát hành Play Store. Quyền overlay và notification listener do người dùng chủ động cấp. Không có tự động khởi động khi bật máy.
