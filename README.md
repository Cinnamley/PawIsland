# PawIsland 0.4 • Windows 10/11 x64

Giải nén toàn bộ gói Windows, giữ WebView2Loader.dll cạnh PawIsland.exe, rồi mở PawIsland.exe. Cần Microsoft Edge WebView2 Runtime. Bản thử nghiệm chưa ký số.

- Bấm đồng hồ ở giữa cạnh trên màn hình để mở hoặc thu gọn, hoặc bấm Esc khi đảo đang nhận bàn phím.
- Nhân vật Mèo Cáo Mũ Cá Mập hỗ trợ hai nhịp: **Tĩnh** (giảm dao động, tắt tự nheo mắt để dễ tập trung) và **Sinh động**. Bé sẽ lim dim khi khuya hoặc máy rảnh lâu, cụp tai nhẹ khi CPU/RAM cao, và liếc nhẹ theo chuột kể cả khi đảo đang thu gọn trên Windows.
- **Tập trung yên tĩnh**: bấm biểu tượng đồng hồ bấm giờ trên thanh để chọn phiên 15 / 25 / 45 phút. Khi thu gọn, bộ đếm thu nhỏ ngay cạnh giờ; hết giờ bé chỉ vẫy tai và thả tim nhẹ, không chuông ồn.
- **Nhạc & phổ tần**: hiển thị ảnh bìa, thanh tiến trình, điều khiển media toàn hệ thống (SMTC) và 24 cột phổ tần WASAPI loopback (không cần mic). Trên bản web có thể kéo thả trực tiếp tệp nhạc vào cửa sổ để phát và đọc ảnh bìa ID3v2.
- **Tích hợp Windows**: tự ẩn khi mở ứng dụng/game toàn màn hình, chọn màn hình hiển thị, khởi động cùng Windows và biểu tượng khay hệ thống (System Tray).

## Phát triển

Windows x64 cần Rust 1.94+ MSVC, Visual Studio Build Tools với Desktop development with C++, Windows SDK, WebView2 Runtime và Node.js 22.12+.

```powershell
npm ci
npm run tauri dev
npm run tauri build -- --no-bundle
```
