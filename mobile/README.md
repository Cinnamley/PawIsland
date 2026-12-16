# PawIsland Mobile · 0.2.1 alpha

Đảo nổi và khung xem trước dùng chung React, rig.js, shark.json và CSS với PC. Android WebView tải giao diện đóng gói sẵn, không truy cập mạng. Cập nhật Android System WebView trước khi thử. Cấp quyền hiển thị trên ứng dụng khác để bật đảo, cấp truy cập thông báo để điều khiển MediaSession. Chạm đồng hồ để mở và thu gọn.

Nạp tệp LRC UTF-8 trong ứng dụng khi bài đang phát. Bản này giữ một bài cục bộ. Chưa có LRCLIB trực tuyến, đo phổ âm thanh, khay tệp hay thông số CPU/RAM Windows. Bộ đếm trong từng WebView hoạt động riêng. Chưa kiểm tra trên thiết bị thật.

## Build từ thư mục gốc

Dùng Node 22, Java 17, Android SDK 35 và Gradle 8.9.

```sh
npm ci
npx vite build --outDir mobile/app/src/main/assets --emptyOutDir
cd mobile
gradle :app:assembleDebug
```

GitHub Actions đóng gói APK thử nghiệm từ nhánh mobile.
