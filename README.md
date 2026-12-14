# PawIsland 0.3 • Windows 10/11 x64

Giải nén toàn bộ gói Windows, giữ WebView2Loader.dll cạnh PawIsland.exe, rồi mở PawIsland.exe. Cần Microsoft Edge WebView2 Runtime. Bản thử nghiệm chưa ký số.

- Bấm đồng hồ ở giữa cạnh trên màn hình chính để mở hoặc thu gọn. Có thể bấm Esc khi đảo đang nhận bàn phím.
- Di chuột trong thanh để nhân vật nhìn theo. Bấm hoặc giữ chuột trái trên nhân vật để xoa đầu, bấm chuột phải để chớp mắt và vẫy tai. Nút hai thanh trượt mở phần tuỳ chỉnh. Tùy chỉnh được lưu trên máy.
- Trong phần tuỳ chỉnh, bấm nút nguồn để thoát hẳn.
- Các nút nhạc và âm lượng gửi lệnh media toàn hệ thống. Tên bài và trạng thái phát phụ thuộc vào ứng dụng có chia sẻ phiên media với Windows hay không. 24 cột phổ tần lấy âm thanh thật từ thiết bị phát mặc định qua WASAPI loopback. Không cần mic. Phân tích trong bộ nhớ, không lưu hay gửi âm thanh. Khi không kết nối được, các chấm chuyển màu cam và ứng dụng tự thử lại. Khi đổi loa hoặc tai nghe, chờ khoảng 2 giây. Âm thanh độc quyền, nội dung được bảo vệ hoặc ứng dụng phát qua thiết bị khác có thể không hiển thị.
- CPU và RAM hiển thị mức dùng toàn hệ thống. Chờ vài giây để có mẫu CPU đầu tiên.
- Bản HTML phát và phân tích tệp âm thanh do bạn chọn bằng Web Audio. Có thể chọn nhiều bài. Không đọc âm thanh hệ thống, CPU hay RAM trong trình duyệt. Phong cảnh chỉ hiện trong bản HTML.

## Phát triển

Windows x64 cần Rust 1.94+ MSVC, Visual Studio Build Tools với Desktop development with C++, Windows SDK, WebView2 Runtime và Node.js 22.12+.

```powershell
npm ci
npm run tauri dev
npm run tauri build -- --no-bundle
```

File thực thi trong src-tauri/target/release. Giữ các DLL đi kèm nếu có. Dùng npm run build để kiểm tra TypeScript và tạo dist/index.html độc lập.

Giao diện React và Motion nằm trong src/main.tsx. src/Pet.tsx kết nối React với nhân vật Mèo Cáo Mũ Cá Mập. src/shark.json chứa 15 lớp WebP nhúng từ tệp HTML gốc. src/rig.js chạy chuyển động bằng Canvas 2D, không cần tải thêm tài nguyên. Rust lấy thông tin từ sysinfo và Windows Media Control, kiểm tra vị trí chuột để cho phép bấm xuyên vùng trong suốt. src-tauri/src/audio.rs quản lý WASAPI, spectrum.rs thực hiện FFT 2048 mẫu với cửa sổ Hann và kiểm thử các tần số. Ứng dụng chưa hỗ trợ kéo sang màn hình khác, tự ẩn khi chơi game, Live2D Cubism (.moc3) hay WGPU.

Bản phát hành được biên dịch chéo với Rust 1.94 x86_64-pc-windows-gnu. Chưa kiểm thử trực tiếp trên Windows.
