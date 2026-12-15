# PawIsland 0.8.0 • Windows 10/11 x64

Giải nén toàn bộ gói Windows vào một thư mục. Giữ WebView2Loader.dll cạnh PawIsland.exe rồi mở PawIsland.exe. Cần Microsoft Edge WebView2 Runtime. Bản thử chưa ký số.

## Nghe nhạc

- Khi có nhạc, bấm bìa đĩa hoặc câu hát bên dưới nút phát để mở lời. PawIsland không còn dùng A, S, L, Space hoặc Esc làm phím tắt chung cho cửa sổ.
- Bấm kính lúp để tìm cả câu không dấu. Bấm biểu tượng đánh dấu cạnh câu để lưu, hoặc biểu tượng bên ô tìm kiếm để lọc các câu đã lưu. Bấm một dòng để tua, nhấn Esc để đóng tìm kiếm.
- Trong màn hình lời, rê chuột trên thanh tua để xem trước câu hát. Bấm nút lặp có số 1 để tập một câu từ 0,8 giây trở lên. Tua thủ công, đổi bài hoặc rời màn hình lời sẽ kết thúc lặp. Các thao tác tua và lặp cần trình phát hỗ trợ tua. Có thể có độ trễ tùy trình phát.
- Nút thanh trượt bên phải mở phần căn lời. Mốc đánh dấu và độ lệch được lưu cục bộ theo tên bài và nghệ sĩ, tối đa 100 bài đánh dấu và 64 bài căn lời. Không lưu nội dung lời vào danh sách đánh dấu.

## Vị trí và kéo thả trên Windows

- Đóng bản cũ trước khi chạy. Mở PawIsland từ Explorer bằng quyền người dùng thường. Nếu bật “Run as administrator” trong Compatibility, hãy bỏ chọn để Explorer và ứng dụng chạy cùng mức quyền.
- Đảo nằm ở cạnh trên. Phiên bản 0.7.5 bỏ tùy chọn chuyển xuống dưới và ngăn mở nhiều phiên cùng lúc.
- Bản 0.7.3 cho phép đặt độ đục từ 50% đến 100%. Các góc chỉ được bo một lần trong WebView để giảm viền khi nền bán trong suốt.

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
- Chọn biểu tượng thư mục để nạp tệp .lrc cho bài hiện tại. Dùng tệp UTF-8 tối đa 1,5 MB. Đổi bài sẽ bỏ tệp đã nạp và dùng độ lệch của bài mới.
- Dùng dấu cộng để hiện lời sớm hơn, dấu trừ để hiện muộn hơn, mỗi lần 0,1 giây trong khoảng ±5 giây. Bấm con số ở giữa để đưa về 0.
- Với mốc thời gian theo câu, hiệu ứng tô từ chỉ là ước tính. Lời dạng văn bản không có mốc chỉ hiển thị khi mở rộng. Khi trình phát cho phép, bấm một câu để tua đến câu đó.
- Bản HTML mở sẵn màn lời nhạc. Bấm phát để xem lời minh họa viết cho giai điệu không lời Paper Moon, rồi bấm đồng hồ để thử Pill.

## Dùng nhanh

- Bấm đồng hồ để mở hoặc thu gọn. Nút nguồn phía trên thoát ứng dụng. Cũng có thể nhấp phải biểu tượng PawIsland trong khay hệ thống để thoát.
- Bấm Hub góc trái hoặc hàng CPU/RAM. Biểu đồ Windows lấy một mẫu mỗi giây, hiển thị khoảng 30 giây gần nhất. Phần hẹn dừng nhạc có các mốc 15, 30 và 60 phút. Bấm dấu × để hủy. Hết giờ, PawIsland yêu cầu phiên phát hiện tại tạm dừng. Cần giữ PawIsland chạy và trình phát phải hỗ trợ lệnh này.
- Trong Hub, Theo nhạc cho pet gật đầu theo âm trầm khi đang phát. Báo bài hiện tên bài mới trong 3,5 giây lúc thu gọn và khi rê chuột lên đảo. Tự gập thu đảo 4 giây sau khi rời chuột. Các lựa chọn được lưu trên máy.
- Di chuột để pet nhìn theo, vuốt đầu để thả tim, bấm chuột phải lên pet để vẫy tai. Phần tùy chỉnh có 4 bảng màu, tốc độ, độ đục, sao và hai nhịp Tĩnh hoặc Sinh động.
- Lăn chuột trên đảo để chỉnh âm lượng. Kéo thanh thời gian hoặc dùng phím mũi tên trái/phải khi thanh đang được chọn để tua 5 giây. Trên Windows, tên bài, thời lượng, trạng thái và khả năng tua phụ thuộc trình phát chia sẻ với Windows Media Control.
- Đồng hồ bấm giờ dành cho các phiên tập trung 15, 25 hoặc 45 phút. Có thể tạm dừng, tiếp tục và đặt lại. Khi hết giờ, pet vẫy tai và thả tim. Bộ đếm tập trung và hẹn dừng nhạc hoạt động độc lập.
- Mục Hệ thống cho phép chọn màn hình, tự ẩn khi ứng dụng toàn màn hình và khởi động cùng Windows.

## Âm thanh và dữ liệu

Phổ tần dùng WASAPI loopback trên thiết bị phát mặc định. Phân tích trong bộ nhớ, không dùng mic. Tính năng lời nhạc tự tìm trên LRCLIB bằng tên bài, nghệ sĩ và thời lượng. Không gửi tệp âm thanh. Một số bài không có lời đồng bộ.

Bản HTML phát tệp người dùng chọn hoặc bài nhạc không lời Paper Moon dài 42 giây. Bản web dùng Web Audio và không có quyền điều khiển Windows, khay hệ thống hay đo CPU/RAM. Nhạc mẫu chỉ được nhúng trong chế độ dev và preview.

## Build

Dùng Node.js 22.12+ hoặc 24, Rust 1.94, bộ công cụ C++ và WebView2 trên Windows.

```cmd
npm ci
npm run tauri dev
npm run tauri build -- --no-bundle
```

Để tạo HTML độc lập, chạy `npm run preview:build` rồi mở `demo-build/index.html`. Lệnh `npm run build` tạo frontend dùng cho Tauri trong `dist`.
