# PawIsland 0.9.0 • Windows 10/11 x64

Thoát phiên bản cũ ở khay hệ thống. Giải nén toàn bộ gói Windows vào thư mục riêng rồi mở **PawIsland.exe**. Giữ các tệp DLL đi kèm (nếu có) trong cùng thư mục. Ứng dụng cần Microsoft Edge WebView2 Runtime. Bản chạy trực tiếp này chưa ký số.

## Hồ Sao

Trong bảng lời bài hát, bấm ✨ **Mở Hồ Sao**. Rê chuột lên sao để đọc trước một câu, bấm để tua nếu trình phát hỗ trợ. Dùng mũi tên để xem nhóm câu khác và bấm số trang để trở lại câu đang phát. Nếu có thời lượng nhưng thiếu lời đồng bộ, bầu trời sẽ hiện bảy mốc thời gian. Bấm pet hoặc ✨ ở góc dưới để gọi mưa sao băng.

## Khởi động trên Windows

- Đã có báo cáo máy phòng net bị treo sau khi mở bản cũ. Chưa xác định nguyên nhân. Không thử lại trên máy quán khi chưa có sự đồng ý và hỗ trợ của quản trị viên.
- Bản thử mở thành đảo không viền ở giữa cạnh trên màn hình. Bấm **Kết nối nhạc** để đọc thông tin bài hát. Bấm đồng hồ hoặc mũi tên để mở và gập. Khi thu gọn, bấm ghim nếu muốn giữ đảo trên các cửa sổ khác. Trạng thái ghim chỉ áp dụng trong phiên hiện tại.
- Mặc định không thu âm hệ thống hoặc theo dõi chuột ngoài đảo. Dùng **Media gần đây** để thêm tệp. Thoát bằng Alt+F4 khi đảo có tiêu điểm, hoặc **Tuỳ chỉnh → Hệ thống → Thoát PawIsland**.
- Tùy chọn `PawIsland.exe --windowed` giữ chế độ cửa sổ thường có thanh tiêu đề.
- Trên máy cá nhân, tùy chọn dòng lệnh `PawIsland.exe --overlay` bật lại chế độ đảo nổi cũ, gồm phổ âm, kéo thả từ Explorer, khay hệ thống và các thiết lập vị trí được mô tả bên dưới. Chế độ này chưa được xác nhận tương thích với phần mềm quản lý phòng net.

## Những thay đổi chính

- **Tuỳ chỉnh → Nhạc** cho chọn ứng dụng phát ưu tiên. Mở nhạc trước để ứng dụng xuất hiện trong danh sách. Khi nguồn đó đóng, đảo sẽ theo phiên hiện tại của Windows và quay lại nguồn ưu tiên khi có thể.
- **Tuỳ chỉnh → Giao diện** cho chỉnh độ trong suốt từ 0 đến 100%. **Hệ thống** có vị trí ngang, khoảng cách mép trên và thời gian tự gập từ 3 đến 20 giây. Nút **Về giữa** đưa đảo về giữa cạnh trên.
- **Lời bài hát → Bản thu và LRC đã lưu** cho sửa tên bài, chọn bản thu và quản lý tệp đã nhập. Với các nhãn như “Release - Topic”, ứng dụng bỏ tên kênh chung và đưa ra danh sách khi chưa thể xác định người hát. Chọn **Dùng tên gốc** để xoá lựa chọn riêng cho bài đó.
- Phổ âm đọc dữ liệu độc lập với nhịp vẽ. Chỉ gửi lại ảnh bìa sang giao diện khi bìa thay đổi. Giao diện dùng phông chữ hệ thống và không cần tải phông qua mạng.

## Nghe nhạc

