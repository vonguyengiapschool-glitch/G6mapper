# G6 Mapper

## Lấy file APK (nên làm trên máy tính)
1. Tạo tài khoản và một kho (repository) mới trên github.com.
2. Giải nén, kéo toàn bộ nội dung thư mục G6Mapper vào trang "uploading an existing file", rồi Commit.
3. Kiểm tra trong kho có file .github/workflows/build.yml. Thư mục bắt đầu bằng dấu chấm hay bị bỏ sót;
   nếu thiếu: Add file > Create new file, đặt tên đúng đường dẫn đó và dán nội dung file vào.
4. Vào tab Actions > Build APK > Run workflow. Khi có dấu tích xanh, tải G6Mapper-apk ở mục Artifacts.
5. Giải nén, chép app-debug.apk sang điện thoại và cài (cho phép cài từ nguồn không xác định).

Tải thẳng trên điện thoại: mở trang kho > Releases > bản mới nhất > chạm app-debug.apk.

## Bật app
- Android 13 trở lên có thể chặn: Cài đặt > Ứng dụng > G6 Mapper > dấu ba chấm > Cho phép cài đặt bị hạn chế.
- Bật G6 Mapper trong Cài đặt > Trợ năng.

## Dùng
- Chạm nút nổi G6: mở chế độ đặt phím. Nhấn giữ: tạm tắt / bật lại.
- "+ Nút" rồi bấm phím trên tay cầm; kéo vòng tròn vào đúng nút trong game.
- Chạm vòng tròn: Giữ (xanh) > Liên tục, 10 lần/giây (cam) > Macro (tím). Nhấn giữ: xóa.
- "+ Cần": đặt vào tâm cần di chuyển trong game. Chạm để đổi cỡ.
- Đổi game hoặc độ phân giải thì phải đặt lại (chỉ có một bộ cấu hình).
