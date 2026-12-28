# PawIsland Mobile · 0.8.1 alpha · Wave 2D và skin

Ứng dụng Android 8.0 trở lên vẽ đảo nổi và bản xem trước bằng Canvas. Gradle đóng gói hai bộ 15 lớp từ `src/shark.json` và `src/layered.json`. Vào **Giao diện → Skin nhân vật** để chọn **Cá mập** (mặc định) hoặc **Bông**. Ứng dụng lưu lựa chọn trên máy. Bản **PawIsland Skins** cài song song với Wave. Tắt đảo cũ và cấp quyền riêng cho bản mới.

## Slash và hạt lửa

Bật đảo rồi vào **Hiệu ứng → Viền bốn cạnh → Slash · Đảo màu nền** trên Android 10 trở lên. Chọn toàn màn hình. Chuyển sang ứng dụng khác để xem. Slash tự dò 60–500 BPM từ âm thanh stereo. Khi chưa xác định được nhịp hoặc mất tín hiệu, app dùng nhịp dự phòng (mặc định 140 BPM). Tắt Tự dò BPM để chỉnh tay. Các đoạn đảo phách hoặc chia nhỏ nhịp có thể cho kết quả gấp đôi hoặc bằng nửa nhịp thực. Ánh sáng phủ bốn cạnh. Audio 3D dùng cân bằng stereo để xác định trái và phải, âm cao để kéo sáng lên trên, âm trầm để kéo xuống dưới và độ rộng stereo để điều chỉnh vùng sáng. Đây là mô phỏng hướng từ hai kênh. Hạt lửa chuyển dần sang màu bìa mới trong 450 ms, dùng màu giao diện nếu thiếu màu bìa. Có thể tắt hạt lửa và lời giữa màn hình riêng.

Slash lấy mẫu nền thu nhỏ khoảng 20 lần mỗi giây khi chữ hoặc vệt chém đang hiện và lấy thêm mẫu khi đổi câu hoặc nhịp. Màu phía sau nét bị che được nội suy từ hai phía nên chi tiết nhỏ có thể bị mờ khi cuộn nhanh. Ứng dụng giữ tạm vùng cần đảo màu trong RAM, không ghi tệp hoặc truyền hình ảnh qua mạng. Chạm thông báo để dừng phiên. Chọn Audio 3D nếu chỉ cần âm thanh.

## Cài bản thử song song

Cài **PawIsland Wave** (`com.cinnamley.pawisland.wave`) cạnh PawIsland hoặc PawIsland Preview. Tắt đảo cũ trước khi bật đảo mới để tránh hai lớp điều khiển. Cấp quyền lại cho Wave và chọn đúng **PawIsland Wave · Media**. Cấu hình, thư viện và quyền của từng bản độc lập.

APK debug từ các lượt dựng khác nhau có thể dùng chữ ký khác nhau. Chỉ cài đè khi cùng mã ứng dụng và cùng chữ ký. Gỡ ứng dụng sẽ xóa thiết lập và các tệp riêng đã nạp trong bản đó.

## Bắt đầu

Trong Giao diện, kéo “Độ trong suốt của nền” từ 0% đến 100%. Mặc định 40%. Ở 100%, nền đảo được ẩn, giữ chữ, nhân vật, điều khiển và vòng camera. Màn hình cài đặt dùng hình nền hệ thống với lớp phủ tối.

