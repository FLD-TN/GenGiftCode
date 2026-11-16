# Changelog

## 0.1.0 - 2026-11-16

- Đủ tính năng GiftCode24: tạo mã, `-g`, tạo hàng loạt `-r` / `-c`, menu vật phẩm, quyền, bật / tắt / xoá,
  assign, list, reload; lượt tổng / mỗi người / mỗi IP, thời gian chơi, hạn dùng, lệnh console, tin nhắn.
- Sửa các lỗi của GiftCode24:
  - spam lệnh nhận 2 lần: kiểm tra và giữ lượt trong cùng một bước;
  - giới hạn IP dùng IP đăng nhập cuối: giờ tính IP của từng lần nhập;
  - lượt còn lại ghi đè vào file: giờ lưu trong database;
  - mỗi lần nhập quét toàn bộ dữ liệu: bỏ.
- Mới:
  - menu quản lý mã: danh sách, sửa mã, vật phẩm, lệnh / tin nhắn, người đã nhập, xác nhận;
  - giờ mở mã, ẩn khỏi danh sách;
  - `/giftcode list`, menu Giftcode chỉ để xem, tab trong menu tổng GenCore;
  - mốc online chạy lần lượt trên 1 bossbar, menu mốc;
  - placeholder PAPI.
