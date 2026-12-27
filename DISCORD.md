# Discord Rich Presence thử nghiệm

Trên Windows, đóng script Cin riêng nếu đang dùng. Mở Discord Desktop và PawIsland, vào Tuỳ chỉnh → Nhạc → Discord Rich Presence. Chọn Application ID của bạn hoặc dùng mặc định just cin?. Tắt công tắc để ngắt kết nối. Không nhập token. Tên bài, nghệ sĩ và lời đã chọn có thể xuất hiện trên hồ sơ Discord, kể cả tiêu đề video. Bộ lọc Windows nhận tên nguồn chính xác. Khi bật tìm bìa, tên bài và nghệ sĩ được gửi tới iTunes, kể cả nhạc đến từ điện thoại.

## Android Pulse qua Wi-Fi

Cần PC chạy cả hai ứng dụng. Bản này chưa dùng Discord Social SDK trực tiếp trên Android.

1. Trên Windows chọn Ghép Android qua Wi-Fi. Lấy IPv4 của card Wi-Fi bằng ipconfig. Giữ kín mã ghép. Chỉ dùng trên mạng riêng tin cậy. Nếu tường lửa chặn UDP 45871, kết nối sẽ không hoạt động.
2. Trong Nhạc & lời trên Android, cấp quyền kết nối trình phát và bật đảo. Nhập IPv4 của PC, mã 32 ký tự, tên gói nếu muốn lọc (ví dụ com.google.android.apps.youtube.music). Bật chia sẻ và lưu. Muốn gửi lời cần bật ở cả hai máy và có nguồn lời trên Android.
3. Giữ giờ hệ thống hai máy chính xác. Điện thoại gửi thông tin bài đang phát khoảng mỗi giây bằng UDP mã hóa AES-GCM. Sau 3,5 giây không nhận dữ liệu, PC quay lại nguồn Windows. Ngắt Android trên PC để huỷ mã. Mã được lưu trong cấu hình cục bộ của hai máy.

Mức bù mặc định +3150 ms, chỉnh riêng trên từng máy. PC giới hạn lần gửi mới cách nhau 4,2 giây, có thể bỏ qua câu ngắn. Gộp lời và đếm câu lặp áp dụng cho nguồn Windows. Bìa dùng kết quả khớp tên và nghệ sĩ của iTunes, không tải ảnh cục bộ lên mạng. Đây là bản thử nghiệm, chưa xác nhận hiển thị trên thiết bị thật.