1. Mở PawIsland. Bản xem trước cho phép chạm pet, mở tiện ích và thử màu ngay trong ứng dụng. Chọn **Cấp quyền** để cho phép hiển thị trên ứng dụng khác, rồi quay lại chọn **Bật đảo**.
2. Trong **Nhạc & lời**, chọn **Kết nối trình phát** để cấp quyền truy cập thông báo cho PawIsland. Phát nhạc hoặc video trong một ứng dụng có MediaSession như MeeTube.
3. Bật **Sóng nhạc** và cấp quyền âm thanh để xem Wave 2D và ánh sáng theo bass. Nếu muốn xem lời khi thu gọn, bật **Lời nổi**, chọn nguồn lời hoặc nạp tệp LRC.
4. Vào **Giao diện** để chọn cảnh trời, bộ lọc, **Theo nhạc** và độ sáng. Nút **…** trên đảo mở **Tiện ích** gồm hẹn dừng nhạc, tập trung, âm nền và các chỉnh sửa nhanh. Trong bản xem trước ở chế độ bám camera, chọn **Thử mini** để kiểm tra cách mở và thu đảo.

## Âm nền và tập trung

- Mở **Tiện ích → Không gian**. Chọn Mưa êm, Bếp lửa hoặc Tán cây để nghe ngay. Kéo từng thanh để trộn mưa, lửa, gió và tiếng ồn nâu. Mức 0 tắt riêng lớp đó. Âm tổng điều khiển cả bản phối. Ứng dụng nhớ các mức âm và chỉ phát khi bạn yêu cầu.
- **Tập trung** có các phiên 15, 25, 45 phút. Chọn số phút để bắt đầu phiên mới, dùng **Tạm dừng** và **Tiếp tục** để giữ thời gian còn lại. Thanh dưới đồng hồ hiển thị tiến độ.
- **Hẹn dừng** trong Tiện ích dừng âm nền và gửi lệnh tạm dừng cho đúng phiên nhạc đang phát khi bạn hẹn. Nếu phiên đó đã đóng, hẹn giờ sẽ bỏ qua trình phát khác. Android có thể xử lý muộn khi máy ngủ sâu. Bật đảo để giữ âm nền và hẹn giờ khi rời ứng dụng. Tắt đảo sẽ kết thúc cả hai.

## Điều khiển nhạc và đọc lời

- Trong **Nhạc & lời → Ưu tiên**, chọn một trình phát đang mở để giữ quyền điều khiển kể cả khi tạm dừng. Khi trình phát đó đóng, đảo tự chuyển sang phiên khả dụng. Chọn **Tự động** để bỏ ưu tiên.
- Vuốt ngang trên đĩa để chuyển bài, vuốt lên trên thanh tiêu đề của đảo nổi để thu gọn.
- Khi chưa có bài, đảo hiển thị đồng hồ, pet và hai lối tắt. Khi có nhạc, chạm **Lời** hoặc bìa đĩa để xem lời. Các nút phát, chuyển bài và tua phụ thuộc vào thao tác trình phát hỗ trợ.
- Kéo thanh thời gian để xem trước mốc phát và câu hát đồng bộ. Thả tay để tua. Nếu Android hủy cử chỉ, màn hình trở về thời gian hiện tại.
- Vuốt dọc phần lời hoặc dùng mũi tên để đọc một đoạn khác. Vị trí đọc được giữ khi nhạc chuyển câu. Chạm **Theo nhạc** để trở về câu đang hát.
- Trong bảng lời và tiện ích, ứng dụng ngừng vẽ nền động liên tục. Vòng sáng camera, đĩa nhạc và hai cạnh màn hình vẫn dùng các thiết lập hiệu ứng riêng.

## Galaxy A56 5G và mini

**Bám camera trước** được bật mặc định cho mẫu SM-A566 khi cầm máy dọc đúng chiều. Đảo thu gọn dùng tọa độ camera Android cung cấp. Nếu máy không báo vùng khoét, ứng dụng ước tính vị trí từ thanh trạng thái và chiều rộng màn hình. Khi xoay ngang, PawIsland trở về bố cục tránh camera.