- Khi có nhạc, bấm bìa đĩa hoặc câu hát bên dưới nút phát để mở lời. PawIsland không còn dùng A, S, L, Space hoặc Esc làm phím tắt chung cho cửa sổ.
- Bấm kính lúp để tìm cả câu không dấu. Bấm biểu tượng đánh dấu cạnh câu để lưu, hoặc biểu tượng bên ô tìm kiếm để lọc các câu đã lưu. Bấm một dòng để tua, nhấn Esc để đóng tìm kiếm.
- Trong màn hình lời, rê chuột trên thanh tua để xem trước câu hát. Bấm nút lặp có số 1 để tập một câu từ 0,8 giây trở lên. Tua thủ công, đổi bài hoặc rời màn hình lời sẽ kết thúc lặp. Các thao tác tua và lặp cần trình phát hỗ trợ tua. Có thể có độ trễ tùy trình phát.
- Nút thanh trượt bên phải mở phần căn lời. Mốc đánh dấu và độ lệch được lưu cục bộ theo tên bài và nghệ sĩ, tối đa 100 bài đánh dấu và 64 bài căn lời. Không lưu nội dung lời vào danh sách đánh dấu.

## Vị trí và kéo thả trên Windows

- Đóng bản cũ trước khi chạy. Mở PawIsland từ Explorer bằng quyền người dùng thường. Nếu bật “Run as administrator” trong Compatibility, hãy bỏ chọn để Explorer và ứng dụng chạy cùng mức quyền.
- Chọn màn hình ở **Tuỳ chỉnh → Hệ thống**. Vị trí ngang từ 0 đến 100% chạy từ trái sang phải. Khoảng cách với đỉnh từ 0 đến 160 px được giới hạn theo chiều cao màn hình và tỉ lệ hiển thị. Khi cách đỉnh, cả bốn góc đảo sẽ bo tròn.

## Khay file

- Kéo một hoặc nhiều tệp từ Explorer lên pill, kể cả lúc thu gọn. Bấm biểu tượng khay để xem lại. Khay bỏ qua thư mục và đường dẫn trùng.
- Kéo từng hàng sang Explorer hoặc ứng dụng nhận tệp. PawIsland chỉ cho phép thao tác sao chép ở đích. Ứng dụng nhận quyết định cách sử dụng tệp. Nên chạy PawIsland và Explorer cùng quyền người dùng thông thường.
- Bấm **×** trên hàng để **Bỏ khỏi khay**. Thao tác này chỉ bỏ đường dẫn trong bộ nhớ. Tệp gốc vẫn ở nguyên vị trí. Nếu tệp gốc đã được đổi tên hoặc di chuyển, hãy bỏ đường dẫn cũ và thả lại tệp.
- Ảnh PNG, JPG, GIF, WebP, BMP và ICO có thể hiện hình thu nhỏ trong bộ nhớ. Với ảnh quá lớn, ảnh chưa tải về máy hoặc định dạng khác, khay dùng biểu tượng.
- Khi thoát PawIsland, danh sách khay và lựa chọn thư mục được xóa khỏi bộ nhớ.

## Media gần đây

- Mặc định tắt. Mở **Khay file → Media gần đây → Chọn thư mục**. Chọn một thư mục cụ thể. Thư mục gốc ổ đĩa và thư mục liên kết không được hỗ trợ.
- Cứ khoảng 4 giây, ứng dụng cập nhật tối đa 30 ảnh, video và tệp nhạc mới nhất theo thời gian tạo hoặc sửa. Chỉ đọc tên và thông tin tệp ngay trong thư mục đã chọn, bỏ qua thư mục con. Không tự mở, phát hay thêm tệp vào khay.
- Kéo trực tiếp một hàng ra ngoài hoặc bấm **+** để thêm vào khay. Bấm **Tắt** để dừng cập nhật và xóa danh sách gần đây. Các tệp đã thêm vào khay vẫn ở đó.

## Cinematic Lyrics và Floating Lyrics Pill

