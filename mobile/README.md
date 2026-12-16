# PawIsland Mobile · 0.4.0 alpha

Ứng dụng Android 8.0 trở lên vẽ đảo nổi và bản xem trước bằng Canvas. Gradle đóng gói 15 lớp nhân vật từ `src/shark.json` của phiên bản PC.

## Bắt đầu

1. Mở PawIsland, cho phép hiển thị trên ứng dụng khác và bật đảo nổi.
2. Trong **Nhạc đang phát**, cấp quyền truy cập media để đọc phiên phát Android. Mở nhạc hoặc video trong một ứng dụng có MediaSession như MeeTube.
3. Bật **Sóng nhạc theo âm thanh hệ thống** và cấp quyền âm thanh để pet nhún theo nhịp. Xem trạng thái nhận sóng ngay dưới công tắc.
4. Chạm đồng hồ để mở đảo. Trong **Giao diện**, bật **Theo nhạc**, **Lời nổi** và chọn bộ lọc. Chạm bìa đĩa hoặc dòng lời để mở toàn bộ lời bài hát.

## Chuyển động và ánh sáng

- **Gốc** giữ màu ảnh. **Cực quang** vẽ dải sáng chuyển động. **Nắng** phủ tông ấm. **Tinh vân** thêm ánh tím và sao lấp lánh. Công tắc **Sao** điều khiển các hạt sáng.
- Bass làm đầu và chân pet nhún luân phiên. Năng lượng dải trung điều khiển quầng sáng và miệng. Dải cao điều khiển tai và hạt sáng. Vòng phổ bao quanh đĩa khi có tín hiệu, còn đảo thu gọn vẽ 24 dải.
- **Cường độ nhạc** có ba mức 50%, 100% và 150%. **Tốc độ pet** điều chỉnh nhịp chuyển động tự nhiên độc lập với âm thanh. **Giảm chuyển động** dừng hoạt ảnh trang trí, vẫn giữ lời đồng bộ.
- Android yêu cầu quyền micrô cho Visualizer. Ứng dụng phân tích phổ của đầu ra chung ngay trên máy khi đảo bật, màn hình sáng và có nhạc. Không ghi âm micrô, lưu hay gửi âm thanh. Khi nhiều ứng dụng cùng phát, phổ có thể phản ánh cả phần âm thanh trộn. Một số máy hoặc ứng dụng không cung cấp phổ.

## Căn lời nổi

- **Tệp trên máy** được ưu tiên. Nạp tệp LRC hoặc Enhanced LRC mã hóa UTF-8, tối đa 1,5 MB. Ứng dụng giữ một tệp cho bài đã chọn.
- **Lastwave** và **LRCLIB** là hai tùy chọn độc lập, mặc định tắt. Khi thiếu tệp đã nạp, Lastwave nhận tên bài, nghệ sĩ và thời lượng qua HTTPS tại clashgram.org. LRCLIB nhận tên bài và nghệ sĩ tại lrclib.net. Tiêu đề và nghệ sĩ có thể là tên video và kênh. Chỉ bật nguồn bạn muốn dùng.
- PawIsland ưu tiên bản có mốc từng từ khớp bản thu. **Từng từ** dùng mốc từ nguồn, **Theo dòng** ước lượng phần tô chữ trong từng câu, **Chữ** chỉ xem ở màn hình mở rộng. Chọn **Bản khác** để xem nguồn và thời lượng. Thời lượng lệch hơn 5 giây, thiếu thời lượng hoặc kết quả dễ nhầm cần chọn thủ công trước khi dùng lời có mốc.
- Vị trí, tốc độ phát và thao tác tua đến từ MediaSession. Câu có thể hiện sớm tối đa 300 ms nếu câu trước đã hát xong. Từng từ sáng theo thời gian phát đã căn. Khi tạm dừng, hết bài, mất vị trí hoặc đến đoạn nghỉ dài, đảo nhường lại vùng chạm của dòng lời.
- **Video có intro**. Mở lời, dùng ↑ hoặc ↓ tìm câu. Giữ dòng đó khi nghe đến câu để đặt độ lệch cho riêng bài này, tối đa ±120 giây. Chạm **+** để hiện sớm hơn, **−** để hiện muộn hơn 0,1 giây. Chạm con số để đặt lại. Chạm nhanh một câu để tua nếu trình phát hỗ trợ.

Cách đối chiếu thời lượng và tách thời điểm hiện câu khỏi thời điểm hát từng từ tham khảo [Lyrics](https://github.com/yashoncode/meetube/blob/84a6fe14572b6e78c36b34481b341d249eaad1fd/mobile/src/stmobile/java/com/newtube/mobile/ui/playback/Lyrics.java), [LyricsSheet](https://github.com/yashoncode/meetube/blob/84a6fe14572b6e78c36b34481b341d249eaad1fd/mobile/src/stmobile/java/com/newtube/mobile/ui/playback/LyricsSheet.java) và [LyricsSources](https://github.com/yashoncode/meetube/blob/84a6fe14572b6e78c36b34481b341d249eaad1fd/mobile/src/stmobile/java/com/newtube/mobile/ui/playback/LyricsSources.java) của MeeTube. PawIsland truy vấn nguồn đã bật trực tiếp và chỉ dùng thông tin phát mà Android cung cấp.

## Build và kiểm thử

Dùng Java 17, Android SDK 35 và Gradle 8.9 từ thư mục gốc.

```sh
cd mobile
gradle :app:assembleDebug :app:testDebugUnitTest
```

GitHub Actions đóng gói APK thử nghiệm từ nhánh mobile và lưu ảnh kiểm thử các màn hình native. Bản Android chưa hỗ trợ nguồn AI, khay tệp và số liệu hệ thống của Windows. Trong Hub, bạn có thể hẹn dừng nhạc. Âm thanh nền phát từng lớp.