- Chạm vùng vòng sáng hoặc mũi tên nhỏ ngay dưới camera để mở mini. Thanh trạng thái có thể nhận thao tác chạm trước ứng dụng. Khi đó, dùng mũi tên bên dưới.
- Trong mini, chạm pet để thả hạt sáng. Dùng các nút chuyển bài và phát nhạc tùy khả năng của trình phát. Chạm mũi tên bên phải hoặc vuốt xuống để mở bảng lớn.
- Kéo mini lên để thu về camera. Vào **Vị trí → Tự thu mini** để chỉnh thời gian từ 3 đến 20 giây, mặc định 6 giây. Khi trình đọc màn hình sử dụng chế độ khám phá bằng cảm ứng, ứng dụng tạm dừng tự thu.
- Vào **Vị trí** để chỉnh tâm vòng sáng theo chiều dọc và bán kính. Dùng **−** và **+** để chỉnh từng 1 dp. Giảm độ cao để dịch vòng sáng lên trên. Khi đảo đang bật, mỗi lần chỉnh sẽ hiện vòng sáng thật trong khoảng 1,4 giây. Kích thước bảng lớn độc lập với kích thước camera. Tắt chế độ bám camera để đặt đảo theo phần trăm ngang và dọc.
- Vào **Giao diện** để chỉnh độ sáng viền từ 0 đến 150%. **Glow hai cạnh màn hình** mặc định tắt. Tùy chọn này dùng hai dải hẹp không nhận chạm và sáng theo bass khi bật Sóng nhạc và cho phép chuyển động. Màu đi theo bộ lọc của đảo.

## Chuyển động và ánh sáng

- **Gốc** giữ màu ảnh. **Cực quang** vẽ dải sáng chuyển động. **Nắng** phủ tông ấm. **Tinh vân** thêm ánh tím và sao lấp lánh. Công tắc **Sao** điều khiển các hạt sáng.
- Trong **Giao diện → Wave 2D**, chọn **Dải lụa** để xem các đường sóng nhiều lớp, **Đối xứng** cho hai nửa phản chiếu hoặc **Nét mảnh** cho một đường sáng. Sóng chạy trên thanh tua ở bảng nhạc, cạnh đồng hồ khi thu gọn và hai bên camera khi bật chế độ bám camera.
- Ánh sáng của sóng, viền, đồng hồ, đĩa và camera nhận mức bass từ cùng một mẫu âm thanh. Khi bass tăng, các vùng này sáng ngay ở lần vẽ tiếp theo, kể cả hai nhịp sát nhau. Ánh sáng dịu dần khi bass giảm. Hiệu ứng không có đếm ngược hoặc thời gian chờ giữa hai nhịp. **Hẹn dừng** và **Tập trung** hoạt động độc lập.
- **Theo nhạc** ở mục Giao diện điều khiển chuyển động của pet. Tắt nhún theo nhạc vẫn giữ sóng và ánh sáng.
- **Cường độ nhạc** có ba mức 50%, 100% và 150%. **Tốc độ pet** điều chỉnh nhịp chuyển động tự nhiên độc lập với âm thanh. **Giảm chuyển động** dừng hoạt ảnh trang trí, vẫn giữ lời đồng bộ.
- Android yêu cầu quyền micrô cho Visualizer. Khi bật Sóng nhạc và đảo nổi, ứng dụng đọc dạng sóng đầu ra ngay trên máy lúc màn hình sáng và nhạc đang phát. Nếu thiết bị chỉ cung cấp phổ âm, ứng dụng vẽ đường cong từ phổ đó. Khi mất tín hiệu, hiệu ứng nhạc dừng. Không ghi âm micrô, lưu hay gửi âm thanh. Khi nhiều ứng dụng cùng phát, phổ có thể phản ánh cả phần âm thanh trộn. Một số máy hoặc ứng dụng không cung cấp phổ.

## Căn lời nổi