- Khi phát bài có lời đồng bộ, thu gọn đảo để xem câu hát ngay bên dưới. Bấm câu đó để trở lại màn hình lời nhạc. Khi tạm dừng, hết câu hoặc vào đoạn dạo có mốc nghỉ, lời nổi sẽ ẩn.
- Bấm biểu tượng phụ đề trong màn hình lời bài hát để bật hoặc tắt lời nổi. Lựa chọn được lưu trên máy.
- Chọn biểu tượng thư mục để nạp tệp .lrc cho bài hiện tại. Dùng tệp UTF-8 tối đa 1,5 MB. Ứng dụng giữ bản sao trên máy theo cặp tên bài và nghệ sĩ, kể cả khi đổi bài và mở lại. Nếu máy chặn lưu, ứng dụng sẽ báo chỉ dùng được trong phiên. Gỡ lời cần xác nhận và giữ nguyên tệp gốc.
- Dùng dấu cộng để hiện lời sớm hơn, dấu trừ để hiện muộn hơn, mỗi lần 0,1 giây trong khoảng ±120 giây. Để căn nhanh, bấm kính lúp rồi bấm biểu tượng tâm ngắm cạnh đúng câu bạn đang nghe. Bấm con số ở giữa để đưa về 0.
- Với mốc thời gian theo câu, hiệu ứng tô từ chỉ là ước tính. Lời dạng văn bản không có mốc chỉ hiển thị khi mở rộng. Khi trình phát cho phép, bấm một câu để tua đến câu đó.
- Bản HTML mở sẵn màn lời nhạc. Bấm phát để xem lời minh họa viết cho giai điệu không lời Paper Moon, rồi bấm đồng hồ để thử Pill.

## Dùng nhanh

- Đảo giữ màn hình đã chọn khi gập rồi mở lại. Bấm đồng hồ để mở hoặc thu gọn. Để thoát, chọn **Tuỳ chỉnh → Hệ thống → Thoát PawIsland** hoặc nhấp phải biểu tượng PawIsland trong khay hệ thống.
- Bấm Hub góc trái hoặc hàng CPU/RAM. Biểu đồ Windows lấy một mẫu mỗi giây, hiển thị khoảng 30 giây gần nhất. Phần hẹn dừng nhạc có các mốc 15, 30 và 60 phút. Bấm dấu × để hủy. Hết giờ, PawIsland tắt âm nền của đảo và yêu cầu phiên đang phát lúc đặt hẹn tạm dừng. Nếu phiên đó đã đóng, lệnh dừng sẽ không chuyển sang phiên khác. Có thể hẹn khi chỉ nghe âm nền. Cần giữ PawIsland chạy và trình phát phải hỗ trợ lệnh này.
- Trong Hub, Theo nhạc cho pet gật đầu theo âm trầm khi đang phát. Báo bài hiện tên bài mới trong 3,5 giây lúc thu gọn và khi rê chuột lên đảo. Tự gập mặc định đợi 4 giây sau khi rời chuột. Các lựa chọn được lưu trên máy.
- Di chuột để pet nhìn theo, vuốt đầu để thả tim, bấm chuột phải lên pet để vẫy tai. Phần tùy chỉnh có 4 bảng màu, tốc độ, độ đục, sao và hai nhịp Tĩnh hoặc Sinh động.
- Lăn chuột trên đảo để chỉnh âm lượng. Kéo thanh thời gian hoặc dùng phím mũi tên trái/phải khi thanh đang được chọn để tua 5 giây. Trên Windows, tên bài, thời lượng, trạng thái và khả năng tua phụ thuộc trình phát chia sẻ với Windows Media Control.
- Đồng hồ bấm giờ dành cho các phiên tập trung 15, 25 hoặc 45 phút. Có thể tạm dừng, tiếp tục và đặt lại. Khi hết giờ, pet vẫy tai và thả tim. Bộ đếm tập trung và hẹn dừng nhạc hoạt động độc lập.
- Mục Hệ thống cho phép chọn màn hình, tự ẩn khi ứng dụng toàn màn hình và khởi động cùng Windows.

## Âm thanh và dữ liệu

Phổ tần dùng WASAPI loopback trên thiết bị phát mặc định. Phân tích trong bộ nhớ, không dùng mic. Phổ và âm lượng phản ánh toàn bộ đầu ra hệ thống. Nguồn ưu tiên chỉ áp dụng cho thông tin bài và điều khiển phát, chuyển bài, tua và hẹn dừng.

