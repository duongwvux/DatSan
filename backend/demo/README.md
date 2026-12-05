# Dữ liệu mẫu sân cho tuần 2

Từ thư mục gốc dự án, chạy các lệnh sau trên môi trường phát triển. Đợi backend khởi động xong để Flyway tạo bảng trước khi nạp dữ liệu.

```sh
docker compose up -d --build
docker compose cp backend/demo/week2-courts.sql db:/tmp/week2-courts.sql
docker compose exec -T db psql -U datsan -d datsan -f /tmp/week2-courts.sql
```

Script nạp 10 cụm sân theo danh mục frontend, giờ mở cửa từ thứ Hai đến Chủ nhật, và in ra ngày cùng UUID sân để tra lịch. Ngày mẫu là ngày mai theo giờ Việt Nam. Tại sân 1 của cụm Thành Công, đơn giữ chỗ nằm ở 08:00–09:00, đơn đã xác nhận ở 10:00–11:00, bảo trì ở 12:00–13:00 và đơn đã hủy ở 14:00–15:00 (giờ này còn trống).

Chạy lại trong ngày sẽ giữ nguyên các bản ghi đã nạp. Chạy vào ngày khác sẽ bổ sung tình huống lịch cho ngày mai. Các tài khoản mẫu chỉ dùng để liên kết dữ liệu.