- **Tệp trên máy** được ưu tiên. Nạp tệp LRC hoặc Enhanced LRC mã hóa UTF-8, tối đa 1,5 MB. Mỗi bài giữ một bản riêng theo trình phát, tên bài, nghệ sĩ và album. **Thư viện LRC** cho phép xem và gỡ từng bản trong ứng dụng. Tệp gốc vẫn còn trên máy.
- Nếu video ghi tên kênh thay cho nghệ sĩ, mở **Nhạc & lời → Sửa tên để tìm lời**. Nhập tên bài và để trống nghệ sĩ nếu chưa biết. Chọn **Tên gốc** để dùng lại dữ liệu của trình phát. Chỉnh sửa chỉ áp dụng cho bài này và nguồn đã bật.
- **Lastwave** và **LRCLIB** là hai tùy chọn độc lập, mặc định tắt. Khi thiếu tệp đã nạp, Lastwave nhận tên bài, nghệ sĩ và thời lượng qua HTTPS tại clashgram.org. LRCLIB nhận tên bài và nghệ sĩ tại lrclib.net. Tiêu đề và nghệ sĩ có thể là tên video và kênh. Chỉ bật nguồn bạn muốn dùng.
- PawIsland ưu tiên bản có mốc từng từ khớp bản thu. **Từng từ** dùng mốc từ nguồn, **Theo dòng** ước lượng phần tô chữ trong từng câu, **Chữ** chỉ xem ở màn hình mở rộng. Chọn **Bản khác** để xem nguồn và thời lượng. Thời lượng lệch hơn 5 giây, thiếu thời lượng hoặc kết quả dễ nhầm cần chọn thủ công trước khi dùng lời có mốc.
- Vị trí, tốc độ phát và thao tác tua đến từ MediaSession. Câu có thể hiện sớm tối đa 300 ms nếu câu trước đã hát xong. Từng từ sáng theo thời gian phát đã căn. Khi tạm dừng, hết bài, mất vị trí hoặc đến đoạn nghỉ dài, đảo nhường lại vùng chạm của dòng lời.
- **Video có intro**. Mở lời, dùng ↑ hoặc ↓ tìm câu. Giữ dòng đó khi nghe đến câu để đặt độ lệch cho riêng bài này, tối đa ±120 giây. Chạm **+** để hiện sớm hơn, **−** để hiện muộn hơn 0,1 giây. Chạm con số để đặt lại. Chạm nhanh một câu để tua nếu trình phát hỗ trợ.

