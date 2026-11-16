# GenGiftCode

Plugin giftcode của GenPvP. Ý tưởng tính năng lấy từ GiftCode24 (QuangDev05), code viết lại từ đầu, có thêm menu
quản lý, danh sách mã cho người chơi và mốc online trên bossbar.

- Chạy trên Paper / Purpur **1.20.1 tới 1.21.11** (build với Paper API 1.20.1, Java 17).
- Không cần plugin nào. Có **GenCore** thì thêm tab `giftcode` vào menu tổng GenPvP (nhóm Progression).
  Có **PlaceholderAPI** thì có placeholder, và dùng được placeholder trong lệnh / tin nhắn của mã.
- Không hỗ trợ Spigot thuần và Folia.

## Build

```
./gradlew build      ->  build/libs/GenGiftCode-0.1.0.jar
```

Tab GenCore nằm ở `src/gencore/java` (Java 21, Paper 1.21.11 API, cần `com.dex:gencore:0.3.0` trong mavenLocal:
`cd ../GenCore && ./gradlew publishToMavenLocal`). Phần này chỉ được nạp khi server có GenCore.

## Lệnh

| Lệnh | Quyền | Việc |
|---|---|---|
| `/giftcode` (`/code`) | `gengiftcode.use` (mặc định có) | Menu Giftcode (có GenCore = tab trong menu tổng) |
| `/giftcode <mã>` | | Nhập mã, đúng chữ hoa / thường |
| `/giftcode list` (`danhsach`) | | Các mã đang mở, bấm vào dòng để điền lệnh |
| `/gca` (`/gcadmin`) | `gengiftcode.admin` (OP) | Menu quản lý mã |
| `/gca create <mã> [-g]` | | Tạo mã (`-g` mở luôn menu vật phẩm) |
| `/gca create <gốc> -r [số] [-c <mẫu>]` | | Tạo hàng loạt: gốc + 8 ký tự ngẫu nhiên, chép từ mã mẫu |
| `/gca edit / items / info <mã>` | | Menu sửa mã / menu vật phẩm / thông tin + 10 người nhập gần nhất |
| `/gca enable / disable / del <mã>` | | Bật / tắt / xoá |
| `/gca setperm <mã> <quyền\|none>` | | Quyền của mã |
| `/gca assign <mã> <người chơi>` | | Phát quà thẳng, không kiểm tra điều kiện, không tính lượt |
| `/gca list`, `/gca milestone`, `/gca reload` | | Danh sách, menu mốc online, đọc lại file |

`gengiftcode.milestone.ignore`: không được tính vào số người online của mốc (staff, bot).

## Một mã có gì

Tổng lượt, lượt mỗi người, lượt mỗi IP (tính IP của từng lần nhập), thời gian chơi tối thiểu (thống kê của game, cùng
số với `%statistic_time_played%` và `/playtime`), quyền, giờ mở, hạn dùng, hiện / ẩn khỏi danh sách, vật phẩm (người
nhập nhận y hệt, túi đầy thì rơi dưới chân), lệnh console (`%player% %uuid% %code%`), tin nhắn.

Thứ tự kiểm tra: tồn tại (đúng từng ký tự), đang bật, đã tới giờ mở, chưa hết hạn, mã mốc online đã mở, quyền,
thời gian chơi, tổng lượt, lượt của người đó, lượt của IP. Kiểm tra và giữ lượt nằm trong cùng một bước, nên spam
lệnh không nhận được 2 lần.

## Mốc online

`milestones.yml` hoặc menu `/gca milestone`. Chỉ có 1 bossbar và 1 mốc chạy tại một thời điểm, theo thứ tự danh sách.
- Chưa đủ người lần nào: mã hiện `********` và chưa nhập được.
- Đủ người: mã hiện ra, kèm thông báo chat, title và âm thanh.
- Tụt dưới mốc: mã ẩn lại nhưng vẫn nhập được.
- Mốc xong khi mã hết lượt hoặc hết hạn, lúc đó mốc kế tiếp mới chạy.
- Tắt tính năng thì bossbar tắt và mã của các mốc bị khoá. Xoá mốc thì mã đó thành mã thường.
- Đếm người online: bỏ người vanish và người có quyền ignore, nhiều acc cùng IP vẫn tính đủ.

Placeholder: `%gengiftcode_online%`, `%gengiftcode_milestone_target%`, `%gengiftcode_milestone_code%`,
`%gengiftcode_milestone_uses_left%`, `%gengiftcode_milestone_shown%`, `%gengiftcode_redeemed%`.

## File

```
plugins/GenGiftCode/
  config.yml      múi giờ, mặc định của mã mới, tab GenCore, âm thanh
  messages.yml    tin nhắn, bossbar
  gui.yml         mọi menu (layout chữ cái)
  codes.yml       các mã (menu tự ghi; sửa tay + /gca reload)
  milestones.yml  mốc online
  data/gengiftcode.db   SQLite: lượt đã nhập + trạng thái mốc
  data/redeem.log       mỗi lần nhập 1 dòng
```

Nâng cấp chỉ cần thay jar. Dòng nào không có trong file thì dùng mặc định của jar. Vật phẩm lưu ở server bản mới
không đọc được trên server bản cũ hơn (giới hạn của Minecraft).
