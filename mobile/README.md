# PawIsland Mobile · 0.3.1 alpha

Android vẽ đảo nổi và màn hình xem trước bằng Canvas cùng các điều khiển native. Gradle lấy 15 lớp ảnh nhân vật từ src/shark.json của PC. APK không cần WebView, JavaScript hoặc máy chủ giao diện.

Cấp quyền hiển thị trên ứng dụng khác để bật đảo. Chạm đồng hồ để mở và thu gọn. Vào Hub để hẹn dừng nhạc. Các thiết lập màu, sao, tốc độ, lời nổi và chuyển động theo nhạc được lưu trên máy.

## Nhạc đang phát

- Cấp quyền truy cập thông báo để đọc MediaSession và điều khiển ứng dụng nhạc hỗ trợ.
- Bật “Tự tìm lời trên LRCLIB” để gửi tên bài và nghệ sĩ đến LRCLIB qua HTTPS. Tệp LRC đã nạp cho bài hiện tại được ưu tiên. Mốc Enhanced LRC được ưu tiên. Khi chỉ có mốc dòng, ứng dụng ước lượng chuyển động tô sáng theo độ dài từ và dấu câu. Chọn Bản khác nếu có nhiều kết quả. Chỉnh ±0,1 giây theo từng bài hoặc chạm giá trị để đặt lại.
- Bật “Sóng nhạc” và cấp quyền âm thanh để dùng Visualizer cho đầu ra hệ thống. Chỉ xử lý các dải tần cục bộ khi đảo bật, màn hình sáng và có nhạc phát. Một số máy hoặc ứng dụng có thể không cung cấp tín hiệu.

Âm thanh nền phát từng lớp. Chưa hỗ trợ nguồn AI trên PC, khay tệp và số liệu CPU/RAM của Windows. Hoạt ảnh dùng các lớp ảnh gốc với chuyển động được viết riêng cho Android.

## Build từ thư mục gốc

Dùng Java 17, Android SDK 35 và Gradle 8.9.

```sh
cd mobile
gradle :app:assembleDebug
```

GitHub Actions đóng gói APK thử nghiệm từ nhánh mobile.