Cách đối chiếu thời lượng và tách thời điểm hiện câu khỏi thời điểm hát từng từ tham khảo [Lyrics](https://github.com/yashoncode/meetube/blob/84a6fe14572b6e78c36b34481b341d249eaad1fd/mobile/src/stmobile/java/com/newtube/mobile/ui/playback/Lyrics.java), [LyricsSheet](https://github.com/yashoncode/meetube/blob/84a6fe14572b6e78c36b34481b341d249eaad1fd/mobile/src/stmobile/java/com/newtube/mobile/ui/playback/LyricsSheet.java) và [LyricsSources](https://github.com/yashoncode/meetube/blob/84a6fe14572b6e78c36b34481b341d249eaad1fd/mobile/src/stmobile/java/com/newtube/mobile/ui/playback/LyricsSources.java) của MeeTube. PawIsland truy vấn nguồn đã bật trực tiếp và chỉ dùng thông tin phát mà Android cung cấp.

## Build và kiểm thử

Dùng Java 17, Android SDK 35 và Gradle 8.9 từ thư mục gốc.

```sh
cd mobile
gradle :app:assembleDebug :app:assemblePreview :app:assembleWave :app:assembleSkins :app:testDebugUnitTest
```

GitHub Actions đóng gói APK thử nghiệm từ nhánh mobile và lưu ảnh kiểm thử các màn hình native. Bản Android chưa hỗ trợ nguồn AI, khay tệp và số liệu hệ thống của Windows.

## Cập nhật Android Stable

Nhánh mobile tạo riêng gói com.cinnamley.pawisland.stable. Cài APK có số lớn nhất ở https://github.com/Cinnamley/PawIsland/releases/tag/android-auto một lần. Tắt đảo của bản thử trước khi bật Stable. Dữ liệu của bản thử không tự chuyển sang Stable. Trong Vị trí → Cập nhật, chọn kiểm tra hoặc bật tự kiểm tra khi app hay đảo chạy và màn hình sáng. Chọn Cài và xác nhận với Android. Khi được yêu cầu, cấp phép cài từ nguồn này rồi quay lại chọn Cài.

Chủ kho dùng một keystore riêng duy nhất và sao lưu ngoại tuyến. Nếu đã có khóa Stable, dùng lại khóa đó. Để tạo lần đầu, chạy bằng JDK trong thư mục riêng ngoài repo.

```sh
keytool -genkeypair -keystore paw-release.jks -storetype PKCS12 -alias pawisland -keyalg RSA -keysize 3072 -validity 10000
openssl base64 -A -in paw-release.jks | gh secret set PAW_ANDROID_KEYSTORE_BASE64 -R Cinnamley/PawIsland
gh secret set PAW_ANDROID_PASSWORD -R Cinnamley/PawIsland
```

Nhập cùng mật khẩu khi được hỏi. Không commit hoặc gửi khóa qua chat. Chạy lại workflow Android mới nhất trên mobile. Khi thiếu keystore, chỉ có artifact thử nghiệm. Giữ tên workflow và bộ đếm run_number tăng dần để versionCode không bị lùi.

## Pulse 0.10.1 · Rust lyric scene

Bật Slash và Lời giữa màn hình để xem từng từ chuyển động theo đồng hồ phát. Mọi câu đồng bộ đều có chuyển động. Đặt ★ ngay sau mốc LRC để nhấn mạnh câu hát. Khi không có dấu, các câu lặp cách nhau ít nhất 8 giây được tự động nhấn mạnh. LRC có mốc từng từ cho kết quả sát giọng hát hơn.

Phần giữa màn hình chuyển cách tính dải sáng và camera từ [wallpaper-cin](https://github.com/Cinnamley/wallpaper-cin/blob/6d6ca6df35dc6708699e1f1d9894bdf726c515e6/index.html) sang Rust. Android dựng mặt chữ một lần và dùng Canvas để vẽ theo dữ liệu Rust trả về qua JNI. Không tải HTML, JavaScript hoặc WebView.

Để build trên Linux x64 hoặc macOS, cài Rust stable, đặt ANDROID_NDK_HOME tới NDK 27.2.12479018 và chạy `rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android i686-linux-android`. Gradle tự gọi native/build.sh trước khi đóng gói.

## Chuyển bài và hiệu ứng 0.10.1

Khi trình phát tự đổi bài, đảo giữ giao diện tối đa 1,6 giây trong lúc Android cập nhật phiên. Ký hiệu ≈ cho biết thời gian đang được ước tính từ lúc nhận tên bài mới trên cùng phiên. Khi vị trí thật đến, đồng hồ đồng bộ lại. Nếu chưa có độ dài, không thể tua theo phần trăm.

Trong Hiệu ứng, bật Slash để dùng các tùy chọn sau.

- Slash V2 xen kẽ vệt ngang và chéo theo BPM, chọn hướng theo stereo. Tắt để chỉ dùng vệt ngang.
- Chữ 3D dùng góc camera tính trong Rust. Chữ giữ nguyên nét khi mờ dần. Tùy chọn Tàn lửa cuối câu tạo hạt sáng khi thoát và khi Slash đi qua vùng giữa lúc drop.
- Hạt lửa chịu lực từ hướng chém và vị trí âm thanh. Nhận diện drop dựa trên chênh lệch năng lượng ba dải sau đoạn lắng. Bloom dùng hai bán kính mờ trên Android 12 trở lên khi có gia tốc phần cứng.
- FPS và nhịp mặc định tắt. Số ms là thời gian từ yêu cầu lấy mẫu nền tới khi khung ảnh trở về luồng giao diện. FPS đo riêng lớp phủ.
