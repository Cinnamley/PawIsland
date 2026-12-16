# PawIsland Mobile · 0.2.4 alpha

Đảo nổi và khung xem trước dùng chung React, rig.js, shark.json và CSS với PC. Android WebView tải giao diện đóng gói sẵn, không truy cập mạng. Cập nhật Android System WebView trước khi thử. Cấp quyền hiển thị trên ứng dụng khác để bật đảo, cấp truy cập thông báo để điều khiển MediaSession. Chạm đồng hồ để mở và thu gọn.
Bật Sóng nhạc trong Nhạc đang phát và cấp quyền âm thanh để dùng Visualizer cho đầu ra hệ thống. Chỉ xử lý các dải tần cục bộ khi đảo bật, màn hình sáng và có nhạc phát. Một số máy hoặc ứng dụng có thể không cung cấp tín hiệu.

Nạp tệp LRC UTF-8 trong ứng dụng khi bài đang phát. Bản này giữ một bài cục bộ. Chưa có LRCLIB trực tuyến, khay tệp hay thông số CPU/RAM Windows. Bộ đếm trong từng WebView hoạt động riêng. Chưa kiểm tra trên thiết bị thật.

## Build từ thư mục gốc

Dùng Node 22, Java 17, Android SDK 35 và Gradle 8.9.

```sh
npm ci
npx vite build --outDir mobile/app/src/main/assets --emptyOutDir
cd mobile
gradle :app:assembleDebug
```

GitHub Actions đóng gói APK thử nghiệm từ nhánh mobile.