Nếu thiếu LRC cục bộ và bật **Tìm lời trên LRCLIB**, ứng dụng gửi tên bài cùng nghệ sĩ nếu có. Thời lượng được so sánh tại máy. Không gửi âm thanh, tệp lời hay lịch sử nghe. Một số bài không có lời đồng bộ. Ứng dụng nhớ tối đa 150 lựa chọn bản thu hoặc tên đã sửa trên máy.

**Hoạt động AI** hiển thị “Chưa kết nối” khi chưa có nguồn phát sự kiện cục bộ. Ứng dụng không tự suy đoán công việc của Codex hay Antigravity. Tên dự án ẩn mặc định. Tắt tính năng sẽ ngừng nhận và xoá trạng thái phiên.

Bản HTML phát tệp người dùng chọn hoặc bài nhạc không lời Paper Moon dài 42 giây. Bản web dùng Web Audio và không có quyền điều khiển Windows, khay hệ thống hay đo CPU/RAM. Nhạc mẫu chỉ được nhúng trong chế độ dev và preview.

## Build

Dùng Node.js 22.12+ hoặc 24, Rust 1.94, bộ công cụ C++ và WebView2 trên Windows.

```cmd
npm ci
npm test
npm run tauri dev
npm run tauri build -- --no-bundle
```

Để tạo HTML độc lập, chạy `npm run preview:build` rồi mở `demo-build/index.html`. Lệnh `npm run build` tạo frontend dùng cho Tauri trong `dist`.

Quy trình GitHub Actions **PawIsland Windows** chạy kiểm thử TypeScript, thử giao diện trên Edge, biên dịch Rust, chạy kiểm thử Rust và khởi động gói Windows. Thử nghiệm Edge dùng dữ liệu kiểm thử cố định cho phiên nhạc và LRCLIB. Để kiểm tra âm thanh thực, phát một bài trong trình phát hỗ trợ Windows Media Control rồi thử tạm dừng, chuyển bài và tua. Nếu không có sóng âm, kiểm tra thiết bị phát mặc định của Windows.

## Cập nhật Windows

Cài bộ setup mới nhất tại https://github.com/Cinnamley/PawIsland/releases/tag/windows-auto sau khi thoát bản portable ở khay. Trong Tuỳ chỉnh → Hệ thống, ứng dụng đã cài kiểm tra sau 8 giây và mỗi 30 phút, có thể tự tải và xác minh chữ ký. Chọn Cài và mở lại để áp dụng. Bản portable và HTML không tự cập nhật. Chữ ký cập nhật Tauri độc lập với Authenticode của Windows.

Chủ kho tạo khóa một lần nếu chưa có khóa. Giữ bản sao ngoại tuyến của khóa và mật khẩu. Không commit khóa hoặc gửi qua chat. Trong PowerShell tại thư mục dự án đã chạy npm ci, dùng GitHub CLI đã đăng nhập.

```powershell
npm run tauri -- signer generate -w "$HOME/paw-updater.key"
Get-Content -Raw "$HOME/paw-updater.key" | gh secret set TAURI_SIGNING_PRIVATE_KEY -R Cinnamley/PawIsland
gh secret set TAURI_SIGNING_PRIVATE_KEY_PASSWORD -R Cinnamley/PawIsland
Get-Content -Raw "$HOME/paw-updater.key.pub" | gh variable set PAW_PUBLIC_KEY -R Cinnamley/PawIsland
```

Dùng cùng mật khẩu ở hai bước. Chạy lại workflow Windows mới nhất trên main. Nếu chưa có khóa, workflow vẫn kiểm thử và tạo bản portable. Giữ bộ đếm run_number tăng dần cho phiên bản 0.9.N. Mỗi push thay đổi mã nguồn thuộc bộ lọc workflow sẽ phát hành sau khi kiểm thử thành công và có khóa.
